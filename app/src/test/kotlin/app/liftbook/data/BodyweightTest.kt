package app.liftbook.data

import app.liftbook.data.db.BodyWeightEntity
import app.liftbook.data.db.StatExercise
import app.liftbook.data.db.StatSet
import app.liftbook.data.model.BodyWeightSource
import app.liftbook.data.model.Equipment
import app.liftbook.data.model.Muscle
import app.liftbook.data.model.SetType
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class BodyweightTest {
    private val pullUp = StatExercise(1, "Pull-up", listOf(Muscle.Lats), Equipment.Bodyweight)
    private val pushUp = StatExercise(2, "Push-up", listOf(Muscle.Chest), Equipment.Bodyweight)
    private val legRaise = StatExercise(3, "Hanging Leg Raise", listOf(Muscle.Abs), Equipment.Bodyweight)
    private val row = StatExercise(4, "Row", listOf(Muscle.UpperBack), Equipment.Machine)
    private val exercises = listOf(pullUp, pushUp, legRaise, row).associateBy { it.id }
    private val d1 = LocalDate.of(2026, 12, 1)
    private val d2 = LocalDate.of(2026, 12, 10)

    private fun set(exercise: Long, date: LocalDate, kg: Int) =
        StatSet(1, date, null, exercise, kg * 1000, 8, SetType.Working, date.atStartOfDay().toInstant(ZoneOffset.UTC))

    private fun weigh(date: LocalDate, kg: Int) = BodyWeightEntity(date = date, grams = kg * 1000, source = BodyWeightSource.Manual)

    @Test
    fun addsLatestWeighInByShare() {
        val weights = listOf(weigh(d1, 88), weigh(d2, 86))
        val out = withBodyweight(
            listOf(set(1, d1, 0), set(1, d2, 10), set(2, d2, 0), set(3, d2, 0), set(4, d2, 50), set(1, d1.minusDays(5), 0)),
            exercises,
            weights,
        ).map { it.weightGrams }
        assertEquals(listOf(88_000, 96_000, 55_900, 0, 50_000, 88_000), out)
    }

    @Test
    fun noWeighInKeepsLoggedWeight() {
        assertEquals(10_000, withBodyweight(listOf(set(1, d2, 10)), exercises, emptyList()).single().weightGrams)
    }
}
