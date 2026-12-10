package app.liftbook.data

import app.liftbook.data.db.StatExercise
import app.liftbook.data.db.StatSet
import app.liftbook.data.markdown.e1rmGrams
import app.liftbook.data.model.Muscle
import app.liftbook.data.model.MuscleGroup
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.Locale

/** Muscles as the focus card names them: close neighbours merged, indirect ones left out. */
enum class FocusArea(val muscles: List<Muscle>, val group: MuscleGroup) {
    Chest(listOf(Muscle.Chest, Muscle.UpperChest), MuscleGroup.Chest),
    Back(listOf(Muscle.Lats, Muscle.UpperBack), MuscleGroup.Back),
    SideDelts(listOf(Muscle.SideDelts), MuscleGroup.Shoulders),
    RearDelts(listOf(Muscle.RearDelts), MuscleGroup.Shoulders),
    Biceps(listOf(Muscle.Biceps), MuscleGroup.Arms),
    Triceps(listOf(Muscle.Triceps), MuscleGroup.Arms),
    Quads(listOf(Muscle.Quads), MuscleGroup.Legs),
    Hamstrings(listOf(Muscle.Hamstrings), MuscleGroup.Legs),
    Glutes(listOf(Muscle.Glutes), MuscleGroup.Legs),
    Calves(listOf(Muscle.Calves), MuscleGroup.Legs),
    Abs(listOf(Muscle.Abs, Muscle.Obliques), MuscleGroup.Core),
}

sealed interface FocusItem {
    /** Fewer weekly sets than the ~10 that studies tie to growth (Schoenfeld's dose-response work). */
    data class LowVolume(val area: FocusArea, val setsPerWeek: Float) : FocusItem

    /** No new best e1RM for [weeks] weeks, over at least two sessions since. */
    data class Stalled(val exerciseId: Long, val name: String, val weeks: Int) : FocusItem

    /** Pull sets lag push sets ([morePull]), or the other way round. */
    data class Balance(val morePull: Boolean, val push: Float, val pull: Float) : FocusItem
}

data class Focus(
    /** True when there isn't two weeks of history yet, so the numbers come from the program at one round a week. */
    val fromProgram: Boolean,
    val setsPerWeek: Map<FocusArea, Float>,
    val items: List<FocusItem>,
)

/** One program row: its exercise and how many working sets it has. */
data class PlanSets(val exerciseId: Long, val sets: Int)

const val FocusTargetSets = 10
private const val WindowDays = 28L
private const val MinHistoryDays = 14L
private const val StallWeeks = 4
private const val MaxItems = 3

/**
 * What to put more work into: muscles under [FocusTargetSets] weekly working sets (main muscles
 * count 1, secondary 0.5), lifts with no new best for [StallWeeks]+ weeks, and push vs pull balance.
 */
fun focus(today: LocalDate, sets: List<StatSet>, exercises: Map<Long, StatExercise>, program: List<PlanSets>): Focus {
    val counted = sets.filter { it.counts() }
    val first = counted.minOfOrNull { it.date }
    val fromProgram = first == null || ChronoUnit.DAYS.between(first, today) < MinHistoryDays

    // (exercise, working sets per week) pairs, from the log or from one round of the program.
    val weekly: List<Pair<Long, Float>> = if (fromProgram) {
        program.map { it.exerciseId to it.sets.toFloat() }
    } else {
        val from = maxOf(first!!, today.minusDays(WindowDays - 1))
        // Whole weeks, so a window that starts mid-week isn't averaged over a fraction of one.
        val weeks = ((ChronoUnit.DAYS.between(from, today) + 7) / 7).toFloat()
        counted.filter { !it.date.isBefore(from) }
            .groupingBy { it.exerciseId }.eachCount()
            .map { (id, n) -> id to n / weeks }
    }

    val perArea = FocusArea.entries.associateWith { 0f }.toMutableMap()
    var push = 0f
    var pull = 0f
    for ((id, n) in weekly) {
        val e = exercises[id] ?: continue
        val primary = e.primaryMuscles.toSet()
        val secondary = e.secondaryMuscles.toSet() - primary
        for (area in FocusArea.entries) {
            when {
                area.muscles.any { it in primary } -> perArea[area] = perArea.getValue(area) + n
                area.muscles.any { it in secondary } -> perArea[area] = perArea.getValue(area) + n / 2
            }
        }
        when (e.primaryMuscles.firstOrNull()) {
            Muscle.Chest, Muscle.UpperChest, Muscle.FrontDelts, Muscle.Triceps -> push += n
            Muscle.Lats, Muscle.UpperBack, Muscle.RearDelts -> pull += n
            else -> Unit
        }
    }

    val low = perArea.filter { it.value < FocusTargetSets }.entries.sortedBy { it.value }
        .map { FocusItem.LowVolume(it.key, it.value) }
    val stalled = if (fromProgram) emptyList() else stalls(today, counted, exercises, program.map { it.exerciseId }.toSet())
    val balance = when {
        push > 0 && pull < push * 0.8f -> listOf(FocusItem.Balance(morePull = true, push, pull))
        pull > 0 && push < pull * 0.8f -> listOf(FocusItem.Balance(morePull = false, push, pull))
        else -> emptyList()
    }
    // Two volume gaps, a stall and a balance note at most, so one kind can't crowd out the rest.
    val picked = (low.take(2) + stalled.take(1) + balance).toMutableList()
    picked += (low.drop(2) + stalled.drop(1)).take((MaxItems - picked.size).coerceAtLeast(0))
    return Focus(fromProgram, perArea, picked.take(MaxItems))
}

/** Program lifts whose best e1RM is [StallWeeks]+ weeks old with two or more sessions since; longest first. */
private fun stalls(today: LocalDate, sets: List<StatSet>, exercises: Map<Long, StatExercise>, inProgram: Set<Long>): List<FocusItem.Stalled> =
    sets.filter { it.exerciseId in inProgram }.groupBy { it.exerciseId }.mapNotNull { (id, rows) ->
        val sessions = rows.groupBy { it.workoutId }.values
            .mapNotNull { s -> s.mapNotNull { e1rmGrams(it.weightGrams, it.reps) }.maxOrNull()?.let { s.first().date to it } }
            .sortedBy { it.first }
        val best = sessions.maxByOrNull { it.second } ?: return@mapNotNull null
        // The first time the best was reached; matching it later isn't progress.
        val bestDate = sessions.first { it.second == best.second }.first
        val weeks = (ChronoUnit.DAYS.between(bestDate, today) / 7).toInt()
        val since = sessions.count { it.first.isAfter(bestDate) }
        if (weeks >= StallWeeks && since >= 2) FocusItem.Stalled(id, exercises[id]?.name ?: return@mapNotNull null, weeks) else null
    }.sortedByDescending { it.weeks }

/** Plain English lines for the AI export. */
fun focusLines(focus: Focus): List<String> = focus.items.map { item ->
    when (item) {
        is FocusItem.LowVolume -> "${item.area}: ${oneDecimal(item.setsPerWeek)} working sets a week (aim for $FocusTargetSets+)"
        is FocusItem.Stalled -> "${item.name}: no new best e1RM in ${item.weeks} weeks"
        is FocusItem.Balance ->
            if (item.morePull) "Pulling: ${oneDecimal(item.pull)} pull vs ${oneDecimal(item.push)} push sets a week"
            else "Pushing: ${oneDecimal(item.push)} push vs ${oneDecimal(item.pull)} pull sets a week"
    }
}

private fun oneDecimal(v: Float) = String.format(Locale.ROOT, "%.1f", v)
