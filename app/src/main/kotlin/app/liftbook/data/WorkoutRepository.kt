package app.liftbook.data

import androidx.room3.withWriteTransaction
import app.liftbook.data.db.DoneWorkout
import app.liftbook.data.db.LiftbookDatabase
import app.liftbook.data.db.PickerRow
import app.liftbook.data.db.ProgramDayEntity
import app.liftbook.data.db.ProgramExerciseEntity
import app.liftbook.data.db.SetLogEntity
import app.liftbook.data.db.WorkoutEntity
import app.liftbook.data.db.WorkoutExerciseEntity
import app.liftbook.data.model.Equipment
import app.liftbook.data.model.Muscle
import app.liftbook.data.model.SetType
import app.liftbook.data.seed.Seeder
import java.time.LocalDate
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** One page of the workout pager: a stored workout, or today's plan before anything is logged. */
sealed interface WorkoutPage {
    val date: LocalDate
    val position: Int

    data class Saved(val workoutId: Long, override val date: LocalDate, override val position: Int, val dayId: Long?) : WorkoutPage

    data class Planned(override val date: LocalDate, override val position: Int) : WorkoutPage
}

/** An exercise on a page, from the workout's copy or, for a planned page, from the template. */
data class PageExercise(
    /** workout_exercise id on a saved page, null on a planned page. */
    val workoutExerciseId: Long?,
    val exerciseId: Long,
    val name: String,
    val primaryMuscles: List<Muscle>,
    val secondaryMuscles: List<Muscle>,
    val equipment: Equipment,
    val incrementGrams: Int,
    val barGrams: Int?,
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
    private val sessions: SessionRepository,
) {
    private val dao get() = db.workoutDao()
    private val materializing = Mutex()

    /** Stored workouts in date order, plus today's plan when nothing is stored for today. */
    fun pages(today: () -> LocalDate): Flow<List<WorkoutPage>> =
        dao.workouts().onStart { seeder.ensureSeeded() }.map { workouts ->
            val pages: MutableList<WorkoutPage> =
                workouts.mapTo(ArrayList()) { WorkoutPage.Saved(it.id, it.date, it.position, it.dayId) }
            val day = today()
            if (workouts.none { it.date == day }) pages += WorkoutPage.Planned(day, 0)
            pages
        }

    fun doneWorkouts(): Flow<List<DoneWorkout>> = dao.doneWorkouts()

    fun activeDays(): Flow<List<ProgramDayEntity>> = db.programDao().activeDays().onStart { seeder.ensureSeeded() }

    /** A day picked for today's plan instead of the default; it lasts until that workout is stored. */
    private val picked = MutableStateFlow<Long?>(null)

    fun pickDay(dayId: Long) {
        picked.value = dayId
    }

    /**
     * The program day for the next workout: the picked one, or else the first day not done yet
     * this round, so A, B and C can be done in any order and on any weekdays.
     */
    fun plannedDayId(): Flow<Long?> =
        combine(db.programDao().activeDayIds(), dao.doneWorkouts(), picked) { days, done, pick ->
            pick?.takeIf { it in days } ?: nextDay(days, done.map { it.dayId })
        }
            .onStart { seeder.ensureSeeded() }
            .distinctUntilChanged()

    private suspend fun plannedDayIdNow(): Long? {
        val days = db.programDao().activeDayIdsNow()
        return picked.value?.takeIf { it in days } ?: nextDay(days, dao.doneDayIdsNow())
    }

    fun page(page: WorkoutPage): Flow<PageData> {
        val exercises: Flow<List<PageExercise>>
        val logs: Flow<List<SetLogEntity>>
        val feel: Flow<Int?>
        when (page) {
            is WorkoutPage.Saved -> {
                exercises = dao.exercises(page.workoutId).map { rows ->
                    rows.map {
                        PageExercise(
                            it.id, it.exerciseId, it.name, it.primaryMuscles, it.secondaryMuscles, it.equipment, it.incrementGrams,
                            it.barGrams, it.howToUrl, it.position, it.repMin, it.repMax, it.setTypes, it.note,
                        )
                    }
                }
                logs = dao.sets(page.workoutId)
                feel = dao.feel(page.workoutId)
            }
            is WorkoutPage.Planned -> {
                exercises = plannedDayId().flatMapLatest { id ->
                    if (id == null) flowOf(emptyList()) else db.programDao().dayExercises(id)
                }.map { rows ->
                    rows.map {
                        PageExercise(
                            null, it.exerciseId, it.name, it.primaryMuscles, it.secondaryMuscles, it.equipment, it.incrementGrams,
                            it.barGrams, it.howToUrl, it.position, it.repMin, it.repMax, it.setTypes, it.note,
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
                    createFromTemplate(page.date, exercises)
                }
            }
        }

    private suspend fun createFromTemplate(date: LocalDate, exercises: List<PageExercise>): Pair<Long, List<Long>> {
        val dayId = plannedDayIdNow()
        val workoutId = dao.insertWorkout(WorkoutEntity(date = date, dayId = dayId, position = dao.countOn(date)))
        picked.value = null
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
        return workoutId to ids
    }

    suspend fun logSets(sets: List<SetLogEntity>): List<Long> {
        val ids = dao.insertSets(sets)
        sets.firstOrNull()?.let { sessions.onLogged(it.workoutExerciseId, it.completedAt) }
        return ids
    }

    suspend fun deleteSets(ids: List<Long>) {
        dao.deleteSets(ids)
        // An auto-started session whose only sets were just undone never happened.
        sessions.closeStale(java.time.Instant.now())
    }

    /** Today's stored workout, creating it from the template when needed. */
    suspend fun todayWorkoutId(today: LocalDate): Long {
        val count = dao.countOn(today)
        if (count > 0) dao.workoutAt(today, count - 1)?.let { return it }
        val planned = WorkoutPage.Planned(today, 0)
        return materialize(planned, page(planned).first().exercises).first
    }

    suspend fun updateSet(id: Long, weightGrams: Int, reps: Int) = dao.updateSet(id, weightGrams, reps)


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

    fun pickerRows(): Flow<List<PickerRow>> = db.exerciseDao().pickerRows()

    suspend fun updateExerciseWeights(exerciseId: Long, incrementGrams: Int, barGrams: Int?) =
        db.exerciseDao().updateWeights(exerciseId, incrementGrams, barGrams)

    /**
     * Applies [edit] to [page]. [EditScope.ThisWorkout] changes only that workout's copy, creating it
     * from the template if needed. [EditScope.Following] changes the template, plus the workout itself
     * when it is stored. Returns what undo needs to put everything back.
     */
    suspend fun edit(page: WorkoutPage, exercises: List<PageExercise>, edit: PlanEdit, scope: EditScope): EditSnapshot =
        materializing.withLock {
            db.withWriteTransaction {
                var workoutId: Long? = null
                var created = false
                var workoutRows: List<WorkoutExerciseEntity>? = null
                var logs: List<SetLogEntity>? = null
                if (page is WorkoutPage.Saved || scope == EditScope.ThisWorkout) {
                    val existing = (page as? WorkoutPage.Saved)?.workoutId ?: dao.workoutAt(page.date, page.position)
                    val id = existing ?: createFromTemplate(page.date, exercises).first.also { created = true }
                    workoutId = id
                    val rows = dao.workoutRows(id)
                    val oldLogs = dao.workoutLogs(id)
                    if (!created) {
                        workoutRows = rows
                        logs = oldLogs
                    }
                    val plan = rows.map { PlanRow(it.id, it.exerciseId, it.repMin, it.repMax, it.setTypes, it.note) }.toMutableList()
                    plan.apply(edit)
                    dao.clearWorkout(id)
                    dao.insertExercises(
                        plan.mapIndexed { i, r ->
                            WorkoutExerciseEntity(r.id, id, r.exerciseId, i, r.repMin, r.repMax, r.setTypes, r.note)
                        }
                    )
                    // Logs follow their row; a swapped row is new, so the old exercise's logs go with it.
                    val kept = plan.filter { it.id != 0L }.associateBy { it.id }
                    dao.insertSets(oldLogs.filter { log -> kept[log.workoutExerciseId]?.let { log.position < it.setTypes.size } == true })
                }
                var dayId: Long? = null
                var dayRows: List<ProgramExerciseEntity>? = null
                if (scope == EditScope.Following) {
                    val programDao = db.programDao()
                    val id = (page as? WorkoutPage.Saved)?.let { dao.workout(it.workoutId)?.dayId } ?: plannedDayIdNow()
                    val rows = id?.let { programDao.dayRows(it) }.orEmpty()
                    val mapped = edit.mappedTo(exercises.map { it.exerciseId }, rows.map { it.exerciseId })
                    if (id != null && mapped != null) {
                        dayId = id
                        dayRows = rows
                        val plan = rows.map { PlanRow(it.id, it.exerciseId, it.repMin, it.repMax, it.setTypes, it.note) }.toMutableList()
                        plan.apply(mapped)
                        programDao.clearDay(id)
                        programDao.insertExercises(
                            plan.mapIndexed { i, r ->
                                ProgramExerciseEntity(r.id, id, r.exerciseId, i, r.repMin, r.repMax, r.setTypes, r.note)
                            }
                        )
                    }
                }
                EditSnapshot(workoutId, created, workoutRows, logs, dayId, dayRows)
            }
        }

    /** Puts back everything [edit] changed. */
    suspend fun undo(snapshot: EditSnapshot) = materializing.withLock {
        db.withWriteTransaction {
            snapshot.workoutId?.let { id ->
                if (snapshot.createdWorkout) {
                    dao.deleteWorkout(id)
                } else {
                    dao.clearWorkout(id)
                    dao.insertExercises(snapshot.workoutRows.orEmpty())
                    dao.insertSets(snapshot.logs.orEmpty())
                }
            }
            snapshot.dayId?.let { id ->
                db.programDao().clearDay(id)
                db.programDao().insertExercises(snapshot.dayRows.orEmpty())
            }
        }
    }
}

enum class EditScope { ThisWorkout, Following }

/** One change to a workout's exercise list, by index in the list as shown. */
sealed interface PlanEdit {
    data class Update(val index: Int, val repMin: Int, val repMax: Int, val setTypes: List<SetType>, val note: String?) : PlanEdit
    data class Swap(val index: Int, val exerciseId: Long) : PlanEdit
    /** Inserts before index [at], or appends when null. */
    data class Add(val exerciseId: Long, val at: Int? = null) : PlanEdit
    data class Remove(val index: Int) : PlanEdit
    data class Move(val from: Int, val to: Int) : PlanEdit
}

class EditSnapshot internal constructor(
    internal val workoutId: Long?,
    internal val createdWorkout: Boolean,
    internal val workoutRows: List<WorkoutExerciseEntity>?,
    internal val logs: List<SetLogEntity>?,
    internal val dayId: Long?,
    internal val dayRows: List<ProgramExerciseEntity>?,
)

/** id 0 marks a row that doesn't exist yet. */
internal data class PlanRow(
    val id: Long,
    val exerciseId: Long,
    val repMin: Int,
    val repMax: Int,
    val setTypes: List<SetType>,
    val note: String?,
)

internal fun MutableList<PlanRow>.apply(edit: PlanEdit) {
    when (edit) {
        is PlanEdit.Update -> this[edit.index] = this[edit.index].copy(
            repMin = edit.repMin, repMax = edit.repMax, setTypes = edit.setTypes, note = edit.note,
        )
        is PlanEdit.Swap -> this[edit.index] = this[edit.index].copy(id = 0, exerciseId = edit.exerciseId)
        is PlanEdit.Add -> add((edit.at ?: size).coerceIn(0, size), PlanRow(0, edit.exerciseId, DefaultRepMin, DefaultRepMax, List(DefaultSets) { SetType.Working }, null))
        is PlanEdit.Remove -> removeAt(edit.index)
        is PlanEdit.Move -> add(edit.to, removeAt(edit.from))
    }
}

/**
 * The same edit against another list of the same exercises (the template, when the page is a
 * workout's own copy). Rows are matched by exercise and occurrence; null when the row isn't there.
 */
internal fun PlanEdit.mappedTo(shown: List<Long>, other: List<Long>): PlanEdit? {
    fun map(index: Int): Int? {
        val id = shown.getOrNull(index) ?: return null
        val occurrence = shown.take(index).count { it == id }
        return other.withIndex().filter { it.value == id }.getOrNull(occurrence)?.index
    }
    return when (this) {
        is PlanEdit.Update -> map(index)?.let { copy(index = it) }
        is PlanEdit.Swap -> map(index)?.let { copy(index = it) }
        is PlanEdit.Add -> if (at == null || at >= shown.size) copy(at = null) else copy(at = map(at))
        is PlanEdit.Remove -> map(index)?.let { copy(index = it) }
        is PlanEdit.Move -> {
            val f = map(from) ?: return null
            val t = map(to) ?: return null
            copy(from = f, to = t)
        }
    }
}

private const val DefaultSets = 3
private const val DefaultRepMin = 8
private const val DefaultRepMax = 12
