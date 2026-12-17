package app.liftbook.data

import app.liftbook.data.db.LiftbookDatabase
import app.liftbook.data.db.SessionEntity
import app.liftbook.data.model.SessionSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId

/** Gym time, inferred from logged sets; the session button only corrects it. */
class SessionRepository(
    private val db: LiftbookDatabase,
    private val zone: () -> ZoneId = ZoneId::systemDefault,
) {
    private val dao get() = db.sessionDao()
    private val lock = Mutex()

    val running: Flow<Boolean> = dao.running().map { it != null }.distinctUntilChanged()

    /** Start of the running session, or null when none runs. */
    val startedAt: Flow<Instant?> = dao.running().map { it?.startedAt }.distinctUntilChanged()

    /** A set was logged on [workoutExerciseId]: starts a session if this is today's workout and none runs. */
    suspend fun onLogged(workoutExerciseId: Long, at: Instant) = lock.withLock {
        val workout = dao.workoutOf(workoutExerciseId) ?: return@withLock
        if (workout.date != at.atZone(zone()).toLocalDate()) return@withLock
        closeStaleLocked(at)
        if (dao.runningNow() == null) {
            dao.insert(SessionEntity(workoutId = workout.id, startedAt = at, startSource = SessionSource.Auto))
        }
    }

    /** Ends a session that went quiet, or drops one that never got a set. */
    suspend fun closeStale(now: Instant) = lock.withLock { closeStaleLocked(now) }

    /** The session button: stops a running session, or starts one on [workoutId]. */
    suspend fun toggle(now: Instant, workoutId: suspend () -> Long) = lock.withLock {
        val shown = dao.runningNow()
        closeStaleLocked(now)
        val running = dao.runningNow()
        if (shown != null) {
            // The button showed Stop: never start a new session, even if this one just auto-ended.
            if (running != null) dao.end(running.id, now, SessionSource.Button)
        } else {
            dao.insert(SessionEntity(workoutId = workoutId(), startedAt = now, startSource = SessionSource.Button))
        }
    }

    private suspend fun closeStaleLocked(now: Instant) {
        val running = dao.runningNow() ?: return
        val span = dao.setSpan(running.workoutId)
        when (val action = staleAction(running, span.lastAt, now, zone())) {
            StaleAction.Keep -> Unit
            StaleAction.Drop -> dao.delete(running.id)
            is StaleAction.End -> dao.end(running.id, action.at, SessionSource.Auto)
        }
    }
}

internal sealed interface StaleAction {
    data object Keep : StaleAction
    data object Drop : StaleAction
    data class End(val at: Instant) : StaleAction
}

internal val AutoStopAfter: Duration = Duration.ofMinutes(45)

/** Added after the last set, since the session doesn't end the moment it is logged. */
internal val TypicalRest: Duration = Duration.ofMinutes(2)

/** A button-started session with no sets is dropped after this long. */
internal val EmptySessionLimit: Duration = Duration.ofHours(3)

internal fun staleAction(session: SessionEntity, lastLogged: Instant?, now: Instant, zone: ZoneId): StaleAction {
    val today = now.atZone(zone).toLocalDate()
    // Sets logged before a button start belong to an earlier visit.
    val lastSet = lastLogged?.takeIf { it >= session.startedAt }
    if (lastSet == null) {
        val expired = session.startSource == SessionSource.Auto ||
            Duration.between(session.startedAt, now) > EmptySessionLimit ||
            session.startedAt.atZone(zone).toLocalDate() != today
        return if (expired) StaleAction.Drop else StaleAction.Keep
    }
    val quiet = Duration.between(lastSet, now) > AutoStopAfter || lastSet.atZone(zone).toLocalDate() != today
    return if (quiet) StaleAction.End(maxOf(lastSet + TypicalRest, session.startedAt)) else StaleAction.Keep
}

/** Sets logged closer together than this, with no button use, were logged after the fact. */
internal val BulkLogWindow: Duration = Duration.ofMinutes(5)

/** Gym time of a finished session, or null when it can't be known (bulk logging without the button). */
fun sessionDuration(session: SessionEntity, firstSet: Instant?, lastSet: Instant?): Duration? {
    val end = session.endedAt ?: return null
    val bothAuto = session.startSource == SessionSource.Auto && session.endSource == SessionSource.Auto
    if (bothAuto && (firstSet == null || lastSet == null || Duration.between(firstSet, lastSet) < BulkLogWindow)) return null
    return Duration.between(session.startedAt, end)
}
