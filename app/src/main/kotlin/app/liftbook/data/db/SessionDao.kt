package app.liftbook.data.db

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import app.liftbook.data.model.SessionSource
import kotlinx.coroutines.flow.Flow
import java.time.Instant

@Dao
interface SessionDao {
    @Query("SELECT * FROM session WHERE endedAt IS NULL ORDER BY startedAt DESC LIMIT 1")
    fun running(): Flow<SessionEntity?>

    @Query("SELECT * FROM session WHERE endedAt IS NULL ORDER BY startedAt DESC LIMIT 1")
    suspend fun runningNow(): SessionEntity?

    @Insert
    suspend fun insert(session: SessionEntity): Long

    @Query("UPDATE session SET endedAt = :end, endSource = :source WHERE id = :id")
    suspend fun end(id: Long, end: Instant, source: SessionSource)

    @Query("DELETE FROM session WHERE id = :id")
    suspend fun delete(id: Long)

    @Query(
        """
        SELECT MIN(l.completedAt) AS firstAt, MAX(l.completedAt) AS lastAt FROM set_log l
        JOIN workout_exercise we ON we.id = l.workoutExerciseId
        WHERE we.workoutId = :workoutId
        """
    )
    suspend fun setSpan(workoutId: Long): SetSpan

    @Query("SELECT * FROM session WHERE endedAt IS NOT NULL AND healthConnectId IS NULL")
    suspend fun unsynced(): List<SessionEntity>

    /** [healthConnectId] is empty for a session that was looked at but had no real time to write. */
    @Query("UPDATE session SET healthConnectId = :healthConnectId WHERE id = :id")
    suspend fun markSynced(id: Long, healthConnectId: String)

    @Query("SELECT w.id, w.date FROM workout_exercise we JOIN workout w ON w.id = we.workoutId WHERE we.id = :workoutExerciseId")
    suspend fun workoutOf(workoutExerciseId: Long): WorkoutRef?
}

data class SetSpan(val firstAt: Instant?, val lastAt: Instant?)

data class WorkoutRef(val id: Long, val date: java.time.LocalDate)
