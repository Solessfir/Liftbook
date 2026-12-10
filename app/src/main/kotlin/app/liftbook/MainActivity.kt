package app.liftbook

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.metrics.performance.JankStats
import app.liftbook.ui.nav.LiftbookRoot
import app.liftbook.widget.TodayWidget
import app.liftbook.ui.theme.LiftbookTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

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
        if (savedInstanceState == null) receiveShare(intent)
        // Field signal next to the Macrobenchmark lab numbers: logs every janky frame with its UI state.
        jankStats = JankStats.createAndTrack(window) { frame ->
            if (frame.isJank) Log.w(JANK_TAG, frame.toString())
        }
    }

    override fun onResume() {
        super.onResume()
        jankStats?.isTrackingEnabled = true
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        receiveShare(intent)
    }

    override fun onStart() {
        super.onStart()
        val container = (application as LiftbookApp).container
        // Off the startup path: Health Connect binds a system service.
        container.appScope.launch {
            delay(HealthDelayMs)
            container.health.sync()
        }
    }

    override fun onStop() {
        super.onStop()
        val container = (application as LiftbookApp).container
        container.appScope.launch { container.backup.write() }
        container.appScope.launch { TodayWidget.refresh(applicationContext) }
    }

    /** Text or a Markdown file shared to Liftbook opens the import preview. */
    private fun receiveShare(intent: Intent?) {
        if (intent?.action != Intent.ACTION_SEND) return
        val container = (application as LiftbookApp).container
        val text = intent.getStringExtra(Intent.EXTRA_TEXT)
        val stream = intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
        container.appScope.launch {
            val shared = text ?: stream?.let { uri ->
                runCatching { contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() } }.getOrNull()
            }
            if (shared != null) container.incomingText.value = shared
        }
    }

    override fun onPause() {
        jankStats?.isTrackingEnabled = false
        super.onPause()
    }

    private companion object {
        const val JANK_TAG = "LiftbookJank"
        const val HealthDelayMs = 2_000L
    }
}
