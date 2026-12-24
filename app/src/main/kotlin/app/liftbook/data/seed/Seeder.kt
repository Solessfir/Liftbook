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
 * installs once per [SeedVersion]. [benchHistory] adds weeks of earlier workouts, only in the
 * benchmark build, so pager and history paths have data.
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
                else if (version < SeedVersion) topUp(version)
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
        val first = seedDays.first()
        if (benchHistory) {
            for (daysBack in BenchHistoryDays) seedWorkout(dayIds.first(), first, idByName, seedLoggedDate.minusDays(daysBack))
        }
        seedWorkout(dayIds.first(), first, idByName, seedLoggedDate)
    }

    /**
     * Library additions for every older install. Version 2 adds days B and C to a program that still
     * has only its first day; version 3 moves day B's crunch from the cable to the machine; version 4
     * makes every swipe step a whole kilo; version 5 applies the first week's review (more delt and
     * ab work, the disliked overhead extension and standing calf raise swapped out); version 6 fixes
     * the 2026-12-17 log and stops counting the EZ bar, whose plates are logged on their own; version 7
     * keeps that day's skipped lifts, greyed out, instead of dropping them.
     */
    private suspend fun topUp(from: Int) {
        val existing = db.exerciseDao().names().associateBy { it.name.lowercase() }
        val missing = seedExercises.filter { it.name.lowercase() !in existing }
        val newIds = if (missing.isEmpty()) emptyList() else db.exerciseDao().insertAll(missing)
        val idByName = existing.values.associate { it.name to it.id } + missing.zip(newIds) { e, id -> e.name to id }
        if (from < 4) db.exerciseDao().wholeKiloSteps()
        val program = db.programDao().activeProgramId() ?: return
        val days = db.programDao().dayCount(program)
        if (from < 2 && days == 1) {
            seedDays.drop(1).forEachIndexed { i, day -> insertDay(program, i + 1, day, idByName) }
        } else if (from < 3) {
            db.programDao().swapInDay(program, "Workout B", idByName.getValue("Cable Crunch"), idByName.getValue("Machine Crunch"))
        }
        if (from < 5) firstWeekReview(program, idByName)
        if (from < 6) db.exerciseDao().setBar(idByName.getValue("EZ-Bar Curl"), 0)
        if (from < 7) fixDec17(idByName)
        if (from < 9) db.programDao().swapInDay(program, "Workout C", idByName.getValue("Preacher Curl"), idByName.getValue("Machine Preacher Curl"))
    }

    private suspend fun firstWeekReview(program: Long, idByName: Map<String, Long>) {
        val programs = db.programDao()
        val id = { name: String -> idByName.getValue(name) }
        programs.swapInDay(program, "Workout C", id("Overhead Triceps Extension"), id("Cable Triceps Pushdown"))
        programs.swapInDay(program, "Workout A", id("Standing Calf Raise"), id("Seated Calf Raise"))
        programs.swapInDay(program, "Workout C", id("Standing Calf Raise"), id("Seated Calf Raise"))
        programs.swapInDay(program, "Workout C", id("Reverse Wrist Curl"), id("Reverse Pec Deck"))
        addTo(program, "Workout B", "Cable Lateral Raise", after = "Seated Dumbbell Press", sets = 2, repMin = 12, repMax = 20, id)
        addTo(program, "Workout A", "Machine Crunch", after = null, sets = 2, repMin = 12, repMax = 15, id)
        db.exerciseDao().setRating(id("Overhead Triceps Extension"), -1)
        db.exerciseDao().setRating(id("Standing Calf Raise"), -1)
    }

    /**
     * That day's machines differed from the plan, and two lifts were skipped; logged values stay.
     * Version 6 dropped the skipped lifts, so version 7 puts them back, marked skipped.
     */
    private suspend fun fixDec17(idByName: Map<String, Long>) {
        val id = { name: String -> idByName.getValue(name) }
        val workouts = db.workoutDao()
        val workoutId = workouts.workoutAt(LocalDate.of(2026, 12, 17), 0) ?: return
        val swaps = mapOf(id("Hack Squat") to id("Seated Leg Press"), id("Barbell Shrug") to id("Machine Front Pulldown"))
        val skipped = listOf(id("Machine Leg Curl"), id("Dumbbell Lateral Raise"))
        val rows = workouts.workoutRows(workoutId)
        val logs = workouts.workoutLogs(workoutId)
        val logged = logs.mapTo(HashSet()) { it.workoutExerciseId }
        val list = rows.map { r ->
            r.copy(exerciseId = swaps[r.exerciseId] ?: r.exerciseId, skipped = r.skipped || (r.exerciseId in skipped && r.id !in logged))
        }.toMutableList()
        val plan = workouts.workout(workoutId)?.dayId?.let { db.programDao().dayRows(it) }.orEmpty()
        var at = list.indexOfFirst { it.exerciseId == id("Machine Front Pulldown") }.let { if (it < 0) list.size else it + 1 }
        for (missing in skipped.filter { s -> list.none { it.exerciseId == s } }) {
            val template = plan.firstOrNull { it.exerciseId == missing }
            list.add(
                at++,
                WorkoutExerciseEntity(
                    workoutId = workoutId, exerciseId = missing, position = 0,
                    repMin = template?.repMin ?: 12, repMax = template?.repMax ?: 12,
                    setTypes = template?.setTypes ?: List(3) { SetType.Working }, skipped = true,
                )
            )
        }
        workouts.clearWorkout(workoutId)
        workouts.insertExercises(list.mapIndexed { i, r -> r.copy(position = i) })
        workouts.insertSets(logs.map { it.copy(id = 0, exerciseId = swaps[it.exerciseId] ?: it.exerciseId) })
    }

    private suspend fun addTo(
        program: Long, day: String, name: String, after: String?, sets: Int, repMin: Int, repMax: Int,
        id: (String) -> Long,
    ) {
        val programs = db.programDao()
        val dayId = programs.dayIdByName(program, day) ?: return
        if (programs.countInDay(dayId, id(name)) > 0) return
        val position = after?.let { programs.positionOf(dayId, id(it))?.plus(1) } ?: programs.nextPosition(dayId)
        programs.shiftPositions(dayId, position)
        programs.insertExercises(
            listOf(
                ProgramExerciseEntity(
                    dayId = dayId, exerciseId = id(name), position = position, repMin = repMin, repMax = repMax,
                    setTypes = List(sets) { SetType.Working },
                )
            )
        )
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

    /** The first real gym session, so prefill starts from what was actually lifted. */
    private suspend fun seedWorkout(dayId: Long, day: SeedDay, idByName: Map<String, Long>, date: LocalDate) {
        val workouts = db.workoutDao()
        val workoutId = workouts.insertWorkout(WorkoutEntity(date = date, dayId = dayId, position = 0))
        val at = date.atStartOfDay(ZoneId.systemDefault()).toInstant()
        day.items.forEachIndexed { i, item ->
            val exerciseId = idByName.getValue(item.name)
            val sets = List(item.sets) { SetType.Working }
            val workoutExerciseId = workouts.insertExercise(
                WorkoutExerciseEntity(
                    workoutId = workoutId,
                    exerciseId = exerciseId,
                    position = i,
                    repMin = item.repMin,
                    repMax = item.repMax,
                    setTypes = sets,
                    note = item.note,
                )
            )
            val grams = item.loggedKg?.let { (it * 1000).toInt() } ?: return@forEachIndexed
            workouts.insertSets(
                sets.mapIndexed { n, type ->
                    SetLogEntity(
                        workoutExerciseId = workoutExerciseId,
                        exerciseId = exerciseId,
                        position = n,
                        weightGrams = grams,
                        reps = item.repMin,
                        type = type,
                        completedAt = at,
                    )
                }
            )
        }
    }
}

/** Bumped when [Seeder.topUp] has something new for existing installs. */
private const val SeedVersion = 9

/** Mon/Wed/Fri-like spacing over four weeks before the first logged session. */
private val BenchHistoryDays = listOf(30L, 28L, 26L, 23L, 21L, 19L, 16L, 14L, 12L, 9L, 7L, 5L, 2L)
