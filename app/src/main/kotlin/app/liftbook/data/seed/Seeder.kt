package app.liftbook.data.seed

import androidx.room3.withWriteTransaction
import app.liftbook.data.SettingsStore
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
 * Fills an empty database with the exercise library and the starting program, and tops up older
 * installs once per [SeedVersion]. [benchHistory] adds weeks of invented workouts, only
 * in the benchmark build, so pager and history paths have data.
 */
class Seeder(
    private val db: LiftbookDatabase,
    private val settings: SettingsStore,
    private val benchHistory: Boolean = false,
) {
    private val mutex = Mutex()

    @Volatile
    private var done = false

    suspend fun ensureSeeded() {
        if (done) return
        mutex.withLock {
            if (done) return
            val version = settings.seedVersionNow()
            db.withWriteTransaction {
                if (db.exerciseDao().count() == 0) seedFresh()
                else if (version < SeedVersion) topUp()
            }
            if (version < SeedVersion) settings.setSeedVersion(SeedVersion)
            done = true
        }
    }

    private suspend fun seedFresh() {
        val ids = db.exerciseDao().insertAll(seedExercises)
        val idByName = seedExercises.zip(ids) { e, id -> e.name to id }.toMap()
        db.tagDao().insert(TagEntity(name = "Not in my gym", kind = TagKind.Unavailable))
        val programId = db.programDao().insertProgram(ProgramEntity(name = "Full Body", isActive = true))
        val dayIds = seedDays.mapIndexed { i, day -> insertDay(programId, i, day, idByName) }
        if (benchHistory) {
            // Ends on the last day of the program, so today opens on the first with values to prefill.
            repeat(BenchWorkouts) { n ->
                val day = n % seedDays.size
                seedWorkout(dayIds[day], seedDays[day], idByName, LocalDate.now().minusDays((BenchWorkouts - n) * 7L / 3), n)
            }
        }
    }

    /** Library additions for every older install. */
    private suspend fun topUp() {
        val existing = db.exerciseDao().names().mapTo(HashSet()) { it.name.lowercase() }
        val missing = seedExercises.filter { it.name.lowercase() !in existing }
        if (missing.isNotEmpty()) db.exerciseDao().insertAll(missing)
    }

    private suspend fun insertDay(programId: Long, position: Int, day: SeedDay, idByName: Map<String, Long>): Long {
        val programs = db.programDao()
        val dayId = programs.insertDay(ProgramDayEntity(programId = programId, position = position, name = day.name))
        programs.insertExercises(
            day.items.mapIndexed { i, item ->
                ProgramExerciseEntity(
                    dayId = dayId,
                    exerciseId = idByName.getValue(item.name),
                    position = i,
                    repMin = item.repMin,
                    repMax = item.repMax,
                    setTypes = List(item.sets) { SetType.Working },
                    note = item.note,
                )
            }
        )
        return dayId
    }

    /** The [n]th invented workout: weights and reps climb slowly, so charts and records have a trend. */
    private suspend fun seedWorkout(dayId: Long, day: SeedDay, idByName: Map<String, Long>, date: LocalDate, n: Int) {
        val workouts = db.workoutDao()
        val workoutId = workouts.insertWorkout(WorkoutEntity(date = date, dayId = dayId, position = 0, feel = 6 + n * 7 % 4))
        var at = date.atTime(18, 0).atZone(ZoneId.systemDefault()).toInstant()
        day.items.forEachIndexed { i, item ->
            val exerciseId = idByName.getValue(item.name)
            val types = List(item.sets) { SetType.Working }
            val workoutExerciseId = workouts.insertExercise(
                WorkoutExerciseEntity(
                    workoutId = workoutId,
                    exerciseId = exerciseId,
                    position = i,
                    repMin = item.repMin,
                    repMax = item.repMax,
                    setTypes = types,
                    note = item.note,
                )
            )
            val startKg = benchStartKg.getValue(item.name)
            val kg = startKg + startKg * n / (BenchWorkouts * 4)
            val reps = item.repMin + n / seedDays.size % (item.repMax - item.repMin + 1)
            workouts.insertSets(
                types.mapIndexed { set, type ->
                    at = at.plusSeconds(150)
                    SetLogEntity(
                        workoutExerciseId = workoutExerciseId,
                        exerciseId = exerciseId,
                        position = set,
                        weightGrams = kg * 1000,
                        reps = reps,
                        type = type,
                        completedAt = at,
                    )
                }
            )
        }
    }
}

/** Bumped when the library has something new for existing installs. */
private const val SeedVersion = 9

/** Ten weeks at three workouts a week. */
private const val BenchWorkouts = 30
