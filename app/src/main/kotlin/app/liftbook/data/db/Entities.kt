package app.liftbook.data.db

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import androidx.room3.PrimaryKey
import app.liftbook.data.model.BodyWeightSource
import app.liftbook.data.model.Equipment
import app.liftbook.data.model.Muscle
import app.liftbook.data.model.SessionSource
import app.liftbook.data.model.SetType
import app.liftbook.data.model.TagKind
import java.time.Instant
import java.time.LocalDate

@Entity(tableName = "exercise", indices = [Index("name")])
data class ExerciseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val aliases: List<String> = emptyList(),
    val primaryMuscles: List<Muscle>,
    val secondaryMuscles: List<Muscle> = emptyList(),
    val equipment: Equipment,
    /** Weight swipe step. */
    val incrementGrams: Int,
    /** Empty bar for the plate hint; null uses the equipment's standard bar. */
    val barGrams: Int? = null,
    val howToUrl: String? = null,
    val isCustom: Boolean = false,
    /** -1 dislike, 0 none, 1 like. */
    val rating: Int = 0,
)

@Entity(tableName = "tag")
data class TagEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val kind: TagKind,
)

@Entity(
    tableName = "exercise_tag",
    primaryKeys = ["exerciseId", "tagId"],
    foreignKeys = [
        ForeignKey(ExerciseEntity::class, ["id"], ["exerciseId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(TagEntity::class, ["id"], ["tagId"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("tagId")],
)
data class ExerciseTagEntity(val exerciseId: Long, val tagId: Long)

@Entity(tableName = "program")
data class ProgramEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val isActive: Boolean,
)

@Entity(
    tableName = "program_day",
    foreignKeys = [ForeignKey(ProgramEntity::class, ["id"], ["programId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("programId")],
)
data class ProgramDayEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val programId: Long,
    val position: Int,
    val name: String,
)

@Entity(
    tableName = "program_exercise",
    foreignKeys = [
        ForeignKey(ProgramDayEntity::class, ["id"], ["dayId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(ExerciseEntity::class, ["id"], ["exerciseId"]),
    ],
    indices = [Index("dayId"), Index("exerciseId")],
)
data class ProgramExerciseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val dayId: Long,
    val exerciseId: Long,
    val position: Int,
    val repMin: Int,
    val repMax: Int,
    /** Ordered set types; its size is the set count. */
    val setTypes: List<SetType>,
    val note: String? = null,
)

/** One planned or done workout, copied from the template when first shown or edited. */
@Entity(
    tableName = "workout",
    foreignKeys = [ForeignKey(ProgramDayEntity::class, ["id"], ["dayId"], onDelete = ForeignKey.SET_NULL)],
    indices = [Index("date"), Index("dayId")],
)
data class WorkoutEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: LocalDate,
    val dayId: Long?,
    val position: Int,
    val feel: Int? = null,
)

@Entity(
    tableName = "workout_exercise",
    foreignKeys = [
        ForeignKey(WorkoutEntity::class, ["id"], ["workoutId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(ExerciseEntity::class, ["id"], ["exerciseId"]),
    ],
    indices = [Index("workoutId"), Index("exerciseId")],
)
data class WorkoutExerciseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val workoutId: Long,
    val exerciseId: Long,
    val position: Int,
    val repMin: Int,
    val repMax: Int,
    val setTypes: List<SetType>,
    val note: String? = null,
    /** Skipped this time: shown greyed out, kept so it can come back. */
    @ColumnInfo(defaultValue = "0") val skipped: Boolean = false,
    /** Bit n set: set n is skipped this time. */
    @ColumnInfo(defaultValue = "0") val skippedSets: Int = 0,
)

@Entity(
    tableName = "set_log",
    foreignKeys = [
        ForeignKey(WorkoutExerciseEntity::class, ["id"], ["workoutExerciseId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(ExerciseEntity::class, ["id"], ["exerciseId"]),
    ],
    // (exerciseId, completedAt) serves "last time" prefill and per-exercise history.
    indices = [Index("workoutExerciseId"), Index("exerciseId", "completedAt")],
)
data class SetLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val workoutExerciseId: Long,
    val exerciseId: Long,
    val position: Int,
    val weightGrams: Int,
    val reps: Int,
    val type: SetType,
    val rpe: Int? = null,
    val completedAt: Instant,
)

@Entity(
    tableName = "session",
    foreignKeys = [ForeignKey(WorkoutEntity::class, ["id"], ["workoutId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("workoutId")],
)
data class SessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val workoutId: Long,
    val startedAt: Instant,
    /** Null while the session runs. */
    val endedAt: Instant? = null,
    val startSource: SessionSource,
    val endSource: SessionSource? = null,
    val healthConnectId: String? = null,
)

/** Short advice tied to an exercise, imported from an AI reply. */
@Entity(
    tableName = "focus_note",
    foreignKeys = [ForeignKey(ExerciseEntity::class, ["id"], ["exerciseId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("exerciseId")],
)
data class FocusNoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val exerciseId: Long?,
    val text: String,
    val createdAt: Instant,
    val expiresAt: Instant,
    val dismissed: Boolean = false,
)

@Entity(tableName = "body_weight", indices = [Index("date")])
data class BodyWeightEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: LocalDate,
    val grams: Int,
    val source: BodyWeightSource,
)
