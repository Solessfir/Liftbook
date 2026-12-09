package app.liftbook.data.db

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import app.liftbook.data.model.Muscle
import app.liftbook.data.model.SetType
import kotlinx.coroutines.flow.Flow

/** A program-day row joined with its exercise, for the workout list. */
data class PlannedExerciseRow(
    val id: Long,
    val exerciseId: Long,
    val name: String,
    val primaryMuscles: List<Muscle>,
    val position: Int,
    val repMin: Int,
    val repMax: Int,
    val setTypes: List<SetType>,
)

data class LibraryRow(
    val id: Long,
    val name: String,
    val primaryMuscles: List<Muscle>,
    val rating: Int,
    val inProgram: Boolean,
)

@Dao
interface ExerciseDao {
    @Insert
    suspend fun insertAll(exercises: List<ExerciseEntity>): List<Long>

    @Query("SELECT COUNT(*) FROM exercise")
    suspend fun count(): Int

    @Query(
        """
        SELECT e.id, e.name, e.primaryMuscles, e.rating,
               EXISTS(
                   SELECT 1 FROM program_exercise pe
                   JOIN program_day d ON d.id = pe.dayId
                   JOIN program p ON p.id = d.programId
                   WHERE pe.exerciseId = e.id AND p.isActive
               ) AS inProgram
        FROM exercise e
        ORDER BY e.name COLLATE NOCASE
        """
    )
    fun library(): Flow<List<LibraryRow>>
}

@Dao
interface TagDao {
    @Insert
    suspend fun insert(tag: TagEntity): Long
}

@Dao
interface ProgramDao {
    @Insert
    suspend fun insertProgram(program: ProgramEntity): Long

    @Insert
    suspend fun insertDay(day: ProgramDayEntity): Long

    @Insert
    suspend fun insertExercises(exercises: List<ProgramExerciseEntity>)

    @Query(
        """
        SELECT pe.id, pe.exerciseId, e.name, e.primaryMuscles, pe.position, pe.repMin, pe.repMax, pe.setTypes
        FROM program_exercise pe
        JOIN exercise e ON e.id = pe.exerciseId
        WHERE pe.dayId = (
            SELECT d.id FROM program_day d JOIN program p ON p.id = d.programId
            WHERE p.isActive ORDER BY d.position LIMIT 1
        )
        ORDER BY pe.position
        """
    )
    fun activeDayExercises(): Flow<List<PlannedExerciseRow>>
}

@Dao
interface WorkoutDao {
    @Insert
    suspend fun insertWorkout(workout: WorkoutEntity): Long

    @Insert
    suspend fun insertExercise(exercise: WorkoutExerciseEntity): Long

    @Insert
    suspend fun insertSets(sets: List<SetLogEntity>)
}
