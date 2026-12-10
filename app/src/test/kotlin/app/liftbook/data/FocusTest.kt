package app.liftbook.data

import app.liftbook.data.db.StatExercise
import app.liftbook.data.db.StatSet
import app.liftbook.data.model.Equipment
import app.liftbook.data.model.Muscle
import app.liftbook.data.model.SetType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class FocusTest {
    private val today = LocalDate.of(2026, 12, 10)
    private val bench = StatExercise(1, "Bench Press", listOf(Muscle.Chest), Equipment.Barbell, listOf(Muscle.FrontDelts, Muscle.Triceps))
    private val row = StatExercise(2, "Row", listOf(Muscle.UpperBack, Muscle.Lats), Equipment.Machine, listOf(Muscle.Biceps))
    private val raise = StatExercise(3, "Lateral Raise", listOf(Muscle.SideDelts), Equipment.Dumbbell)
    private val exercises = listOf(bench, row, raise).associateBy { it.id }

    private fun set(workout: Long, date: LocalDate, exercise: Long, kg: Int, reps: Int) =
        StatSet(workout, date, null, exercise, kg * 1000, reps, SetType.Working, date.atStartOfDay().toInstant(ZoneOffset.UTC))

    @Test fun withoutTwoWeeksOfHistoryTheProgramCountsOneRoundAWeek() {
        val f = focus(today, emptyList(), exercises, listOf(PlanSets(1, 12), PlanSets(2, 3), PlanSets(3, 3)))
        assertTrue(f.fromProgram)
        assertEquals(12f, f.setsPerWeek.getValue(FocusArea.Chest))
        assertEquals(6f, f.setsPerWeek.getValue(FocusArea.Triceps)) // secondary counts half
        assertEquals(3f, f.setsPerWeek.getValue(FocusArea.Back)) // lats and upper back count once
        val low = f.items.filterIsInstance<FocusItem.LowVolume>()
        assertEquals(2, low.size)
        assertTrue(f.items.any { it is FocusItem.Balance && it.morePull })
    }

    @Test fun loggedSetsAverageOverTheLastFourWeeks() {
        val sets = (0 until 4).flatMap { w ->
            val d = today.minusWeeks(w.toLong())
            List(10) { set(w + 1L, d, 1, 100, 5) } + List(10) { set(w + 1L, d, 2, 80, 8) }
        }
        val f = focus(today, sets, exercises, emptyList())
        assertFalse(f.fromProgram)
        assertEquals(10f, f.setsPerWeek.getValue(FocusArea.Chest), 0.01f)
        assertTrue(f.items.none { it is FocusItem.Balance })
    }

    @Test fun aLiftWithAnOldBestAndTwoSessionsSinceIsStalled() {
        val sets = listOf(
            set(1, today.minusWeeks(6), 1, 100, 5),
            set(2, today.minusWeeks(3), 1, 95, 5),
            set(3, today.minusWeeks(1), 1, 100, 5),
        )
        val f = focus(today, sets, exercises, listOf(PlanSets(1, 3)))
        assertEquals(FocusItem.Stalled(1, "Bench Press", 6), f.items.filterIsInstance<FocusItem.Stalled>().single())
    }
}
