package app.liftbook.ui.nav

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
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
    val anchor = remember { RippleAnchor() }
    Box(modifier.onPlaced { anchor.bar = it }.sessionRipples(sessionRunning, anchor)) {
    Row(
        modifier = Modifier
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
                .onPlaced { anchor.button = it }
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

/**
 * While a session runs, white rounded outlines grow out of the session button and fade, one pair
 * every few seconds. Between pulses nothing animates, so an idle screen draws no frames.
 */
private class RippleAnchor {
    var bar: LayoutCoordinates? = null
    var button: LayoutCoordinates? = null
}

private fun Modifier.sessionRipples(running: Boolean, anchor: RippleAnchor): Modifier = composed {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(running) {
        progress.snapTo(0f)
        while (running) {
            progress.animateTo(1f, tween(RipplePulseMs, easing = LinearEasing))
            progress.snapTo(0f)
            delay(RipplePauseMs)
        }
    }
    drawWithContent {
        drawContent()
        val p = progress.value
        if (p == 0f) return@drawWithContent
        val bar = anchor.bar ?: return@drawWithContent
        val button = anchor.button?.takeIf { it.isAttached } ?: return@drawWithContent
        val rect = bar.localBoundingBoxOf(button, clipBounds = false)
        val grow = RippleGrow.toPx()
        val radius = 24.dp.toPx()
        val stroke = Stroke(1.5.dp.toPx())
        for (k in 0 until 2) {
            val t = p * 1.4f - k * 0.4f
            if (t !in 0f..1f) continue
            val d = grow * FastOutSlowInEasing.transform(t)
            drawRoundRect(
                Color.White.copy(alpha = 0.45f * (1f - t)),
                topLeft = Offset(rect.left - d, rect.top - d),
                size = Size(rect.width + 2 * d, rect.height + 2 * d),
                cornerRadius = CornerRadius(radius + d),
                style = stroke,
            )
        }
    }
}

private const val RipplePulseMs = 1_400
private const val RipplePauseMs = 1_600L
private val RippleGrow = 14.dp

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
