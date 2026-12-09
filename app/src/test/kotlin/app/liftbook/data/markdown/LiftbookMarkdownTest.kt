package app.liftbook.data.markdown

import app.liftbook.data.model.Muscle
import app.liftbook.data.model.SetType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.time.LocalDate

class LiftbookMarkdownTest {
    private val program = """
        ---
        format: liftbook/1
        type: program
        name: Full Body
        units: kg
        ---

        ## Workout A

        1. Barbell Squat | Quads, Glutes | 3 × 8 | +2.5 kg
           - how-to: https://musclewiki.com/barbell/male/quads/barbell-squat
           - tags: Belt on top set
        2. Bench Press | Chest | 3 × 6-8 | +2.5 kg
           - sets: warm-up, working, working
           - note: Pause the first rep
        3. Chest-Supported Row | Upper back, Lats | 3 × 8-12 | +5 kg

        ## Notes

        Deload every 8 weeks.
        Keep it simple.
    """.trimIndent() + "\n"

    private val week = """
        ---
        format: liftbook/1
        type: week
        week: 2026-W50
        units: kg
        ---

        ## Wednesday, 2026-12-09

        Feel: 7

        1. Barbell Squat | Quads, Glutes | 3 × 8
           - 100 × 8
           - 100 × 8
           - 100 × 7 | failure
        2. Dumbbell Lateral Raise | Side delts | 3 × 12
           - 5 × 12
           - 0 × 20 | drop
    """.trimIndent() + "\n"

    private val focus = """
        ---
        format: liftbook/1
        type: focus
        ---

        - Bench Press | stalled for 4 weeks, try 3 × 5
    """.trimIndent() + "\n"

    private fun roundTrip(md: String) = assertEquals(md, LiftbookMarkdown.write(LiftbookMarkdown.parse(md).docs.single()))

    @Test
    fun programRoundTrips() = roundTrip(program)

    @Test
    fun weekRoundTrips() = roundTrip(week)

    @Test
    fun focusRoundTrips() = roundTrip(focus)

    @Test
    fun parsesProgramFields() {
        val doc = LiftbookMarkdown.parse(program).docs.single() as MdDoc.Program
        val bench = doc.days.single().exercises[1]
        assertEquals("Bench Press", bench.name)
        assertEquals(listOf(Muscle.Chest), bench.muscles)
        assertEquals(3, bench.sets)
        assertEquals(6, bench.repMin)
        assertEquals(8, bench.repMax)
        assertEquals(2500, bench.incrementGrams)
        assertEquals(listOf(SetType.WarmUp, SetType.Working, SetType.Working), bench.setTypes)
        assertEquals("Pause the first rep", bench.note)
        assertEquals(13, bench.line)
        assertEquals("Deload every 8 weeks.\nKeep it simple.", doc.notes)
    }

    @Test
    fun parsesWeekSets() {
        val doc = LiftbookMarkdown.parse(week).docs.single() as MdDoc.Week
        val w = doc.workouts.single()
        assertEquals(LocalDate.of(2026, 12, 9), w.date)
        assertEquals(7, w.feel)
        assertEquals(MdSet(100_000, 7, SetType.Failure), w.exercises[0].logged[2])
        assertEquals(MdSet(0, 20, SetType.Drop), w.exercises[1].logged[1])
    }

    @Test
    fun acceptsLenientInputAndWritesCanonical() {
        val sloppy = """
            ---
            format: liftbook/1
            type: program
            name: Full Body
            ---
            ## Workout A
            1) Barbell Squat | 3 x 6–8 | quadriceps, glutes
               - 3 sets, last one to failure
            2. Leg Curl|hamstring|3*12|+5kg
        """.trimIndent()
        val doc = LiftbookMarkdown.parse(sloppy).docs.single() as MdDoc.Program
        val expected = """
            ---
            format: liftbook/1
            type: program
            name: Full Body
            units: kg
            ---

            ## Workout A

            1. Barbell Squat | Quads, Glutes | 3 × 6-8
               - note: 3 sets, last one to failure
            2. Leg Curl | Hamstrings | 3 × 12 | +5 kg
        """.trimIndent() + "\n"
        assertEquals(expected, LiftbookMarkdown.write(doc))
    }

