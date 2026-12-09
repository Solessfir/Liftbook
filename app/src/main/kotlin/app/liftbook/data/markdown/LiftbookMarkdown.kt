package app.liftbook.data.markdown

import app.liftbook.data.model.Muscle
import app.liftbook.data.model.SetType
import java.math.BigDecimal
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

/** The `liftbook/1` Markdown format: a readable projection of the DB that a person or an AI can rewrite. */
const val FormatVersion = "liftbook/1"

data class MdSet(val weightGrams: Int, val reps: Int, val type: SetType = SetType.Working)

data class MdExercise(
    val name: String,
    val muscles: List<Muscle>,
    val sets: Int,
    val repMin: Int,
    val repMax: Int,
    val incrementGrams: Int? = null,
    val howTo: String? = null,
    val tags: List<String> = emptyList(),
    /** Null when every set is a working set. */
    val setTypes: List<SetType>? = null,
    val note: String? = null,
    val logged: List<MdSet> = emptyList(),
    /** Source line, for error messages and the diff preview. */
    val line: Int = 0,
)

data class MdDay(val name: String, val exercises: List<MdExercise>)

data class MdWorkout(val date: LocalDate, val feel: Int?, val exercises: List<MdExercise>)

data class MdFocusNote(val exercise: String, val text: String, val line: Int = 0)

sealed interface MdDoc {
    val notes: String?

    data class Program(val name: String, val days: List<MdDay>, override val notes: String? = null) : MdDoc

    data class Week(val week: String, val workouts: List<MdWorkout>, override val notes: String? = null) : MdDoc

    data class Focus(val items: List<MdFocusNote>, override val notes: String? = null) : MdDoc
}

class MdParseException(val line: Int, message: String) : Exception("Line $line: $message")

/** Every block found in a text, plus the prose around them (an AI's free-form advice). */
data class MdText(val docs: List<MdDoc>, val prose: String)

object LiftbookMarkdown {

    // ---- Writing: canonical output ----

    fun write(doc: MdDoc): String = buildString {
        appendLine("---")
        appendLine("format: $FormatVersion")
        when (doc) {
            is MdDoc.Program -> {
                appendLine("type: program")
                appendLine("name: ${doc.name}")
                appendLine("units: kg")
                appendLine("---")
                for (day in doc.days) {
                    appendLine()
                    appendLine("## ${day.name}")
                    appendLine()
                    day.exercises.forEachIndexed { i, e -> writeExercise(i, e, withIncrement = true) }
                }
            }
            is MdDoc.Week -> {
                appendLine("type: week")
                appendLine("week: ${doc.week}")
                appendLine("units: kg")
                appendLine("---")
                for (w in doc.workouts) {
                    appendLine()
                    appendLine("## ${w.date.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH)}, ${w.date}")
                    appendLine()
                    if (w.feel != null) {
                        appendLine("Feel: ${w.feel}")
                        appendLine()
                    }
                    w.exercises.forEachIndexed { i, e -> writeExercise(i, e, withIncrement = false) }
                }
            }
            is MdDoc.Focus -> {
                appendLine("type: focus")
                appendLine("---")
                appendLine()
                for (n in doc.items) appendLine("- ${n.exercise} | ${n.text.oneLine()}")
            }
        }
        doc.notes?.takeIf { it.isNotBlank() }?.let {
            appendLine()
            appendLine("## Notes")
            appendLine()
            appendLine(it.trim())
        }
    }

    private fun StringBuilder.writeExercise(index: Int, e: MdExercise, withIncrement: Boolean) {
        append("${index + 1}. ${e.name}")
        append(" | ").append(e.muscles.joinToString(", ") { it.markdownName() })
        append(" | ").append(scheme(e.sets, e.repMin, e.repMax))
        if (withIncrement && e.incrementGrams != null) append(" | +").append(kg(e.incrementGrams)).append(" kg")
        appendLine()
        e.howTo?.let { appendLine("   - how-to: $it") }
        if (e.tags.isNotEmpty()) appendLine("   - tags: ${e.tags.joinToString(", ")}")
        e.setTypes?.let { types -> appendLine("   - sets: ${types.joinToString(", ") { it.markdownName() }}") }
        e.note?.takeIf { it.isNotBlank() }?.let { appendLine("   - note: ${it.oneLine()}") }
        for (s in e.logged) {
            append("   - ").append(kg(s.weightGrams)).append(" × ").append(s.reps)
            if (s.type != SetType.Working) append(" | ").append(s.type.markdownName())
            appendLine()
        }
    }

    fun scheme(sets: Int, repMin: Int, repMax: Int): String =
        if (repMin == repMax) "$sets × $repMin" else "$sets × $repMin-$repMax"

