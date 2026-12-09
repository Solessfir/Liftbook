package app.liftbook.ui.stats

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import app.liftbook.R
import app.liftbook.ui.components.LocalBackdrop
import app.liftbook.ui.components.backdropSource
import app.liftbook.ui.theme.Dimens
import app.liftbook.ui.theme.LiftbookColors

@Composable
fun StatsScreen() {
    Box(
        Modifier.fillMaxSize().backdropSource(LocalBackdrop.current).padding(horizontal = Dimens.Keyline),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = stringResource(R.string.stats_empty),
            style = MaterialTheme.typography.bodyLarge,
            color = LiftbookColors.TextSecondary,
            textAlign = TextAlign.Center,
        )
    }
}