    @Test
    fun findsBlocksInsideAnAiReply() {
        val reply = "Good work. A few ideas:\n\n- Sleep more.\n\n```markdown\n${focus}```\n\nThat's it.\n"
        val text = LiftbookMarkdown.parse(reply)
        assertTrue(text.docs.single() is MdDoc.Focus)
        assertEquals("Good work. A few ideas:\n\n- Sleep more.\n\nThat's it.", text.prose)
    }

    @Test
    fun skipsAPastedReportButReadsItsProgram() {
        val report = aiReport(
            ReportInput(
                today = LocalDate.of(2026, 12, 9),
                program = LiftbookMarkdown.parse(program).docs.single() as MdDoc.Program,
                workouts = emptyList(),
                liked = emptyList(),
                avoid = emptyList(),
                customTags = emptyMap(),
            )
        )
        assertTrue(LiftbookMarkdown.parse(report).docs.single() is MdDoc.Program)
    }

    private fun assertError(md: String, line: Int, contains: String) {
        try {
            LiftbookMarkdown.parse(md)
            fail("expected a parse error")
        } catch (e: MdParseException) {
            assertEquals(e.message, line, e.line)
            assertTrue(e.message, e.message!!.contains(contains))
        }
    }

    @Test
    fun reportsMissingBlock() = assertError("just some text", 1, "no liftbook/1 block")

    @Test
    fun reportsUnknownFormat() = assertError("---\nformat: liftbook/9\ntype: program\n---\n", 2, "unsupported format")

    @Test
    fun reportsUnclosedFrontMatter() = assertError("---\nformat: liftbook/1\ntype: program\nname: X\n", 1, "not closed")

    @Test
    fun reportsMissingScheme() =
        assertError("---\nformat: liftbook/1\ntype: program\nname: X\n---\n## A\n1. Squat | Quads\n", 7, "sets × reps")

    @Test
    fun reportsUnknownMuscle() =
        assertError("---\nformat: liftbook/1\ntype: program\nname: X\n---\n## A\n1. Squat | Wings | 3 × 8\n", 7, "unknown muscle")

    @Test
    fun reportsStrayLine() =
        assertError("---\nformat: liftbook/1\ntype: program\nname: X\n---\n## A\n1. Squat | 3 × 8\nhello\n", 8, "numbered exercise")

    @Test
    fun reportsBadWeekDate() =
        assertError("---\nformat: liftbook/1\ntype: week\nweek: 2026-W50\n---\n## Monday\n", 6, "date")

    @Test
    fun reportsWrongSetTypeCount() =
        assertError("---\nformat: liftbook/1\ntype: program\nname: X\n---\n## A\n1. Squat | 3 × 8\n   - sets: working\n", 8, "1 types for 3 sets")

    @Test
    fun reportsUnsupportedUnits() =
        assertError("---\nformat: liftbook/1\ntype: program\nname: X\nunits: lb\n---\n", 5, "only kg")

    @Test
    fun diffFindsAddedRemovedChangedAndOrder() {
        val current = listOf(DiffRow("1", "Squat", "3 × 8"), DiffRow("2", "Bench", "3 × 10"), DiffRow("3", "Row", "3 × 8"))
        val proposed = listOf(DiffRow("2", "Bench", "3 × 5"), DiffRow("1", "Squat", "3 × 8"), DiffRow("new:dips", "Dips", "3 × 10"))
        val changes = programDiff(current, proposed)
        assertEquals(
            listOf(
                ProgramChange.Changed("Bench", "3 × 10", "3 × 5"),
                ProgramChange.Added("Dips", "3 × 10"),
                ProgramChange.Removed("Row", "3 × 8"),
                ProgramChange.Reordered,
            ),
            changes,
        )
    }

    @Test
    fun suggestsCloseNames() {
        val library = listOf("Bench Press", "Barbell Squat", "Romanian Deadlift")
        assertEquals("Bench Press", suggestName("Bench Pres", library))
        assertEquals("Barbell Squat", suggestName("Squat", library))
        assertNull(suggestName("Hip Thrust", library))
    }

    @Test
    fun epleyIgnoresHighReps() {
        assertEquals(126_667, e1rmGrams(100_000, 8))
        assertNull(e1rmGrams(20_000, 15))
    }
}