    fun kg(grams: Int): String = BigDecimal(grams).movePointLeft(3).stripTrailingZeros().toPlainString()

    // ---- Parsing: lenient input, strict structure ----

    /**
     * Finds every `liftbook/1` block in [text]: a whole file, or blocks inside an AI reply, fenced or not.
     * Throws [MdParseException] with a 1-based line number on the first structural error.
     */
    fun parse(text: String): MdText {
        val lines = text.replace("\r\n", "\n").split('\n')
        val starts = lines.indices.filter { i ->
            lines[i].trim() == "---" && lines.getOrNull(i + 1)?.trim()?.startsWith("format:") == true
        }
        if (starts.isEmpty()) throw MdParseException(1, "no liftbook/1 block found")
        val docs = ArrayList<MdDoc>()
        val inBlock = BooleanArray(lines.size)
        // Our own report pasted back: its summaries are not advice.
        var pastedReport = false
        for ((n, start) in starts.withIndex()) {
            val limit = starts.getOrElse(n + 1) { lines.size }
            // A block that sits inside a code fence ends at the closing fence.
            val fenced = lines.subList(0, start).lastOrNull { it.isNotBlank() }?.trim()?.startsWith("```") == true
            var end = limit
            if (fenced) {
                val close = (start + 1 until limit).firstOrNull { lines[it].trim().startsWith("```") }
                if (close != null) end = close
            }
            val doc = Parser(lines, start, end).doc()
            if (doc == null) pastedReport = true else docs += doc
            for (i in start until end) inBlock[i] = true
        }
        val prose = if (pastedReport) "" else lines.indices
            .filter { !inBlock[it] && !lines[it].trim().startsWith("```") }
            .joinToString("\n") { lines[it] }
            .trim()
            .replace(Regex("\n{3,}"), "\n\n")
        return MdText(docs, prose)
    }

    private class Parser(private val lines: List<String>, private val start: Int, private val end: Int) {
        private var i = start
        private val metaLines = HashMap<String, Int>()

        private fun fail(message: String, at: Int = i): Nothing = throw MdParseException(at + 1, message)

        /** Null for an exported report pasted back, which carries nothing to import itself. */
        fun doc(): MdDoc? {
            val meta = frontMatter()
            val format = meta["format"]
            if (format != FormatVersion) fail("unsupported format \"$format\", expected $FormatVersion", start + 1)
            meta["units"]?.let { if (!it.equals("kg", ignoreCase = true)) fail("only kg is supported, got \"$it\"", metaLines.getValue("units")) }
            return when (val type = meta["type"]) {
                "program" -> program(meta["name"] ?: fail("program needs a name", start))
                "week" -> week(meta["week"] ?: fail("week file needs a week", start))
                "focus" -> focus()
                "ai-report" -> null
                else -> fail("unknown type \"$type\"", start)
            }
        }

        private fun frontMatter(): Map<String, String> {
            val meta = LinkedHashMap<String, String>()
            i = start + 1
            while (i < end && lines[i].trim() != "---") {
                val line = lines[i].trim()
                if (line.isNotEmpty()) {
                    val colon = line.indexOf(':')
                    if (colon <= 0) fail("expected \"key: value\" in the front matter")
                    val key = line.substring(0, colon).trim().lowercase()
                    meta[key] = line.substring(colon + 1).trim()
                    metaLines[key] = i
                }
                i++
            }
            if (i >= end) fail("front matter is not closed with ---", start)
            i++
            return meta
        }

        private fun program(name: String): MdDoc.Program {
            val days = ArrayList<MdDay>()
            var notes: String? = null
            while (i < end) {
                val line = lines[i].trim()
                when {
                    line.isEmpty() -> i++
                    isNotesHeading(line) -> notes = notesSection()
                    line.startsWith("## ") -> {
                        val dayName = line.removePrefix("## ").trim()
                        i++
                        days += MdDay(dayName, exercises(stopAtFeel = false).second)
                    }
                    else -> fail("expected a \"## Day\" heading")
                }
            }
            if (days.isEmpty()) fail("program has no \"## Day\" section", start)
            return MdDoc.Program(name, days, notes)
        }

        private fun week(week: String): MdDoc.Week {
            if (!Regex("""\d{4}-W\d{2}""").matches(week)) fail("week must look like 2026-W50", start)
            val workouts = ArrayList<MdWorkout>()
            var notes: String? = null
            while (i < end) {
                val line = lines[i].trim()
                when {
                    line.isEmpty() -> i++
                    isNotesHeading(line) -> notes = notesSection()
                    line.startsWith("## ") -> {
                        val date = Regex("""(\d{4}-\d{2}-\d{2})""").find(line)?.value
                            ?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                            ?: fail("workout heading needs a date like 2026-12-09")
                        i++
                        val (feel, exercises) = exercises(stopAtFeel = true)
                        workouts += MdWorkout(date, feel, exercises)
                    }
                    else -> fail("expected a \"## Day, date\" heading")
                }
            }
            return MdDoc.Week(week, workouts, notes)
        }

