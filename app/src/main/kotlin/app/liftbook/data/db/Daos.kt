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
    val secondaryMuscles: List<Muscle>,
    val equipment: Equipment,
    val incrementGrams: Int,
    val barGrams: Int?,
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
    val secondaryMuscles: List<Muscle>,
    val equipment: Equipment,
    val incrementGrams: Int,
    val barGrams: Int?,
    val howToUrl: String?,
    val position: Int,
    val repMin: Int,
    val repMax: Int,
    val setTypes: List<SetType>,
    val note: String?,
    val skipped: Boolean,
    val skippedSets: Int,
)

data class LibraryRow(
    val id: Long,
    val name: String,
    val primaryMuscles: List<Muscle>,
    val rating: Int,
    val equipment: Equipment,
    val inProgram: Boolean,
)

/** An exercise as the swap / add picker lists it. */
data class PickerRow(
    val id: Long,
    val name: String,
    val primaryMuscles: List<Muscle>,
    val rating: Int,
    val unavailable: Boolean,
)

@Dao
interface ExerciseDao {
    @Query("UPDATE exercise SET incrementGrams = 1000")
    suspend fun wholeKiloSteps()

    @Query(
        """
        SELECT e.id, e.name, e.primaryMuscles, e.rating,
               EXISTS(
                   SELECT 1 FROM exercise_tag et JOIN tag t ON t.id = et.tagId
                   WHERE et.exerciseId = e.id AND t.kind = 'Unavailable'
               ) AS unavailable
        FROM exercise e
        ORDER BY e.name COLLATE NOCASE
        """
    )
    fun pickerRows(): Flow<List<PickerRow>>

    @Query("UPDATE exercise SET incrementGrams = :incrementGrams, barGrams = :barGrams WHERE id = :id")
    suspend fun updateWeights(id: Long, incrementGrams: Int, barGrams: Int?)

    @Insert
    suspend fun insertAll(exercises: List<ExerciseEntity>): List<Long>

    @Query("UPDATE exercise SET barGrams = :barGrams WHERE id = :id")
    suspend fun setBar(id: Long, barGrams: Int)

    @Query("UPDATE exercise SET rating = :rating WHERE id = :id")
    suspend fun setRating(id: Long, rating: Int)

    @Query("SELECT COUNT(*) FROM exercise")
    suspend fun count(): Int

    @Query("SELECT id, name FROM exercise")
    suspend fun names(): List<ExerciseName>

    @Query(
        """
        SELECT e.id, e.name, e.primaryMuscles, e.rating, e.equipment,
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

    /** Which days of the active program use each exercise, in day order. */
    @Query(
        """
        SELECT DISTINCT pe.exerciseId, d.name AS day, d.position FROM program_exercise pe
        JOIN program_day d ON d.id = pe.dayId
        JOIN program p ON p.id = d.programId
        WHERE p.isActive
        ORDER BY d.position
        """
    )
    fun exerciseDays(): Flow<List<ExerciseDay>>
}

data class ExerciseDay(val exerciseId: Long, val day: String, val position: Int)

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
        SELECT pe.id, pe.dayId, pe.exerciseId, e.name, e.primaryMuscles, e.secondaryMuscles, e.equipment, e.incrementGrams, e.barGrams, e.howToUrl,
               pe.position, pe.repMin, pe.repMax, pe.setTypes, pe.note
        FROM program_exercise pe
        JOIN exercise e ON e.id = pe.exerciseId
        WHERE pe.dayId = :dayId
        ORDER BY pe.position
        """
    )
    fun dayExercises(dayId: Long): Flow<List<PlannedExerciseRow>>

    @Query(
        """
        SELECT d.id FROM program_day d JOIN program p ON p.id = d.programId
        WHERE p.isActive ORDER BY d.position
        """
    )
    fun activeDayIds(): Flow<List<Long>>

    @Query(
        """
        SELECT d.* FROM program_day d JOIN program p ON p.id = d.programId
        WHERE p.isActive ORDER BY d.position
        """
    )
    fun activeDays(): Flow<List<ProgramDayEntity>>

