package app.liftbook.data

import app.liftbook.data.db.SessionEntity
import app.liftbook.data.model.SessionSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset

class SessionRulesTest {
    private val zone = ZoneOffset.UTC
    private val start = Instant.parse("2026-12-09T18:00:00Z")

    private fun session(start: SessionSource = SessionSource.Auto, end: SessionSource? = null, endedAt: Instant? = null) =
        SessionEntity(workoutId = 1, startedAt = this.start, endedAt = endedAt, startSource = start, endSource = end)

    @Test
    fun keepsWhileSetsAreRecent() {
        val last = start + Duration.ofMinutes(30)
        assertEquals(StaleAction.Keep, staleAction(session(), last, last + Duration.ofMinutes(44), zone))
    }

    @Test
    fun endsAfterQuietPeriodAtLastSetPlusRest() {
        val last = start + Duration.ofMinutes(50)
        assertEquals(
            StaleAction.End(last + TypicalRest),
            staleAction(session(), last, last + Duration.ofMinutes(46), zone),
        )
    }

    @Test
    fun endsOnDateChange() {
        val last = Instant.parse("2026-12-09T23:40:00Z")
        assertEquals(StaleAction.End(last + TypicalRest), staleAction(session(), last, Instant.parse("2026-12-10T00:05:00Z"), zone))
    }

    @Test
    fun dropsAutoSessionWithoutSets() {
        assertEquals(StaleAction.Drop, staleAction(session(), null, start + Duration.ofMinutes(1), zone))
    }

    @Test
    fun buttonSessionWaitsForFirstSet() {
        val s = session(start = SessionSource.Button)
        assertEquals(StaleAction.Keep, staleAction(s, null, start + Duration.ofMinutes(20), zone))
        assertEquals(StaleAction.Drop, staleAction(s, null, start + Duration.ofHours(4), zone))
    }

    @Test
    fun ignoresSetsFromBeforeButtonStart() {
        val s = session(start = SessionSource.Button)
        assertEquals(StaleAction.Keep, staleAction(s, start - Duration.ofHours(2), start + Duration.ofMinutes(1), zone))
    }

    @Test
    fun bulkLoggedDurationIsUnknown() {
        val s = session(end = SessionSource.Auto, endedAt = start + Duration.ofMinutes(4))
        assertNull(sessionDuration(s, start, start + Duration.ofMinutes(2)))
    }

    @Test
    fun buttonGivesExactDuration() {
        val s = session(start = SessionSource.Button, end = SessionSource.Auto, endedAt = start + Duration.ofMinutes(70))
        assertEquals(Duration.ofMinutes(70), sessionDuration(s, start + Duration.ofMinutes(1), start + Duration.ofMinutes(2)))
    }

    @Test
    fun loggedLiveDurationSpansSets() {
        val s = session(end = SessionSource.Auto, endedAt = start + Duration.ofMinutes(62))
        assertEquals(Duration.ofMinutes(62), sessionDuration(s, start, start + Duration.ofMinutes(60)))
    }
}