        private fun focus(): MdDoc.Focus {
            val items = ArrayList<MdFocusNote>()
            var notes: String? = null
            while (i < end) {
                val line = lines[i].trim()
                when {
                    line.isEmpty() -> i++
                    isNotesHeading(line) -> notes = notesSection()
                    line.startsWith("- ") || line.startsWith("* ") -> {
                        val body = line.substring(2).trim()
                        val sep = body.indexOf('|').takeIf { it > 0 } ?: body.indexOf(':').takeIf { it > 0 }
                            ?: fail("focus line needs \"Exercise | note\"")
                        val exercise = body.substring(0, sep).trim()
                        val text = body.substring(sep + 1).trim()
                        if (exercise.isEmpty() || text.isEmpty()) fail("focus line needs \"Exercise | note\"")
                        items += MdFocusNote(exercise, text, i + 1)
                        i++
                    }
                    else -> fail("expected \"- Exercise | note\"")
                }
            }
            return MdDoc.Focus(items, notes)
        }

        /** Numbered exercises until the next heading. Returns the workout feel line if [stopAtFeel]. */
        private fun exercises(stopAtFeel: Boolean): Pair<Int?, List<MdExercise>> {
            val list = ArrayList<MdExercise>()
            var feel: Int? = null
            while (i < end) {
                val raw = lines[i]
                val line = raw.trim()
                if (line.startsWith("## ")) break
                val numbered = NumberedLine.matchEntire(line)
                when {
                    line.isEmpty() -> i++
                    stopAtFeel && list.isEmpty() && FeelLine.matches(line) -> {
                        feel = FeelLine.matchEntire(line)!!.groupValues[1].toInt()
                        if (feel !in 1..10) fail("feel must be 1-10")
                        i++
                    }
                    numbered != null -> list += exercise(numbered.groupValues[1])
                    (line.startsWith("- ") || line.startsWith("* ")) && list.isNotEmpty() -> {
                        list[list.lastIndex] = detail(list.last(), line.substring(2).trim())
                        i++
                    }
                    else -> fail("expected a numbered exercise line like \"1. Bench Press | Chest | 3 × 8\"")
                }
            }
            return feel to list
        }

        private fun exercise(body: String): MdExercise {
            val fields = body.split('|').map { it.trim() }
            val name = fields[0]
            if (name.isEmpty()) fail("exercise needs a name")
            var scheme: MatchResult? = null
            var increment: Int? = null
            var muscles: List<Muscle>? = null
            for (field in fields.drop(1)) {
                if (field.isEmpty() || field == "-") continue
                val s = Scheme.matchEntire(field)
                val inc = Increment.matchEntire(field)
                when {
                    s != null && scheme == null -> scheme = s
                    inc != null && increment == null -> increment = grams(inc.groupValues[1])
                    muscles == null -> muscles = muscles(field)
                    else -> fail("unexpected field \"$field\"")
                }
            }
            val sm = scheme ?: fail("\"$name\" needs sets × reps, like 3 × 8 or 3 × 6-8")
            val sets = sm.groupValues[1].toInt()
            val repMin = sm.groupValues[2].toInt()
            val repMax = sm.groupValues[3].ifEmpty { sm.groupValues[2] }.toInt()
            if (sets !in 1..20) fail("sets must be 1-20")
            if (repMin < 1 || repMax < repMin || repMax > 100) fail("reps must be a range like 6-8")
            val e = MdExercise(name, muscles.orEmpty(), sets, repMin, repMax, increment, line = i + 1)
            i++
            return e
        }

        private fun detail(e: MdExercise, body: String): MdExercise {
            SetLine.matchEntire(body)?.let { m ->
                val weight = if (m.groupValues[1].equals("bw", ignoreCase = true)) 0 else grams(m.groupValues[1])
                val type = m.groupValues[3].takeIf { it.isNotEmpty() }?.let { setType(it) } ?: SetType.Working
                return e.copy(logged = e.logged + MdSet(weight, m.groupValues[2].toInt(), type))
            }
            val colon = body.indexOf(':')
            val key = if (colon > 0) body.substring(0, colon).trim().lowercase() else ""
            val value = if (colon > 0) body.substring(colon + 1).trim() else body
            return when (key) {
                "how-to", "howto", "how to" -> e.copy(howTo = value)
                "tags" -> e.copy(tags = value.split(',').map { it.trim() }.filter { it.isNotEmpty() })
                "sets" -> {
                    val types = value.split(',').map { setType(it.trim()) }
                    if (types.size != e.sets) fail("\"sets\" lists ${types.size} types for ${e.sets} sets")
                    e.copy(setTypes = types.takeUnless { t -> t.all { it == SetType.Working } })
                }
                "note" -> e.copy(note = listOfNotNull(e.note, value).joinToString(" "))
                // Notes survive: anything unrecognized under an exercise becomes its note.
                else -> e.copy(note = listOfNotNull(e.note, body).joinToString(" "))
            }
        }

