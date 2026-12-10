package app.liftbook.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NextDayTest {
    private val days = listOf(10L, 11L, 12L)

    @Test fun rotatesAfterTheLastWorkoutsDay() = assertEquals(11L, nextDay(days, 10L))

    @Test fun wrapsAroundAfterTheLastDay() = assertEquals(10L, nextDay(days, 12L))

    @Test fun startsAtTheFirstDayWithoutHistory() = assertEquals(10L, nextDay(days, null))

    @Test fun startsAtTheFirstDayWhenTheLastDayWasDeleted() = assertEquals(10L, nextDay(days, 99L))

    @Test fun noDaysMeansNoPlan() = assertNull(nextDay(emptyList(), 10L))
}
