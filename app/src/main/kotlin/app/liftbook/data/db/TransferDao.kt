package app.liftbook.data.db

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import app.liftbook.data.model.TagKind
import kotlinx.coroutines.flow.Flow
import java.time.Instant
import java.time.LocalDate

data class ExerciseTagRow(val exerciseId: Long, val tagId: Long, val name: String, val kind: TagKind)

/** An unexpired focus note, joined with its exercise for the workout rows. */
data class FocusRow(val id: Long, val exerciseId: Long, val text: String)

/** Reads and writes behind Markdown export/import, the AI round-trip and the backup folder. */
@Dao
interface TransferDao {
    @Query("SELECT * FROM exercise")
    suspend fun exercises(): List<ExerciseEntity>

    @Query("SELECT et.exerciseId, t.id AS tagId, t.name, t.kind FROM exercise_tag et JOIN tag t ON t.id = et.tagId")
    suspend fun exerciseTags(): List<ExerciseTagRow>

    @Query("SELECT * FROM tag")
    suspend fun tags(): List<TagEntity>

    @Insert
    suspend fun insertTag(tag: TagEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertExerciseTag(link: ExerciseTagEntity): Long

    @Query("DELETE FROM exercise_tag WHERE exerciseId = :exerciseId AND tagId = :tagId")
    suspend fun deleteExerciseTag(exerciseId: Long, tagId: Long)

    @Insert
    suspend fun insertExercise(exercise: ExerciseEntity): Long

    @Query("UPDATE exercise SET incrementGrams = :incrementGrams, howToUrl = :howToUrl WHERE id = :id")
    suspend fun updateExercise(id: Long, incrementGrams: Int, howToUrl: String?)

    @Query("SELECT * FROM program WHERE isActive LIMIT 1")
    suspend fun activeProgram(): ProgramEntity?

    @Query("SELECT * FROM program_day WHERE programId = :programId ORDER BY position")
    suspend fun days(programId: Long): List<ProgramDayEntity>

    @Query("DELETE FROM program_day WHERE id = :id")
    suspend fun deleteDay(id: Long)

    @Query("UPDATE program SET name = :name WHERE id = :id")
    suspend fun renameProgram(id: Long, name: String)

    @Query("UPDATE program_day SET name = :name WHERE id = :id")
    suspend fun renameDay(id: Long, name: String)

    @Query("SELECT * FROM workout ORDER BY date, position")
    suspend fun allWorkouts(): List<WorkoutEntity>

    @Query("SELECT * FROM workout WHERE date >= :from AND date <= :to ORDER BY date, position")
    suspend fun workoutsBetween(from: LocalDate, to: LocalDate): List<WorkoutEntity>

    @Query("SELECT COUNT(*) FROM workout WHERE date = :date")
    suspend fun countOn(date: LocalDate): Int

    @Insert
    suspend fun insertFocus(notes: List<FocusNoteEntity>): List<Long>

    @Query("DELETE FROM focus_note WHERE id IN (:ids)")
    suspend fun deleteFocus(ids: List<Long>)

    @Query("UPDATE focus_note SET dismissed = 1 WHERE id = :id")
    suspend fun dismissFocus(id: Long)

    @Query("UPDATE focus_note SET dismissed = 0 WHERE id = :id")
    suspend fun restoreFocus(id: Long)

    @Query(
        """
        SELECT id, exerciseId, text FROM focus_note
        WHERE NOT dismissed AND exerciseId IS NOT NULL AND expiresAt > :now
        ORDER BY createdAt DESC
        """
    )
    fun activeFocus(now: Instant): Flow<List<FocusRow>>
}
