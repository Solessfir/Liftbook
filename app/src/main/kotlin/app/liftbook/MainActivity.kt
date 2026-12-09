package app.liftbook

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.metrics.performance.JankStats
import app.liftbook.ui.nav.LiftbookRoot
import app.liftbook.ui.theme.LiftbookTheme

class MainActivity : ComponentActivity() {
    private var jankStats: JankStats? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        setContent {
            LiftbookTheme { LiftbookRoot() }
        }
        // Field signal next to the Macrobenchmark lab numbers: logs every janky frame with its UI state.
        jankStats = JankStats.createAndTrack(window) { frame ->
            if (frame.isJank) Log.w(JANK_TAG, frame.toString())
        }
    }

    override fun onResume() {
        super.onResume()
        jankStats?.isTrackingEnabled = true
    }

    override fun onPause() {
        jankStats?.isTrackingEnabled = false
        super.onPause()
    }

    private companion object {
        const val JANK_TAG = "LiftbookJank"
    }
}
