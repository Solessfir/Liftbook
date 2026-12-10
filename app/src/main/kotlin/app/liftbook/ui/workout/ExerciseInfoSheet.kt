package app.liftbook.ui.workout

import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import app.liftbook.R
import app.liftbook.ui.components.BodySide
import app.liftbook.ui.components.LiftbookIcons
import app.liftbook.ui.components.MuscleMap
import app.liftbook.ui.components.MuscleMapAspect
import app.liftbook.ui.displayText
import app.liftbook.ui.theme.Dimens
import app.liftbook.ui.theme.LiftbookColors

/** Long-press on an exercise: which muscles it works, its note, and the how-to video on request. */
@Composable
internal fun ExerciseInfoSheet(exercise: ExerciseUi, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val primary = exercise.primaryMuscles
    val secondary = exercise.secondaryMuscles
    val color = LiftbookColors.muscle(exercise.group)
    BottomSheetOverlay(onDismiss) {
        SheetTitle(exercise.name)
        val mapLabel = buildString {
            append(primary.displayText())
            if (secondary.isNotEmpty()) append("; ").append(secondary.displayText())
        }
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(Dimens.CardRadius - 8.dp))
                .background(LiftbookColors.GlassOverlay)
                .padding(top = 14.dp, bottom = 10.dp)
                .semantics { contentDescription = mapLabel },
            horizontalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterHorizontally),
        ) {
            for (side in BodySide.entries) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    MuscleMap(side, primary, secondary, Modifier.width(120.dp).aspectRatio(MuscleMapAspect))
                    Spacer(Modifier.height(6.dp))
                    Text(
                        stringResource(if (side == BodySide.Front) R.string.body_front else R.string.body_back),
                        style = MaterialTheme.typography.labelSmall,
                        color = LiftbookColors.TextTertiary,
                    )
                }
            }
        }
        Column(Modifier.padding(horizontal = Dimens.Inset, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            LegendRow(stringResource(R.string.muscles_main), primary.displayText(), Modifier.background(color, CircleShape))
            if (secondary.isNotEmpty()) {
                LegendRow(
                    stringResource(R.string.muscles_also),
                    secondary.displayText(),
                    Modifier.alpha(0.45f).background(LiftbookColors.muscle(secondary.first().group), CircleShape),
                )
            }
            exercise.note?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = LiftbookColors.TextTertiary)
            }
        }
        Row(
            Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(RoundedCornerShape(12.dp))
                .clickable(role = Role.Button) {
                    CustomTabsIntent.Builder()
                        .setColorScheme(CustomTabsIntent.COLOR_SCHEME_DARK)
                        .build()
                        .launchUrl(context, exercise.howToUrl.toUri())
                }
                .padding(horizontal = Dimens.Inset),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(LiftbookIcons.Video, contentDescription = null, tint = LiftbookColors.TextSecondary, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Text(
                stringResource(R.string.how_to_video),
                style = MaterialTheme.typography.bodyLarge,
                color = LiftbookColors.TextSecondary,
                modifier = Modifier.weight(1f),
            )
            Icon(LiftbookIcons.External, contentDescription = null, tint = LiftbookColors.TextSecondary, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
private fun LegendRow(label: String, muscles: String, dot: Modifier) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).clip(CircleShape).then(dot))
        Spacer(Modifier.width(8.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.width(8.dp))
        Text(muscles, style = MaterialTheme.typography.bodyMedium, color = LiftbookColors.TextSecondary)
    }
}
