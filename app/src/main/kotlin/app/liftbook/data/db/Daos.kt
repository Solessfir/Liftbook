package app.liftbook.data.db

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import app.liftbook.data.model.Equipment
import app.liftbook.data.model.Muscle
import app.liftbook.data.model.SetType
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

/** A program-day row joined with its exercise: the plan for a workout not yet started. */
data class PlannedExerciseRow(
    val id: Long,
    val dayId: Long,
    val exerciseId: Long,
    val name: String,
    val primaryMuscles: List<Muscle>,
    val equipment: Equipment,
    val incrementGrams: Int,
    val howToUrl: String?,
    val position: Int,
    val repMin: Int,
    val repMax: Int,
    val setTypes: List<SetType>,
    val note: String?,
)

/** A workout's own copy of one exercise, joined with the exercise. */
data class WorkoutExerciseRow(
    val id: Long,
    val workoutId: Long,
    val exerciseId: Long,
    val name: String,
    val primaryMuscles: List<Muscle>,
    val equipment: Equipment,
    val incrementGrams: Int,
    val howToUrl: String?,
    val position: Int,
    val repMin: Int,
    val repMax: Int,
    val setTypes: List<SetType>,
    val note: String?,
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
        SELECT d.id FROM program_day d JOIN program p ON p.id = d.programId
        WHERE p.isActive ORDER BY d.position LIMIT 1
        """
    )
    suspend fun activeDayId(): Long?

    @Query(
        """
        SELECT pe.id, pe.dayId, pe.exerciseId, e.name, e.primaryMuscles, e.equipment, e.incrementGrams, e.howToUrl,
               pe.position, pe.repMin, pe.repMax, pe.setTypes, pe.note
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
    @Query("SELECT * FROM workout ORDER BY date, position")
    fun workouts(): Flow<List<WorkoutEntity>>

    /** Dates of workouts with at least one logged set, for the week dots. */
    @Query(
        """
        SELECT w.date FROM workout w
        WHERE EXISTS (SELECT 1 FROM workout_exercise we JOIN set_log s ON s.workoutExerciseId = we.id WHERE we.workoutId = w.id)
        """
    )
    fun doneDates(): Flow<List<LocalDate>>

    @Query(
        """
        SELECT we.id, we.workoutId, we.exerciseId, e.name, e.primaryMuscles, e.equipment, e.incrementGrams, e.howToUrl,
               we.position, we.repMin, we.repMax, we.setTypes, we.note
        FROM workout_exercise we
        JOIN exercise e ON e.id = we.exerciseId
        WHERE we.workoutId = :workoutId
        ORDER BY we.position
        """
    )
    fun exercises(workoutId: Long): Flow<List<WorkoutExerciseRow>>

    @Query("SELECT s.* FROM set_log s JOIN workout_exercise we ON we.id = s.workoutExerciseId WHERE we.workoutId = :workoutId")
    fun sets(workoutId: Long): Flow<List<SetLogEntity>>

    /**
     * For each exercise, the sets of its most recent workout before (date, position) that has any
     * logged set. Feeds prefill and the "Last time" caption.
     */
    @Query(
        """
        SELECT s.* FROM set_log s
        WHERE s.workoutExerciseId IN (
            SELECT (
                SELECT we.id FROM workout_exercise we
                JOIN workout w ON w.id = we.workoutId
                WHERE we.exerciseId = x.id
                  AND (w.date < :date OR (w.date = :date AND w.position < :position))
                  AND EXISTS (SELECT 1 FROM set_log l WHERE l.workoutExerciseId = we.id)
                ORDER BY w.date DESC, w.position DESC
                LIMIT 1
            )
            FROM exercise x WHERE x.id IN (:exerciseIds)
        )
        ORDER BY s.position
        """
    )
    fun previousSets(exerciseIds: List<Long>, date: LocalDate, position: Int): Flow<List<SetLogEntity>>

    @Query("SELECT feel FROM workout WHERE id = :id")
    fun feel(id: Long): Flow<Int?>

    @Query("SELECT id FROM workout WHERE date = :date AND position = :position")
    suspend fun workoutAt(date: LocalDate, position: Int): Long?

    @Query("SELECT COUNT(*) FROM workout WHERE date = :date")
    suspend fun countOn(date: LocalDate): Int

    @Query("SELECT id FROM workout_exercise WHERE workoutId = :workoutId ORDER BY position")
    suspend fun exerciseIds(workoutId: Long): List<Long>

    @Insert
    suspend fun insertWorkout(workout: WorkoutEntity): Long

    @Insert
    suspend fun insertExercise(exercise: WorkoutExerciseEntity): Long

    @Insert
    suspend fun insertSets(sets: List<SetLogEntity>): List<Long>

    @Insert
    suspend fun insertSet(set: SetLogEntity): Long

    @Query("DELETE FROM set_log WHERE id IN (:ids)")
    suspend fun deleteSets(ids: List<Long>)

    @Query("UPDATE set_log SET weightGrams = :weightGrams, reps = :reps WHERE id = :id")
    suspend fun updateSet(id: Long, weightGrams: Int, reps: Int)

    @Query("UPDATE set_log SET position = position + :delta WHERE workoutExerciseId = :workoutExerciseId AND position >= :from")
    suspend fun shiftSets(workoutExerciseId: Long, from: Int, delta: Int)

    @Query("UPDATE workout_exercise SET setTypes = :setTypes WHERE id = :id")
    suspend fun updateSetTypes(id: Long, setTypes: List<SetType>)

    @Query("UPDATE workout SET feel = :feel WHERE id = :id")
    suspend fun updateFeel(id: Long, feel: Int?)
}
