package app.liftbook.data.seed

import androidx.room3.withWriteTransaction
import app.liftbook.data.db.LiftbookDatabase
import app.liftbook.data.db.ProgramDayEntity
import app.liftbook.data.db.ProgramEntity
import app.liftbook.data.db.ProgramExerciseEntity
import app.liftbook.data.db.SetLogEntity
import app.liftbook.data.db.WorkoutEntity
import app.liftbook.data.db.WorkoutExerciseEntity
import app.liftbook.data.db.TagEntity
import app.liftbook.data.model.SetType
import app.liftbook.data.model.TagKind
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate
import java.time.ZoneId

/**
 * Fills an empty database with the exercise library and the starting program. [benchHistory] adds
 * weeks of earlier workouts, only in the benchmark build, so pager and history paths have data.
 */
class Seeder(private val db: LiftbookDatabase, private val benchHistory: Boolean = false) {
    private val mutex = Mutex()

    @Volatile
    private var done = false

    suspend fun ensureSeeded() {
        if (done) return
        mutex.withLock {
            if (done) return
            db.withWriteTransaction {
                val exercises = db.exerciseDao()
                if (exercises.count() == 0) {
                    val ids = exercises.insertAll(seedExercises)
                    val idByName = seedExercises.zip(ids) { e, id -> e.name to id }.toMap()
                    db.tagDao().insert(TagEntity(name = "Not in my gym", kind = TagKind.Unavailable))

                    val programs = db.programDao()
                    val programId = programs.insertProgram(ProgramEntity(name = "Full Body", isActive = true))
                    val dayId = programs.insertDay(ProgramDayEntity(programId = programId, position = 0, name = "Workout A"))
                    programs.insertExercises(
                        seedProgram.mapIndexed { i, item ->
                            ProgramExerciseEntity(
                                dayId = dayId,
                                exerciseId = idByName.getValue(item.name),
                                position = i,
                                repMin = item.reps,
                                repMax = item.reps,
                                setTypes = List(item.sets) { SetType.Working },
                                note = item.note,
                            )
                        }
                    )
                    if (benchHistory) {
                        for (daysBack in BenchHistoryDays) seedWorkout(dayId, idByName, seedLoggedDate.minusDays(daysBack))
                    }
                    seedWorkout(dayId, idByName, seedLoggedDate)
                }
            }
            done = true
        }
    }

    /** The first real gym session, so prefill starts from what was actually lifted. */
    private suspend fun seedWorkout(dayId: Long, idByName: Map<String, Long>, date: LocalDate) {
        val workouts = db.workoutDao()
        val workoutId = workouts.insertWorkout(WorkoutEntity(date = date, dayId = dayId, position = 0))
        val at = date.atStartOfDay(ZoneId.systemDefault()).toInstant()
        seedProgram.forEachIndexed { i, item ->
            val exerciseId = idByName.getValue(item.name)
            val sets = List(item.sets) { SetType.Working }
            val workoutExerciseId = workouts.insertExercise(
                WorkoutExerciseEntity(
                    workoutId = workoutId,
                    exerciseId = exerciseId,
                    position = i,
                    repMin = item.reps,
                    repMax = item.reps,
                    setTypes = sets,
                    note = item.note,
                )
            )
            workouts.insertSets(
                sets.mapIndexed { n, type ->
                    SetLogEntity(
                        workoutExerciseId = workoutExerciseId,
                        exerciseId = exerciseId,
                        position = n,
                        weightGrams = (item.loggedKg * 1000).toInt(),
                        reps = item.reps,
                        type = type,
                        completedAt = at,
                    )
                }
            )
        }
    }
}

/** Mon/Wed/Fri-like spacing over four weeks before the first logged session. */
private val BenchHistoryDays = listOf(30L, 28L, 26L, 23L, 21L, 19L, 16L, 14L, 12L, 9L, 7L, 5L, 2L)
