package app.liftbook.data.db

import app.liftbook.data.model.Muscle
import app.liftbook.data.model.SetType
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class ConvertersTest {
    private val c = Converters()

    @Test
    fun stringsRoundTrip() {
        val value = listOf("Back Squat", "Приседания, со штангой", "")
        assertEquals(value, c.textToStrings(c.stringsToText(value)))
        assertEquals(emptyList<String>(), c.textToStrings(c.stringsToText(emptyList())))
    }

    @Test
    fun musclesRoundTrip() {
        val value = listOf(Muscle.Quads, Muscle.Glutes)
        assertEquals("Quads,Glutes", c.musclesToText(value))
        assertEquals(value, c.textToMuscles(c.musclesToText(value)))
    }

    @Test
    fun setTypesRoundTrip() {
        val value = listOf(SetType.WarmUp, SetType.Working, SetType.Working, SetType.Failure)
        assertEquals("UWWF", c.setTypesToText(value))
        assertEquals(value, c.textToSetTypes("UWWF"))
    }

    @Test
    fun timeRoundTrip() {
        val date = LocalDate.of(2026, 12, 9)
        assertEquals(date, c.epochDayToDate(c.dateToEpochDay(date)))
        val instant = Instant.ofEpochMilli(1_796_826_000_123)
        assertEquals(instant, c.millisToInstant(c.instantToMillis(instant)))
    }
}
