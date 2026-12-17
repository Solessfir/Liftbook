package app.liftbook.data.db

import androidx.room3.AutoMigration
import androidx.room3.ColumnTypeConverters
import androidx.room3.Database
import androidx.room3.RoomDatabase

@Database(
    entities = [
        ExerciseEntity::class,
        TagEntity::class,
        ExerciseTagEntity::class,
        ProgramEntity::class,
        ProgramDayEntity::class,
        ProgramExerciseEntity::class,
        WorkoutEntity::class,
        WorkoutExerciseEntity::class,
        SetLogEntity::class,
        SessionEntity::class,
        FocusNoteEntity::class,
        BodyWeightEntity::class,
    ],
    version = 3,
    autoMigrations = [AutoMigration(from = 1, to = 2), AutoMigration(from = 2, to = 3)],
)
@ColumnTypeConverters(Converters::class)
abstract class LiftbookDatabase : RoomDatabase() {
    abstract fun exerciseDao(): ExerciseDao
    abstract fun programDao(): ProgramDao
    abstract fun tagDao(): TagDao
    abstract fun workoutDao(): WorkoutDao
    abstract fun sessionDao(): SessionDao
    abstract fun transferDao(): TransferDao
    abstract fun statsDao(): StatsDao
}
