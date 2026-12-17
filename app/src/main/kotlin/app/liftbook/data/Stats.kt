package app.liftbook.data

import app.liftbook.data.db.BodyWeightEntity
import app.liftbook.data.db.SessionEntity
import app.liftbook.data.db.StatExercise
import app.liftbook.data.db.StatSet
import app.liftbook.data.markdown.e1rmGrams
import app.liftbook.data.model.BodyWeightSource
import app.liftbook.data.model.Equipment
import app.liftbook.data.model.MuscleGroup
import app.liftbook.data.model.SetType
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

enum class StatsRange(val weeks: Int?) { Weeks4(4), Weeks12(12), Year(52), All(null) }

data class LiftTrend(
    val exerciseId: Long,
    val name: String,
    val group: MuscleGroup,
    /** Best e1RM per workout in the range, oldest first. */
    val points: List<Int>,
    val current: Int,
    val change: Int,
)

enum class RecordKind { Weight, E1rm }

data class PersonalRecord(
    val date: LocalDate,
    val exerciseId: Long,
    val name: String,
    val weightGrams: Int,
    val reps: Int,
    val kind: RecordKind,
)

data class WeightPoint(val id: Long, val date: LocalDate, val grams: Int, val averageGrams: Int)

data class Stats(
    val weekStarts: List<LocalDate>,
    val workoutsPerWeek: List<Int>,
    /** Average over the weeks since the first workout in the range, so a new user isn't penalised for empty weeks before it. */
    val averagePerWeek: Float,
    val totalWorkouts: Int,
    val streakWeeks: Int,
    /** Monday of the first column of the visits grid. */
    val gridStart: LocalDate,
    /** One cell per day from [gridStart]: -1 no workout, 0 workout without feel, 1-10 its feel. */
    val grid: IntArray,
    /** Average session length per week; null where no session had a known length. */
    val minutesPerWeek: List<Int?>,
    val averageMinutes: Int?,
    val lifts: List<LiftTrend>,
    /** Working sets per week, indexed by [MuscleGroup.ordinal]. */
    val setsPerWeek: List<IntArray>,
    val tonnagePerWeek: List<Long>,
    val feelPerWeek: List<Float?>,
    val averageFeel: Float?,
    val records: List<PersonalRecord>,
    val bodyWeight: List<WeightPoint>,
    val hasWorkouts: Boolean,
    /** Always the last four weeks (or the program), whatever range is picked. */
    val focus: Focus? = null,
    /** Lifetime, whatever range is picked. */
    val overall: OverallStrength? = null,
)

/**
 * Average change of every lift's best e1RM against its own first session, one point per week.
 * A lift keeps its last value in weeks it isn't done, so a rotation never reads as a dip.
 */
data class OverallStrength(val since: LocalDate, val percentPerWeek: List<Float>)

internal fun overallStrength(sets: List<StatSet>): OverallStrength? {
    val counted = sets.filter { it.counts() }
    if (counted.isEmpty()) return null
    val start = weekStart(counted.first().date)
    val first = HashMap<Long, Int>()
    val latest = HashMap<Long, Int>()
    val points = counted.groupBy { ChronoUnit.WEEKS.between(start, weekStart(it.date)).toInt() }
    val weeks = points.keys.max() + 1
    val percent = List(weeks) { w ->
        points[w].orEmpty().groupBy { it.exerciseId }.forEach { (id, rows) ->
            val best = rows.mapNotNull { e1rmGrams(it.weightGrams, it.reps) }.maxOrNull() ?: return@forEach
            first.putIfAbsent(id, best)
            latest[id] = best
        }
        if (latest.isEmpty()) 0f else latest.entries.map { (id, v) -> v.toFloat() / first.getValue(id) - 1f }.average().toFloat() * 100f
    }
    return OverallStrength(counted.first().date, percent)
}

class StatsInput(
    val today: LocalDate,
    val range: StatsRange,
    val zone: ZoneId,
    /** Ordered by date, then completion time. */
    val sets: List<StatSet>,
    val sessions: List<SessionEntity>,
    val exercises: Map<Long, StatExercise>,
    val programExerciseIds: List<Long>,
    val bodyWeights: List<BodyWeightEntity>,
    val programSets: List<PlanSets> = emptyList(),
)

private const val MaxGridWeeks = 53
private const val MinWeeks = 4
private const val MaxRecords = 6

internal fun StatSet.counts() = type != SetType.WarmUp

fun weekStart(date: LocalDate): LocalDate = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