    @Query(
        """
        SELECT d.id FROM program_day d JOIN program p ON p.id = d.programId
        WHERE p.isActive ORDER BY d.position
        """
    )
    suspend fun activeDayIdsNow(): List<Long>

    @Query("SELECT id FROM program WHERE isActive LIMIT 1")
    suspend fun activeProgramId(): Long?

    @Query("SELECT COUNT(*) FROM program_day WHERE programId = :programId")
    suspend fun dayCount(programId: Long): Int

    @Query(
        """
        UPDATE program_exercise SET exerciseId = :to
        WHERE exerciseId = :from AND dayId IN (SELECT id FROM program_day WHERE programId = :programId AND name = :day)
        """
    )
    suspend fun swapInDay(programId: Long, day: String, from: Long, to: Long)

    @Query("SELECT id FROM program_day WHERE programId = :programId AND name = :day LIMIT 1")
    suspend fun dayIdByName(programId: Long, day: String): Long?

    @Query("SELECT COALESCE(MAX(position) + 1, 0) FROM program_exercise WHERE dayId = :dayId")
    suspend fun nextPosition(dayId: Long): Int

    @Query("SELECT COUNT(*) FROM program_exercise WHERE dayId = :dayId AND exerciseId = :exerciseId")
    suspend fun countInDay(dayId: Long, exerciseId: Long): Int

    @Query("UPDATE program_exercise SET position = position + 1 WHERE dayId = :dayId AND position >= :from")
    suspend fun shiftPositions(dayId: Long, from: Int)

    @Query("SELECT position FROM program_exercise WHERE dayId = :dayId AND exerciseId = :exerciseId LIMIT 1")
    suspend fun positionOf(dayId: Long, exerciseId: Long): Int?

    @Query("SELECT * FROM program_exercise WHERE dayId = :dayId ORDER BY position")
    suspend fun dayRows(dayId: Long): List<ProgramExerciseEntity>

    @Query("DELETE FROM program_exercise WHERE dayId = :dayId")
    suspend fun clearDay(dayId: Long)

    @Query("SELECT * FROM program ORDER BY id")
    fun programs(): Flow<List<ProgramEntity>>

    @Query(
        """
        SELECT d.id, d.programId, d.name, (SELECT COUNT(*) FROM program_exercise pe WHERE pe.dayId = d.id) AS exercises
        FROM program_day d ORDER BY d.programId, d.position
        """
    )
    fun daySummaries(): Flow<List<DaySummary>>

    @Query("SELECT * FROM program WHERE id = :id")
    suspend fun program(id: Long): ProgramEntity?

    @Query("SELECT * FROM program_day WHERE programId = :programId ORDER BY position")
    suspend fun days(programId: Long): List<ProgramDayEntity>

    @Query("SELECT * FROM program_day WHERE id = :id")
    suspend fun day(id: Long): ProgramDayEntity?

    @Query("SELECT * FROM program_exercise WHERE dayId IN (:dayIds) ORDER BY dayId, position")
    suspend fun rowsOf(dayIds: List<Long>): List<ProgramExerciseEntity>

    @Query("SELECT COALESCE(MAX(position) + 1, 0) FROM program_day WHERE programId = :programId")
    suspend fun nextDayPosition(programId: Long): Int

    @Query("UPDATE program SET isActive = (id = :id)")
    suspend fun activate(id: Long)

    @Query("UPDATE program SET name = :name WHERE id = :id")
    suspend fun renameProgram(id: Long, name: String)

    @Query("UPDATE program_day SET name = :name WHERE id = :id")
    suspend fun renameDay(id: Long, name: String)

    @Query("DELETE FROM program WHERE id = :id")
    suspend fun deleteProgram(id: Long)

    @Query("DELETE FROM program_day WHERE id = :id")
    suspend fun deleteDay(id: Long)

    @Insert
    suspend fun insertDays(days: List<ProgramDayEntity>)

    @Insert
    suspend fun insertDayEntity(day: ProgramDayEntity)

