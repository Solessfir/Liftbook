package app.liftbook

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.liftbook.ui.theme.Dimens
import app.liftbook.ui.theme.LiftbookColors
import app.liftbook.ui.theme.LiftbookTheme

/** Health Connect opens this from its permission screen to explain what Liftbook does with the data. */
class HealthRationaleActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        setContent {
            LiftbookTheme {
                Column(
                    Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = Dimens.Keyline, vertical = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(stringResource(R.string.health_connect), style = MaterialTheme.typography.titleLarge)
                    Text(stringResource(R.string.health_rationale), style = MaterialTheme.typography.bodyLarge, color = LiftbookColors.TextSecondary)
                }
            }
        }
    }
}
