package app.liftbook.ui.workout

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import app.liftbook.data.model.Muscle
import app.liftbook.ui.components.BodySide
import app.liftbook.ui.components.LiftbookIcons
import app.liftbook.ui.components.MuscleMap
import app.liftbook.ui.components.MuscleMapAspect
import app.liftbook.ui.displayText
import app.liftbook.ui.theme.Dimens
import app.liftbook.ui.theme.LiftbookColors

/** Tried in order after [NewPipe]: whoever installed a ReVanced build prefers it to the official app. */
private val YouTubeApps = listOf("anddea.youtube", "app.rvx.android.youtube", "app.revanced.android.youtube", "com.google.android.youtube")

/** Has no account, so how-to searches don't feed YouTube's recommendations. */
private const val NewPipe = "org.schabi.newpipe"

internal fun openHowTo(context: Context, url: String) {
    val uri = url.toUri()
    fun tryStart(intent: Intent): Boolean = try {
        context.startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        // Not installed or disabled.
        false
    }
    if (uri.host.orEmpty().let { it.endsWith("youtube.com") || it == "youtu.be" }) {
        // NewPipe opens video links but not search links; it does search shared plain text.
        val query = uri.takeIf { it.path == "/results" }?.getQueryParameter("search_query")
        val newPipe = if (query != null) {
            Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, query)
        } else {
            Intent(Intent.ACTION_VIEW, uri)
        }
        if (tryStart(newPipe.setPackage(NewPipe))) return
        for (app in YouTubeApps) if (tryStart(Intent(Intent.ACTION_VIEW, uri).setPackage(app))) return
    }
    CustomTabsIntent.Builder()
        .setColorScheme(CustomTabsIntent.COLOR_SCHEME_DARK)
        .build()
        .launchUrl(context, uri)
}

/** Long-press on an exercise: which muscles it works, its note, and the how-to video on request. */
@Composable
internal fun ExerciseInfoSheet(exercise: ExerciseUi, onSwap: () -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val primary = exercise.primaryMuscles
    val secondary = exercise.secondaryMuscles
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
            LegendRow(stringResource(R.string.muscles_main), primary, alpha = 1f)
            if (secondary.isNotEmpty()) LegendRow(stringResource(R.string.muscles_also), secondary, alpha = 0.45f)
            exercise.note?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = LiftbookColors.TextTertiary)
            }
        }
        Row(
            Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(RoundedCornerShape(12.dp))
                .clickable(role = Role.Button, onClick = onSwap)
                .padding(horizontal = Dimens.Inset),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(LiftbookIcons.Swap, contentDescription = null, tint = LiftbookColors.TextSecondary, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Text(stringResource(R.string.swap_title), style = MaterialTheme.typography.bodyLarge, color = LiftbookColors.TextSecondary)
        }
        Row(
            Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(RoundedCornerShape(12.dp))
                .clickable(role = Role.Button) { openHowTo(context, exercise.howToUrl) }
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

/** One dot per muscle group, in the same color and strength the map uses. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LegendRow(label: String, muscles: List<Muscle>, alpha: Float) {
    Row {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.width(64.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            for ((group, inGroup) in muscles.groupBy { it.group }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(10.dp).alpha(alpha).clip(CircleShape).background(LiftbookColors.muscle(group)))
                    Spacer(Modifier.width(6.dp))
                    Text(inGroup.displayText(), style = MaterialTheme.typography.bodyMedium, color = LiftbookColors.TextSecondary)
                }
            }
        }
    }
}