    @Query(
        """
        SELECT d.id FROM program_day d
        WHERE d.programId = :programId AND NOT EXISTS (SELECT 1 FROM program_exercise pe WHERE pe.dayId = d.id)
        ORDER BY d.position
        """
    )
    suspend fun emptyDays(programId: Long): List<Long>

    @Query("SELECT EXISTS (SELECT 1 FROM workout WHERE dayId = :dayId)")
    suspend fun hasWorkouts(dayId: Long): Boolean

    @Query("SELECT id, dayId FROM workout WHERE dayId IN (:dayIds)")
    suspend fun workoutsOf(dayIds: List<Long>): List<DoneWorkout>

    @Query("UPDATE workout SET dayId = :dayId WHERE id IN (:workoutIds)")
    suspend fun relinkWorkouts(workoutIds: List<Long>, dayId: Long)
}

data class DaySummary(val id: Long, val programId: Long, val name: String, val exercises: Int)

@Dao
interface WorkoutDao {
    @Query("SELECT * FROM workout ORDER BY date, position")
    fun workouts(): Flow<List<WorkoutEntity>>

    /** Workouts with at least one logged set, oldest first: they make up the rounds of program days. */
    @Query(
        """
        SELECT w.id, w.dayId FROM workout w
        WHERE EXISTS (SELECT 1 FROM workout_exercise we JOIN set_log s ON s.workoutExerciseId = we.id WHERE we.workoutId = w.id)
        ORDER BY w.date, w.position
        """
    )
    fun doneWorkouts(): Flow<List<DoneWorkout>>

    @Query(
        """
        SELECT w.dayId FROM workout w
        WHERE EXISTS (SELECT 1 FROM workout_exercise we JOIN set_log s ON s.workoutExerciseId = we.id WHERE we.workoutId = w.id)
        ORDER BY w.date, w.position
        """
    )
    suspend fun doneDayIdsNow(): List<Long?>

    @Query(
        """
        SELECT we.id, we.workoutId, we.exerciseId, e.name, e.primaryMuscles, e.secondaryMuscles, e.equipment, e.incrementGrams, e.barGrams, e.howToUrl,
               we.position, we.repMin, we.repMax, we.setTypes, we.note, we.skipped, we.skippedSets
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

    @Query("SELECT id FROM workout WHERE date = :date AND dayId IS :dayId ORDER BY position DESC LIMIT 1")
    suspend fun workoutFor(date: LocalDate, dayId: Long?): Long?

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

    @Query("UPDATE workout_exercise SET skipped = :skipped WHERE id = :id")
    suspend fun updateSkipped(id: Long, skipped: Boolean)

    @Query("UPDATE workout_exercise SET skippedSets = :mask WHERE id = :id")
    suspend fun updateSkippedSets(id: Long, mask: Int)

    @Query("UPDATE workout_exercise SET setTypes = :setTypes WHERE id = :id")
    suspend fun updateSetTypes(id: Long, setTypes: List<SetType>)

    @Query("UPDATE workout SET feel = :feel WHERE id = :id")
    suspend fun updateFeel(id: Long, feel: Int?)

    @Query("SELECT * FROM workout WHERE id = :id")
    suspend fun workout(id: Long): WorkoutEntity?

    @Query("DELETE FROM workout WHERE id = :id")
    suspend fun deleteWorkout(id: Long)

    @Query("SELECT * FROM workout_exercise WHERE workoutId = :workoutId ORDER BY position")
    suspend fun workoutRows(workoutId: Long): List<WorkoutExerciseEntity>

    @Query("SELECT s.* FROM set_log s JOIN workout_exercise we ON we.id = s.workoutExerciseId WHERE we.workoutId = :workoutId")
    suspend fun workoutLogs(workoutId: Long): List<SetLogEntity>

    @Query("DELETE FROM workout_exercise WHERE workoutId = :workoutId")
    suspend fun clearWorkout(workoutId: Long)

    @Insert
    suspend fun insertExercises(exercises: List<WorkoutExerciseEntity>): List<Long>
}

data class ExerciseName(val id: Long, val name: String)

data class DoneWorkout(val id: Long, val dayId: Long?)
