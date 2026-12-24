package app.liftbook.ui.workout

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FormatTest {
    @Test
    fun formatsKilograms() {
        assertEquals("100", formatKg(100_000, Locale.US))
        assertEquals("62.5", formatKg(62_500, Locale.US))
        assertEquals("1.25", formatKg(1_250, Locale.US))
        assertEquals("0", formatKg(0, Locale.US))
        assertEquals("62,5", formatKg(62_500, Locale.forLanguageTag("ru")))
    }

    @Test
    fun parsesKilograms() {
        assertEquals(62_500, parseKg("62.5"))
        assertEquals(62_500, parseKg("62,5"))
        assertEquals(100_000, parseKg(" 100 "))
        assertNull(parseKg(""))
        assertNull(parseKg("-5"))
        assertNull(parseKg("abc"))
    }

    @Test
    fun summarizesSetsRepeatingWeightOnlyOnChange() {
        val sets = listOf(SetValues(60_000, 8), SetValues(62_500, 7), SetValues(62_500, 6))
        assertEquals("60 × 8, 62.5 × 7, 6", setsSummary(sets))
        assertEquals("100 × 8, 8, 8", setsSummary(List(3) { SetValues(100_000, 8) }))
    }

    @Test
    fun loadsPlatesPerSide() {
        assertEquals("20 + 20", platesPerSide(100_000, 20_000))
        assertEquals("20 + 10", platesPerSide(80_000, 20_000))
        assertEquals("1.25", platesPerSide(22_500, 20_000))
        assertNull(platesPerSide(20_000, 20_000))
        assertEquals("≈ 1.25", platesPerSide(23_000, 20_000))
    }
}
