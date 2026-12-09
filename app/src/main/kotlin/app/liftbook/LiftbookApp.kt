package app.liftbook

import android.app.Application

class LiftbookApp : Application() {
    val container by lazy { AppContainer(this) }
}