fun computeStats(input: StatsInput): Stats {
    val current = weekStart(input.today)
    val firstData = listOfNotNull(input.sets.firstOrNull()?.date, input.bodyWeights.minOfOrNull { it.date }).minOrNull()
    val weekCount = input.range.weeks
        ?: firstData?.let { (ChronoUnit.WEEKS.between(weekStart(it), current).toInt() + 1).coerceAtLeast(MinWeeks) }
        ?: MinWeeks
    val first = current.minusWeeks(weekCount - 1L)
    val weekStarts = List(weekCount) { first.plusWeeks(it.toLong()) }
    fun weekIndex(date: LocalDate) = ChronoUnit.WEEKS.between(first, weekStart(date)).toInt()

    val workouts = input.sets.groupBy { it.workoutId }
    val workoutDates = workouts.mapValues { it.value.first().date }

    val perWeek = IntArray(weekCount)
    val feelSum = IntArray(weekCount)
    val feelCount = IntArray(weekCount)
    val sets = List(weekCount) { IntArray(MuscleGroup.entries.size) }
    val tonnage = LongArray(weekCount)
    for ((_, rows) in workouts) {
        val w = weekIndex(rows.first().date)
        if (w !in 0 until weekCount) continue
        perWeek[w]++
        rows.first().feel?.let { feelSum[w] += it; feelCount[w]++ }
        for (s in rows) {
            if (!s.counts()) continue
            val group = input.exercises[s.exerciseId]?.primaryMuscles?.firstOrNull()?.group ?: continue
            sets[w][group.ordinal]++
            tonnage[w] += s.weightGrams.toLong() * s.reps
        }
    }

    val gridWeeks = minOf(weekCount, MaxGridWeeks)
    val gridStart = current.minusWeeks(gridWeeks - 1L)
    val grid = IntArray(gridWeeks * 7) { -1 }
    for ((_, rows) in workouts) {
        val day = ChronoUnit.DAYS.between(gridStart, rows.first().date).toInt()
        if (day in grid.indices) grid[day] = maxOf(grid[day], rows.first().feel ?: 0)
    }

    val spans = workouts.mapValues { (_, rows) -> rows.minOf { it.completedAt } to rows.maxOf { it.completedAt } }
    val minuteSum = LongArray(weekCount)
    val minuteCount = IntArray(weekCount)
    for (session in input.sessions) {
        val span = spans[session.workoutId]
        val duration = sessionDuration(session, span?.first, span?.second) ?: continue
        val w = weekIndex(session.startedAt.atZone(input.zone).toLocalDate())
        if (w !in 0 until weekCount) continue
        minuteSum[w] += duration.toMinutes()
        minuteCount[w]++
    }

    val inRange = input.sets.filter { !it.date.isBefore(first) }
    val lifts = input.programExerciseIds.distinct().mapNotNull { id ->
        val exercise = input.exercises[id] ?: return@mapNotNull null
        val points = inRange.asSequence()
            .filter { it.exerciseId == id && it.counts() }
            .groupBy { it.workoutId }
            .values
            .mapNotNull { rows -> rows.mapNotNull { e1rmGrams(it.weightGrams, it.reps) }.maxOrNull() }
        if (points.isEmpty()) return@mapNotNull null
        LiftTrend(id, exercise.name, exercise.primaryMuscles.first().group, points, points.last(), points.last() - points.first())
    }

    val visits = workouts.size
    val workoutWeeks = workoutDates.values.map { weekStart(it) }.toHashSet()
    var streakWeek = if (current in workoutWeeks) current else current.minusWeeks(1)
    var streak = 0
    while (streakWeek in workoutWeeks) {
        streak++
        streakWeek = streakWeek.minusWeeks(1)
    }

    val minutesPerWeek = List(weekCount) { if (minuteCount[it] == 0) null else (minuteSum[it] / minuteCount[it]).toInt() }
    val totalMinutes = minuteSum.sum()
    val totalSessions = minuteCount.sum()

    // One point per day; a typed entry wins over one read from Health Connect.
    val weights = input.bodyWeights.groupBy { it.date }
        .map { (_, day) -> day.firstOrNull { it.source == BodyWeightSource.Manual } ?: day.first() }
        .sortedBy { it.date }
    val bodyWeight = weights.mapIndexedNotNull { i, e ->
        if (e.date.isBefore(first)) return@mapIndexedNotNull null
        val window = weights.subList(0, i + 1).filter { !it.date.isBefore(e.date.minusDays(6)) }
        WeightPoint(e.id, e.date, e.grams, window.sumOf { it.grams } / window.size)
    }

    return Stats(
        weekStarts = weekStarts,
        workoutsPerWeek = perWeek.toList(),
        averagePerWeek = perWeek.indexOfFirst { it > 0 }.let { i -> if (i < 0) 0f else perWeek.sum().toFloat() / (weekCount - i) },
        totalWorkouts = perWeek.sum(),
        streakWeeks = streak,
        gridStart = gridStart,
        grid = grid,
        minutesPerWeek = minutesPerWeek,
        averageMinutes = if (totalSessions == 0) null else (totalMinutes / totalSessions).toInt(),
        lifts = lifts,
        setsPerWeek = sets,
        tonnagePerWeek = tonnage.toList(),
        feelPerWeek = List(weekCount) { if (feelCount[it] == 0) null else feelSum[it].toFloat() / feelCount[it] },
        averageFeel = if (feelCount.sum() == 0) null else feelSum.sum().toFloat() / feelCount.sum(),
        records = records(input.sets, input.exercises).filter { !it.date.isBefore(first) }.take(MaxRecords),
        bodyWeight = bodyWeight,
        hasWorkouts = visits > 0,
        focus = focus(input.today, input.sets, input.exercises, input.programSets),
        overall = overallStrength(input.sets),
    )
}

