package app.liftbook.data.db

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import app.liftbook.data.PlanSets
import app.liftbook.data.model.Equipment
import app.liftbook.data.model.Muscle
import app.liftbook.data.model.SetType
import app.liftbook.data.model.TagKind
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

/** One logged set with its workout, the unit every metric is computed from. */
data class StatSet(
    val workoutId: Long,
    val date: LocalDate,
    val feel: Int?,
    val exerciseId: Long,
    val weightGrams: Int,
    val reps: Int,
    val type: SetType,
    val completedAt: Instant,
)

data class StatExercise(
    val id: Long,
    val name: String,
    val primaryMuscles: List<Muscle>,
    val equipment: Equipment,
    val secondaryMuscles: List<Muscle> = emptyList(),
)

data class ProgramSetsRow(val exerciseId: Long, val setTypes: List<SetType>) {
    fun working() = PlanSets(exerciseId, setTypes.count { it != SetType.WarmUp })
}

data class TagState(val id: Long, val name: String, val kind: TagKind, val active: Boolean)

@Dao
interface StatsDao {
    @Query(
        """
        SELECT w.id AS workoutId, w.date, w.feel, l.exerciseId, l.weightGrams, l.reps, l.type, l.completedAt
        FROM set_log l
        JOIN workout_exercise we ON we.id = l.workoutExerciseId
        JOIN workout w ON w.id = we.workoutId
        ORDER BY w.date, l.completedAt
        """
    )
    fun sets(): Flow<List<StatSet>>

    @Query(
        """
        SELECT w.id AS workoutId, w.date, w.feel, l.exerciseId, l.weightGrams, l.reps, l.type, l.completedAt
        FROM set_log l
        JOIN workout_exercise we ON we.id = l.workoutExerciseId
        JOIN workout w ON w.id = we.workoutId
        WHERE l.exerciseId = :exerciseId
        ORDER BY w.date, l.completedAt
        """
    )
    fun setsOf(exerciseId: Long): Flow<List<StatSet>>

    @Query("SELECT * FROM session WHERE endedAt IS NOT NULL")
    fun endedSessions(): Flow<List<SessionEntity>>

    @Query("SELECT id, name, primaryMuscles, equipment, secondaryMuscles FROM exercise")
    fun exercises(): Flow<List<StatExercise>>

    @Query(
        """
        SELECT pe.exerciseId FROM program_exercise pe
        JOIN program_day d ON d.id = pe.dayId
        JOIN program p ON p.id = d.programId
        WHERE p.isActive
        ORDER BY d.position, pe.position
        """
    )
    fun programExerciseIds(): Flow<List<Long>>

    @Query(
        """
        SELECT pe.exerciseId, pe.setTypes FROM program_exercise pe
        JOIN program_day d ON d.id = pe.dayId
        JOIN program p ON p.id = d.programId
        WHERE p.isActive
        """
    )
    fun programSets(): Flow<List<ProgramSetsRow>>

    @Query("SELECT * FROM body_weight ORDER BY date")
    fun bodyWeights(): Flow<List<BodyWeightEntity>>

    @Insert
    suspend fun insertBodyWeight(entry: BodyWeightEntity): Long

    @Query("DELETE FROM body_weight WHERE id = :id")
    suspend fun deleteBodyWeight(id: Long)

    @Query("SELECT * FROM body_weight WHERE date = :date AND source = 'Manual'")
    suspend fun manualWeightOn(date: LocalDate): BodyWeightEntity?

    @Query("DELETE FROM body_weight WHERE source = 'HealthConnect' AND date >= :from")
    suspend fun deleteHealthWeights(from: LocalDate)

    @Query("SELECT date FROM body_weight WHERE source = 'Manual' AND date >= :from")
    suspend fun manualWeightDates(from: LocalDate): List<LocalDate>

    @Query("SELECT * FROM exercise WHERE id = :id")
    fun exercise(id: Long): Flow<ExerciseEntity?>

    @Query(
        """
        SELECT t.id, t.name, t.kind,
               EXISTS(SELECT 1 FROM exercise_tag et WHERE et.tagId = t.id AND et.exerciseId = :exerciseId) AS active
        FROM tag t
        ORDER BY t.kind, t.name COLLATE NOCASE
        """
    )
    fun tagsFor(exerciseId: Long): Flow<List<TagState>>

    @Query("UPDATE exercise SET rating = :rating WHERE id = :id")
    suspend fun setRating(id: Long, rating: Int)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun link(link: ExerciseTagEntity)

    @Query("DELETE FROM exercise_tag WHERE exerciseId = :exerciseId AND tagId = :tagId")
    suspend fun unlink(exerciseId: Long, tagId: Long)

    @Query("SELECT id FROM tag WHERE name = :name COLLATE NOCASE LIMIT 1")
    suspend fun tagId(name: String): Long?

    @Insert
    suspend fun insertTag(tag: TagEntity): Long
}
