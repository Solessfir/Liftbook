package app.liftbook.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RoundsTest {
    private val a = 10L
    private val b = 11L
    private val c = 12L
    private val days = listOf(a, b, c)

    @Test fun startsAtTheFirstDay() = assertEquals(a, nextDay(days, emptyList()))

    @Test fun followsProgramOrder() = assertEquals(b, nextDay(days, listOf(a)))

    @Test fun outOfOrderFillsTheGap() = assertEquals(b, nextDay(days, listOf(a, c)))

    @Test fun aFullRoundStartsOver() = assertEquals(a, nextDay(days, listOf(c, a, b)))

    @Test fun dayDoneTwiceCountsOnce() = assertEquals(b, nextDay(days, listOf(a, a)))

    @Test fun unknownDaysDontCount() = assertEquals(b, nextDay(days, listOf(null, a, 99L)))

    @Test fun noDaysMeansNoPlan() = assertNull(nextDay(emptyList(), listOf(a)))

    @Test fun dotsFillPerDayAndResetAfterAFullRound() {
        val dots = roundDots(days, listOf(a to true, c to true, b to true, a to false))
        assertEquals(listOf(true, false, false), dots[0].done)
        assertEquals(listOf(true, false, true), dots[1].done)
        assertEquals(listOf(true, true, true), dots[2].done)
        assertEquals(listOf(false, false, false), dots[3].done)
        assertEquals(listOf(0, 2, 1, 0), dots.map { it.current })
    }

    @Test fun planShowsTheRoundSoFar() {
        val dots = roundDots(days, listOf(a to true, c to false))
        assertEquals(listOf(true, false, false), dots[1].done)
        assertEquals(2, dots[1].current)
    }
}
