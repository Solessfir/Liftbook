package app.liftbook.ui.nav

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.liftbook.R
import app.liftbook.ui.components.Backdrop
import app.liftbook.ui.components.LiftbookIcons
import app.liftbook.ui.components.glass
import app.liftbook.ui.theme.LiftbookColors
import java.time.Duration
import java.time.Instant
import kotlinx.coroutines.delay

@Immutable
private data class Destination(val key: Any, val label: Int, val icon: ImageVector, val tag: String)

private val destinations = listOf(
    Destination(WorkoutKey, R.string.nav_workout, LiftbookIcons.Workout, "nav_workout"),
    Destination(StatsKey, R.string.nav_stats, LiftbookIcons.Stats, "nav_stats"),
    Destination(ExercisesKey, R.string.nav_exercises, LiftbookIcons.Exercises, "nav_exercises"),
)

// Icon-only bar: 56 with 4 padding, so the selected pill is 48 tall with radius 24, concentric with the bar's 28.
private val BarShape = RoundedCornerShape(28.dp)
private val ItemShape = RoundedCornerShape(24.dp)
val NavBarHeight = 56.dp

/** Distance from the screen edges to the floating bar. */
val NavBarMargin = 12.dp

@Composable
fun FloatingNavBar(
    selected: Any,
    onSelect: (Any) -> Unit,
    sessionRunning: Boolean,
    sessionStart: Instant?,
    onSession: () -> Unit,
    backdrop: Backdrop,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .height(NavBarHeight)
            .glass(backdrop, BarShape, LiftbookColors.Glass, blur = 24.dp)
            .padding(4.dp)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (d in destinations) {
            val isSelected = d.key == selected
            NavItem(
                label = stringResource(d.label),
                icon = d.icon,
                selected = isSelected,
                onClick = { onSelect(d.key) },
                modifier = Modifier.weight(1f).testTag(d.tag),
            )
        }
        Box(
            Modifier
                .padding(horizontal = 4.dp)
                .size(width = 1.dp, height = 24.dp)
                .background(LiftbookColors.OutlineVariant)
        )
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .clip(ItemShape)
                .clickable(role = Role.Button, onClick = onSession)
                .testTag("session_button"),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                if (sessionRunning) LiftbookIcons.Stop else LiftbookIcons.Start,
                contentDescription = stringResource(if (sessionRunning) R.string.session_stop else R.string.session_start),
                tint = if (sessionRunning) LiftbookColors.Halt else LiftbookColors.Go,
                modifier = Modifier.size(if (sessionRunning) 18.dp else 22.dp),
            )
            if (sessionRunning && sessionStart != null) {
                Spacer(Modifier.width(4.dp))
                Elapsed(sessionStart)
            }
        }
    }
}

/** Session time, ticking once a second: only this text recomposes. */
@Composable
private fun Elapsed(start: Instant) {
    val now by produceState(Instant.now(), start) {
        while (true) {
            value = Instant.now()
            delay(1_000 - System.currentTimeMillis() % 1_000)
        }
    }
    val s = Duration.between(start, now).seconds.coerceAtLeast(0)
    val text = if (s < 3600) "%d:%02d".format(s / 60, s % 60) else "%d:%02d".format(s / 3600, s / 60 % 60)
    Text(text, style = MaterialTheme.typography.labelMedium, color = LiftbookColors.TextSecondary, maxLines = 1)
}

@Composable
private fun NavItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val color = if (selected) LiftbookColors.Text else LiftbookColors.TextSecondary
    // No visible label: the name is still the tab's content description for TalkBack.
    Box(
        modifier = modifier
            .fillMaxHeight()
            .clip(ItemShape)
            .then(if (selected) Modifier.background(LiftbookColors.Tonal) else Modifier)
            .selectable(selected = selected, onClick = onClick, role = Role.Tab),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = label, tint = color, modifier = Modifier.size(24.dp))
    }
}
