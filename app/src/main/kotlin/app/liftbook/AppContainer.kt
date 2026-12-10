package app.liftbook

import android.content.Context
import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import app.liftbook.data.ProgramRepository
import app.liftbook.data.BackupWriter
import app.liftbook.data.HealthSync
import app.liftbook.data.SessionRepository
import app.liftbook.data.StatsRepository
import app.liftbook.data.SettingsStore
import app.liftbook.data.TransferRepository
import app.liftbook.data.WorkoutRepository
import app.liftbook.data.db.LiftbookDatabase
import app.liftbook.data.seed.Seeder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow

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

    private val seeder by lazy { Seeder(database, settings, benchHistory = appContext.packageName.endsWith(".bench")) }

    val programRepository by lazy { ProgramRepository(database, seeder) }

    val sessionRepository by lazy { SessionRepository(database) }

    val workoutRepository by lazy { WorkoutRepository(database, seeder, sessionRepository) }

    val statsRepository by lazy { StatsRepository(database, seeder) }

    val transferRepository by lazy { TransferRepository(database, seeder) }

    val settings by lazy { SettingsStore(appContext) }

    val health by lazy { HealthSync(appContext, database, settings) }

    val backup by lazy { BackupWriter(appContext, transferRepository, settings) }

    /** Outlives screens, so a backup started as the app goes to the background still finishes. */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** Text shared to Liftbook from another app, waiting for the import preview. */
    val incomingText = MutableStateFlow<String?>(null)
}
