package app.liftbook

import android.content.Context
import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import app.liftbook.data.ProgramRepository
import app.liftbook.data.SessionRepository
import app.liftbook.data.WorkoutRepository
import app.liftbook.data.db.LiftbookDatabase
import app.liftbook.data.seed.Seeder
import kotlinx.coroutines.Dispatchers

/** Manual DI: one instance per process, everything created lazily off the startup path. */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    // Room opens the file on first query, which always runs on the IO dispatcher.
    val database: LiftbookDatabase by lazy {
        Room.databaseBuilder<LiftbookDatabase>(appContext, "liftbook.db")
            .setDriver(BundledSQLiteDriver())
            .setQueryCoroutineContext(Dispatchers.IO)
            .build()
    }

    private val seeder by lazy { Seeder(database, benchHistory = appContext.packageName.endsWith(".bench")) }

    val programRepository by lazy { ProgramRepository(database, seeder) }

    val sessionRepository by lazy { SessionRepository(database) }

    val workoutRepository by lazy { WorkoutRepository(database, seeder, sessionRepository) }
}
