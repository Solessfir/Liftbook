package app.liftbook.data

import androidx.room3.withWriteTransaction
import app.liftbook.data.db.LiftbookDatabase
import app.liftbook.data.db.SetLogEntity
import app.liftbook.data.db.WorkoutEntity
import app.liftbook.data.db.WorkoutExerciseEntity
import app.liftbook.data.model.Equipment
import app.liftbook.data.model.Muscle
import app.liftbook.data.model.SetType
import app.liftbook.data.seed.Seeder
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate

/** One page of the workout pager: a stored workout, or today's plan before anything is logged. */
sealed interface WorkoutPage {
    val date: LocalDate
    val position: Int

    data class Saved(val workoutId: Long, override val date: LocalDate, override val position: Int) : WorkoutPage

    data class Planned(override val date: LocalDate, override val position: Int) : WorkoutPage
}

/** An exercise on a page, from the workout's copy or, for a planned page, from the template. */
data class PageExercise(
    /** workout_exercise id on a saved page, null on a planned page. */
    val workoutExerciseId: Long?,
    val exerciseId: Long,
    val name: String,
    val primaryMuscles: List<Muscle>,
    val equipment: Equipment,
    val incrementGrams: Int,
    val howToUrl: String?,
    val position: Int,
    val repMin: Int,
    val repMax: Int,
    val setTypes: List<SetType>,
    val note: String?,
)

data class PageData(
    val page: WorkoutPage,
    val exercises: List<PageExercise>,
    val logs: List<SetLogEntity>,
    /** Sets of each exercise's previous workout. */
    val previous: List<SetLogEntity>,
    val feel: Int?,
)

@OptIn(ExperimentalCoroutinesApi::class)
class WorkoutRepository(
    private val db: LiftbookDatabase,
    private val seeder: Seeder,
) {
    private val dao get() = db.workoutDao()
    private val materializing = Mutex()

    /** Stored workouts in date order, plus today's plan when nothing is stored for today. */
    fun pages(today: () -> LocalDate): Flow<List<WorkoutPage>> =
        dao.workouts().onStart { seeder.ensureSeeded() }.map { workouts ->
            val pages: MutableList<WorkoutPage> =
                workouts.mapTo(ArrayList()) { WorkoutPage.Saved(it.id, it.date, it.position) }
            val day = today()
            if (workouts.none { it.date == day }) pages += WorkoutPage.Planned(day, 0)
            pages
        }

    fun doneDates(): Flow<List<LocalDate>> = dao.doneDates()

    fun page(page: WorkoutPage): Flow<PageData> {
        val exercises: Flow<List<PageExercise>>
        val logs: Flow<List<SetLogEntity>>
        val feel: Flow<Int?>
        when (page) {
            is WorkoutPage.Saved -> {
                exercises = dao.exercises(page.workoutId).map { rows ->
                    rows.map {
                        PageExercise(
                            it.id, it.exerciseId, it.name, it.primaryMuscles, it.equipment, it.incrementGrams,
                            it.howToUrl, it.position, it.repMin, it.repMax, it.setTypes, it.note,
                        )
                    }
                }
                logs = dao.sets(page.workoutId)
                feel = dao.feel(page.workoutId)
            }
            is WorkoutPage.Planned -> {
                exercises = db.programDao().activeDayExercises().onStart { seeder.ensureSeeded() }.map { rows ->
                    rows.map {
                        PageExercise(
                            null, it.exerciseId, it.name, it.primaryMuscles, it.equipment, it.incrementGrams,
                            it.howToUrl, it.position, it.repMin, it.repMax, it.setTypes, it.note,
                        )
                    }
                }
                logs = flowOf(emptyList())
                feel = flowOf(null)
            }
        }
        // A planned page sits after everything stored today.
        val before = if (page is WorkoutPage.Planned) Int.MAX_VALUE else page.position
        val previous = exercises
            .map { list -> list.map { it.exerciseId }.distinct() }
            .distinctUntilChanged()
            .flatMapLatest { ids -> if (ids.isEmpty()) flowOf(emptyList()) else dao.previousSets(ids, page.date, before) }
        return combine(exercises, logs, previous, feel) { e, l, p, f -> PageData(page, e, l, p, f) }
    }

    /**
     * The stored workout behind [page], creating it from the template on the first write
     * (copy-on-write). Returns the workout id and its workout_exercise ids by position.
     */
    suspend fun materialize(page: WorkoutPage, exercises: List<PageExercise>): Pair<Long, List<Long>> =
        when (page) {
            is WorkoutPage.Saved -> page.workoutId to dao.exerciseIds(page.workoutId)
            is WorkoutPage.Planned -> materializing.withLock {
                db.withWriteTransaction {
                    // A write queued behind the one that created it still holds the planned page.
                    dao.workoutAt(page.date, page.position)?.let { return@withWriteTransaction it to dao.exerciseIds(it) }
                    val dayId = db.programDao().activeDayId()
                    val workoutId = dao.insertWorkout(
                        WorkoutEntity(date = page.date, dayId = dayId, position = dao.countOn(page.date))
                    )
                    val ids = exercises.map {
                        dao.insertExercise(
                            WorkoutExerciseEntity(
                                workoutId = workoutId,
                                exerciseId = it.exerciseId,
                                position = it.position,
                                repMin = it.repMin,
                                repMax = it.repMax,
                                setTypes = it.setTypes,
                                note = it.note,
                            )
                        )
                    }
                    workoutId to ids
                }
            }
        }

    suspend fun logSets(sets: List<SetLogEntity>): List<Long> = dao.insertSets(sets)

    suspend fun deleteSets(ids: List<Long>) = dao.deleteSets(ids)

    suspend fun updateSet(id: Long, weightGrams: Int, reps: Int) = dao.updateSet(id, weightGrams, reps)

    suspend fun setFeel(workoutId: Long, feel: Int?) = dao.updateFeel(workoutId, feel)

    /** Inserts a set of [type] at [index], shifting later logged sets down. */
    suspend fun addSet(workoutExerciseId: Long, setTypes: List<SetType>, index: Int, type: SetType) =
        db.withWriteTransaction {
            dao.shiftSets(workoutExerciseId, index, 1)
            dao.updateSetTypes(workoutExerciseId, setTypes.toMutableList().apply { add(index, type) })
        }

    /** Removes the set at [index] with its log, shifting later logged sets up. */
    suspend fun removeSet(workoutExerciseId: Long, setTypes: List<SetType>, index: Int, logId: Long?) =
        db.withWriteTransaction {
            if (logId != null) dao.deleteSets(listOf(logId))
            dao.shiftSets(workoutExerciseId, index + 1, -1)
            dao.updateSetTypes(workoutExerciseId, setTypes.toMutableList().apply { removeAt(index) })
        }

    /** Undo for [removeSet]: puts the set and its log back. */
    suspend fun restoreSet(workoutExerciseId: Long, setTypes: List<SetType>, index: Int, log: SetLogEntity?) =
        db.withWriteTransaction {
            dao.shiftSets(workoutExerciseId, index, 1)
            dao.updateSetTypes(workoutExerciseId, setTypes)
            if (log != null) dao.insertSet(log)
        }
}
