package app.liftbook.data.markdown

import app.liftbook.data.model.Muscle
import app.liftbook.data.model.MuscleGroup
import app.liftbook.data.model.SetType
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.time.temporal.IsoFields
import kotlin.math.roundToInt

data class ReportExercise(val name: String, val muscles: List<Muscle>, val sets: List<MdSet>)

data class ReportWorkout(val date: LocalDate, val feel: Int?, val exercises: List<ReportExercise>)

data class ReportInput(
    val today: LocalDate,
    val program: MdDoc.Program,
    /** Workouts in the report window, any order. */
    val workouts: List<ReportWorkout>,
    val liked: List<String>,
    val avoid: List<String>,
    val customTags: Map<String, List<String>>,
    /** The app's own focus suggestions, already worded. */
    val focus: List<String> = emptyList(),
)

const val ReportWeeks = 12L

/** Epley estimate; reps above 12 say little about a max, so they are left out. */
fun e1rmGrams(weightGrams: Int, reps: Int): Int? =
    if (reps in 1..12 && weightGrams > 0) (weightGrams * (1 + reps / 30.0)).roundToInt() else null

private fun MdSet.counts() = type != SetType.WarmUp

/** The Markdown report for "Export for AI": program, summaries, compact logs and how to reply. */
fun aiReport(input: ReportInput): String = buildString {
    val workouts = input.workouts.sortedBy { it.date }
    val programNames = input.program.days.flatMap { d -> d.exercises.map { it.name } }

    appendLine("---")
    appendLine("format: $FormatVersion")
    appendLine("type: ai-report")
    appendLine("generated: ${input.today}")
    appendLine("---")
    appendLine()
    appendLine("# Liftbook report")
    appendLine()
    appendLine(Instruction)
    appendLine()

    appendLine("## Program")
    appendLine()
    appendLine("```markdown")
    append(LiftbookMarkdown.write(input.program))
    appendLine("```")
    appendLine()

    appendLine("## Summary")
    appendLine()
    if (workouts.isEmpty()) {
        appendLine("No workouts logged in the last $ReportWeeks weeks.")
    } else {
        val perWeek = workouts.groupBy { isoWeek(it.date) }.toSortedMap()
        appendLine("- Workouts per week: " + perWeek.entries.joinToString(", ") { "${it.key} ${it.value.size}" })
        val feels = workouts.mapNotNull { it.feel }
        if (feels.isNotEmpty()) appendLine("- Average feel: ${"%.1f".format(java.util.Locale.ROOT, feels.average())} of 10 (${feels.size} rated)")
        appendLine()

        appendLine("### Lifts")
        appendLine()
        val byExercise = LinkedHashMap<String, MutableList<Pair<LocalDate, List<MdSet>>>>()
        for (w in workouts) for (e in w.exercises) {
            val sets = e.sets.filter { it.counts() }
            if (sets.isNotEmpty()) byExercise.getOrPut(e.name) { ArrayList() } += w.date to sets
        }
        val ordered = programNames.filter { it in byExercise } + byExercise.keys.filter { it !in programNames }
        val stalled = ArrayList<String>()
        for (name in ordered) {
            val sessions = byExercise.getValue(name)
            val first = sessions.first()
            val last = sessions.last()
            val firstBest = first.second.mapNotNull { e1rmGrams(it.weightGrams, it.reps) }.maxOrNull()
            val lastBest = last.second.mapNotNull { e1rmGrams(it.weightGrams, it.reps) }.maxOrNull()
            append("- $name: ")
            append(if (sessions.size == 1) "top set ${topSet(first.second)}" else "top set ${topSet(first.second)} → ${topSet(last.second)}")
            if (firstBest != null && lastBest != null) {
                append(", e1RM ${LiftbookMarkdown.kg(round500(firstBest))}")
                if (sessions.size > 1) {
                    append(" → ${LiftbookMarkdown.kg(round500(lastBest))} kg")
                    val pct = (lastBest - firstBest) * 100.0 / firstBest
                    append(" (${if (pct >= 0) "+" else ""}${"%.1f".format(java.util.Locale.ROOT, pct)}%)")
                } else {
                    append(" kg")
                }
            }
            appendLine(" over ${sessions.size} session${if (sessions.size == 1) "" else "s"}")
            stalledWeeks(sessions, input.today)?.let { stalled += "$name ($it weeks)" }
        }
        if (stalled.isNotEmpty()) {
            appendLine()
            appendLine("Stalled (no new best e1RM for 3+ weeks over 3+ sessions): ${stalled.joinToString(", ")}")
        }
        appendLine()

        appendLine("### Weekly working sets per muscle group")
        appendLine()
        val weeks = perWeek.size.coerceAtLeast(1)
        val setsPerGroup = HashMap<MuscleGroup, Int>()
        for (w in workouts) for (e in w.exercises) {
            val count = e.sets.count { it.counts() }
            for (g in e.muscles.map { it.group }.distinct()) setsPerGroup.merge(g, count, Int::plus)
        }
        appendLine(
            MuscleGroup.entries.joinToString(", ") { g ->
                "$g ${"%.1f".format(java.util.Locale.ROOT, (setsPerGroup[g] ?: 0).toDouble() / weeks)}"
            } + " (average over $weeks week${if (weeks == 1) "" else "s"} with workouts)"
        )
        appendLine()

        if (input.focus.isNotEmpty()) {
            appendLine("### Focus (the app's suggestions)")
            appendLine()
            for (line in input.focus) appendLine("- $line")
            appendLine()
        }

        val recent = workouts.takeLast(3)
        val skipped = programNames.filter { name ->
            recent.none { w -> w.exercises.any { it.name == name && it.sets.any { s -> s.counts() } } }
        }
        if (recent.size >= 3 && skipped.isNotEmpty()) {
            appendLine("### Skipped")
            appendLine()
            appendLine("In the program but not logged in the last 3 workouts: ${skipped.joinToString(", ")}")
            appendLine()
        }
    }

    appendLine("## Preferences")
    appendLine()
    appendLine("- Liked: ${input.liked.ifEmpty { listOf("none") }.joinToString(", ")}")
    appendLine("- Avoid (disliked or not available in my gym): ${input.avoid.ifEmpty { listOf("none") }.joinToString(", ")}")
    for ((name, tags) in input.customTags) appendLine("- $name: ${tags.joinToString(", ")}")
    appendLine()

    appendLine("## Log")
    appendLine()
    if (workouts.isEmpty()) appendLine("Nothing logged yet.")
    for (w in workouts.asReversed()) {
        append("- ${w.date}")
        if (w.feel != null) append(" (feel ${w.feel})")
        append(": ")
        appendLine(
            w.exercises.filter { e -> e.sets.isNotEmpty() }.joinToString("; ") { e -> "${e.name} ${compactSets(e.sets)}" }
                .ifEmpty { "nothing logged" }
        )
    }
}