/** Sets that beat every earlier set of the same exercise, newest first; one per exercise per workout. */
fun records(sets: List<StatSet>, exercises: Map<Long, StatExercise>): List<PersonalRecord> {
    val bestWeight = HashMap<Long, Int>()
    val bestE1rm = HashMap<Long, Int>()
    val out = ArrayList<PersonalRecord>()
    for ((_, rows) in sets.groupBy { it.workoutId }) {
        for ((exerciseId, own) in rows.filter { it.counts() }.groupBy { it.exerciseId }) {
            val name = exercises[exerciseId]?.name ?: continue
            val prevWeight = bestWeight[exerciseId]
            val prevE1rm = bestE1rm[exerciseId]
            val top = own.maxWith(compareBy<StatSet> { it.weightGrams }.thenBy { it.reps })
            val topE1rm = own.maxByOrNull { e1rmGrams(it.weightGrams, it.reps) ?: 0 }
            val e1rm = topE1rm?.let { e1rmGrams(it.weightGrams, it.reps) }
            // The first session of an exercise sets the baseline; it is not a record.
            if (prevWeight != null && top.weightGrams > prevWeight) {
                out += PersonalRecord(top.date, exerciseId, name, top.weightGrams, top.reps, RecordKind.Weight)
            } else if (prevE1rm != null && e1rm != null && e1rm > prevE1rm) {
                out += PersonalRecord(topE1rm.date, exerciseId, name, topE1rm.weightGrams, topE1rm.reps, RecordKind.E1rm)
            }
            bestWeight[exerciseId] = maxOf(prevWeight ?: 0, top.weightGrams)
            if (e1rm != null) bestE1rm[exerciseId] = maxOf(prevE1rm ?: 0, e1rm)
        }
    }
    return out.asReversed()
}

data class ExerciseSession(
    val workoutId: Long,
    val date: LocalDate,
    val feel: Int?,
    /** Working sets as (weight, reps), in logged order. */
    val sets: List<Pair<Int, Int>>,
    val topWeight: Int,
    val topReps: Int,
    val e1rm: Int?,
)

data class ExerciseHistory(
    /** Oldest first. */
    val sessions: List<ExerciseSession>,
    val heaviest: ExerciseSession?,
    val bestE1rm: ExerciseSession?,
    /** Most reps in one set, with its weight and date. */
    val mostReps: Triple<Int, Int, LocalDate>?,
)

/** Percent of body weight an exercise moves on top of its added weight; 0 where it isn't counted. */
internal fun bodyweightPercent(exercise: StatExercise?): Int {
    if (exercise?.equipment != Equipment.Bodyweight) return 0
    val name = exercise.name.lowercase()
    return when {
        "pull-up" in name || "chin-up" in name || "dip" in name -> 100
        "push-up" in name -> 65
        else -> 0
    }
}

/**
 * Logged weight is only what was added (0 for a plain pull-up); stats count the body too, from the
 * latest weigh-in on or before the set (the first one for older sets). Without any weigh-in, sets stay as logged.
 */
fun withBodyweight(sets: List<StatSet>, exercises: Map<Long, StatExercise>, weights: List<BodyWeightEntity>): List<StatSet> {
    if (weights.isEmpty()) return sets
    val sorted = weights.sortedBy { it.date }
    return sets.map { s ->
        val percent = bodyweightPercent(exercises[s.exerciseId])
        if (percent == 0) return@map s
        val body = sorted.lastOrNull { !it.date.isAfter(s.date) } ?: sorted.first()
        s.copy(weightGrams = s.weightGrams + body.grams * percent / 100)
    }
}

fun exerciseHistory(sets: List<StatSet>): ExerciseHistory {
    val sessions = sets.filter { it.counts() }.groupBy { it.workoutId }.map { (id, rows) ->
        val top = rows.maxWith(compareBy<StatSet> { it.weightGrams }.thenBy { it.reps })
        ExerciseSession(
            workoutId = id,
            date = rows.first().date,
            feel = rows.first().feel,
            sets = rows.map { it.weightGrams to it.reps },
            topWeight = top.weightGrams,
            topReps = top.reps,
            e1rm = rows.mapNotNull { e1rmGrams(it.weightGrams, it.reps) }.maxOrNull(),
        )
    }.sortedBy { it.date }
    val mostReps = sets.filter { it.counts() }.maxWithOrNull(compareBy<StatSet> { it.reps }.thenBy { it.weightGrams })
    return ExerciseHistory(
        sessions = sessions,
        heaviest = sessions.maxWithOrNull(compareBy<ExerciseSession> { it.topWeight }.thenBy { it.topReps }),
        bestE1rm = sessions.filter { it.e1rm != null }.maxByOrNull { it.e1rm!! },
        mostReps = mostReps?.let { Triple(it.reps, it.weightGrams, it.date) },
    )
}