        private fun notesSection(): String {
            i++
            val from = i
            while (i < end && !lines[i].trim().startsWith("## ")) i++
            return lines.subList(from, i).joinToString("\n").trim()
        }

        private fun isNotesHeading(line: String) = line.equals("## Notes", ignoreCase = true)

        private fun muscles(field: String): List<Muscle> = field.split(',', '/', '+').flatMap { part ->
            val key = part.trim().lowercase().replace(Regex("[\\s_-]"), "")
            if (key.isEmpty()) emptyList() else MuscleWords[key] ?: fail("unknown muscle \"${part.trim()}\"")
        }.distinct()

        private fun setType(word: String): SetType =
            SetTypeWords[word.trim().lowercase().replace(Regex("[\\s_-]"), "")] ?: fail("unknown set type \"$word\"")

        private fun grams(text: String): Int {
            val kg = text.replace(',', '.').toBigDecimalOrNull() ?: fail("bad weight \"$text\"")
            if (kg.signum() < 0 || kg > BigDecimal(1000)) fail("weight out of range: $text")
            return kg.movePointRight(3).toInt()
        }
    }

    private val NumberedLine = Regex("""^\d+[.)]\s+(.+)$""")
    private val Scheme = Regex("""^(\d+)\s*[x×X*]\s*(\d+)(?:\s*[-–—]\s*(\d+))?$""")
    private val Increment = Regex("""^\+\s*(\d+(?:[.,]\d+)?)\s*kg$""", RegexOption.IGNORE_CASE)
    private val SetLine = Regex("""^(\d+(?:[.,]\d+)?|BW)\s*(?:kg)?\s*[x×X*]\s*(\d+)(?:\s*\|\s*([\w -]+))?$""", RegexOption.IGNORE_CASE)
    private val FeelLine = Regex("""^feel:\s*(\d+)$""", RegexOption.IGNORE_CASE)

    private val SetTypeWords: Map<String, SetType> = mapOf(
        "warmup" to SetType.WarmUp,
        "warm" to SetType.WarmUp,
        "working" to SetType.Working,
        "work" to SetType.Working,
        "drop" to SetType.Drop,
        "dropset" to SetType.Drop,
        "failure" to SetType.Failure,
        "fail" to SetType.Failure,
    )

    private val MuscleWords: Map<String, List<Muscle>> = buildMap {
        for (m in Muscle.entries) put(m.name.lowercase(), listOf(m))
        put("quadriceps", listOf(Muscle.Quads))
        put("quad", listOf(Muscle.Quads))
        put("glute", listOf(Muscle.Glutes))
        put("hamstring", listOf(Muscle.Hamstrings))
        put("calf", listOf(Muscle.Calves))
        put("lat", listOf(Muscle.Lats))
        put("back", listOf(Muscle.UpperBack, Muscle.Lats))
        put("delts", listOf(Muscle.SideDelts))
        put("shoulders", listOf(Muscle.SideDelts))
        put("sidedelt", listOf(Muscle.SideDelts))
        put("reardelt", listOf(Muscle.RearDelts))
        put("frontdelt", listOf(Muscle.FrontDelts))
        put("bicep", listOf(Muscle.Biceps))
        put("tricep", listOf(Muscle.Triceps))
        put("pecs", listOf(Muscle.Chest))
        put("core", listOf(Muscle.Abs))
        put("legs", listOf(Muscle.Quads))
        put("arms", listOf(Muscle.Biceps, Muscle.Triceps))
    }
}

fun Muscle.markdownName(): String = when (this) {
    Muscle.UpperBack -> "Upper back"
    Muscle.LowerBack -> "Lower back"
    Muscle.FrontDelts -> "Front delts"
    Muscle.SideDelts -> "Side delts"
    Muscle.RearDelts -> "Rear delts"
    Muscle.UpperChest -> "Upper chest"
    else -> name
}

fun SetType.markdownName(): String = when (this) {
    SetType.WarmUp -> "warm-up"
    SetType.Working -> "working"
    SetType.Drop -> "drop"
    SetType.Failure -> "failure"
}

private fun String.oneLine() = replace(Regex("\\s*\\n\\s*"), " ").trim()