private val Instruction = """
I log my gym workouts in Liftbook. I train by feel and don't chase numbers, so keep advice short and practical.
Please reply with:

1. A few bullet points of advice.
2. Only if you recommend program changes: the full revised program as a fenced markdown block in exactly the format under "Program" below (same front matter with type: program, same line format). Avoid exercises listed under "Avoid".
3. Optionally, short focus notes (under 80 characters each) as another fenced markdown block whose front matter has format: liftbook/1 and type: focus, followed by one line per note: "- Exercise name | note".
""".trim()

private fun isoWeek(date: LocalDate) =
    "%d-W%02d".format(date.get(IsoFields.WEEK_BASED_YEAR), date.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR))

private fun topSet(sets: List<MdSet>): String {
    val top = sets.maxWith(compareBy<MdSet> { it.weightGrams }.thenBy { it.reps })
    return "${LiftbookMarkdown.kg(top.weightGrams)} × ${top.reps}"
}

private fun round500(grams: Int) = (grams + 250) / 500 * 500

/** "100×8,8,7" when the weight stays the same, "60×10 80×8,8" otherwise. */
private fun compactSets(sets: List<MdSet>): String {
    val groups = ArrayList<Pair<Int, MutableList<String>>>()
    for (s in sets) {
        val reps = s.reps.toString() + when (s.type) {
            SetType.WarmUp -> "w"
            SetType.Drop -> "d"
            SetType.Failure -> "f"
            SetType.Working -> ""
        }
        if (groups.lastOrNull()?.first == s.weightGrams) groups.last().second += reps
        else groups += s.weightGrams to mutableListOf(reps)
    }
    return groups.joinToString(" ") { (w, reps) -> "${LiftbookMarkdown.kg(w)}×${reps.joinToString(",")}" }
}

/** Weeks since the best e1RM, when that best is 3+ weeks old and 3+ sessions came after it. */
private fun stalledWeeks(sessions: List<Pair<LocalDate, List<MdSet>>>, today: LocalDate): Int? {
    val bests = sessions.map { (date, sets) -> date to (sets.mapNotNull { e1rmGrams(it.weightGrams, it.reps) }.maxOrNull() ?: 0) }
    if (bests.size < 4) return null
    val peakIndex = bests.indices.maxBy { bests[it].second }
    if (bests.size - 1 - peakIndex < 3) return null
    val weeks = ChronoUnit.WEEKS.between(bests[peakIndex].first, today).toInt()
    return weeks.takeIf { it >= 3 }
}
