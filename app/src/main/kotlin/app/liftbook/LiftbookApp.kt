package app.liftbook

import android.app.Application
import androidx.work.Configuration
import app.liftbook.ui.MuscleNames

class LiftbookApp : Application(), Configuration.Provider {
    val container by lazy { AppContainer(this) }

    // Providing the configuration here lets WorkManager initialize on demand (the widget is its only user).
    override val workManagerConfiguration: Configuration get() = Configuration.Builder().build()

    override fun onCreate() {
        super.onCreate()
        MuscleNames.init(this)
    }
}
