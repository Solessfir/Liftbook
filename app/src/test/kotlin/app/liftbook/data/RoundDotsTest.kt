package app.liftbook.data

import app.liftbook.ui.workout.roundFilled
import org.junit.Assert.assertEquals
import org.junit.Test

class RoundDotsTest {
    @Test fun plannedAfterOneDoneShowsOne() = assertEquals(1, roundFilled(doneBefore = 1, currentDone = false, days = 3))

    @Test fun lastWorkoutOfARoundShowsFull() = assertEquals(3, roundFilled(doneBefore = 2, currentDone = true, days = 3))

    @Test fun nextWorkoutAfterAFullRoundStartsEmpty() = assertEquals(0, roundFilled(doneBefore = 3, currentDone = false, days = 3))

    @Test fun firstWorkoutOfTheNextRoundShowsOne() = assertEquals(1, roundFilled(doneBefore = 3, currentDone = true, days = 3))
}
