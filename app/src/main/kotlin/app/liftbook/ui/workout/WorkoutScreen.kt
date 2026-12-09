package app.liftbook.ui.workout

import androidx.activity.compose.ReportDrawnWhen
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.liftbook.LiftbookApp
import app.liftbook.R
import app.liftbook.ui.components.GlassHeader
import app.liftbook.ui.components.rememberPrefetchingListState
import app.liftbook.ui.components.MuscleDot
import app.liftbook.ui.components.backdropSource
import app.liftbook.ui.components.LocalBackdrop
import app.liftbook.ui.components.screenContentPadding
import app.liftbook.ui.theme.Dimens
import app.liftbook.ui.theme.LiftbookColors
import java.time.format.DateTimeFormatter

private val headerDate = DateTimeFormatter.ofPattern("EEE, MMM d")

@Composable
fun WorkoutScreen() {
    val app = LocalContext.current.applicationContext as LiftbookApp
    val vm = viewModel { WorkoutViewModel(app.container.programRepository) }
    val state by vm.state.collectAsStateWithLifecycle()
    // Cold start counts as done only when today's exercises are on screen.
    ReportDrawnWhen { state.loaded }

    val backdrop = LocalBackdrop.current
    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            state = rememberPrefetchingListState(),
            modifier = Modifier
                .fillMaxSize()
                .backdropSource(backdrop)
                .testTag("workout_list"),
            contentPadding = screenContentPadding(),
        ) {
            items(state.rows, key = { it.id }, contentType = { 0 }) { row ->
                ExerciseRow(row)
            }
        }
        GlassHeader(backdrop) {
            Text(
                text = stringResource(R.string.header_date, headerDate.format(state.date), state.isoWeek),
                style = MaterialTheme.typography.bodyMedium,
                color = LiftbookColors.TextSecondary,
            )
            Spacer(Modifier.width(10.dp))
            WeekDots(done = 0, total = 3)
        }
    }
}

@Composable
private fun ExerciseRow(row: WorkoutRow) {
    // The start inset puts the name on the keyline; the end inset plus the target's own 10 dp
    // puts the target text on it too.
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 68.dp)
            .padding(start = Dimens.Inset, end = Dimens.Inset - 10.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = row.name,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                MuscleDot(row.group)
                Spacer(Modifier.width(6.dp))
                Text(
                    text = row.muscles,
                    style = MaterialTheme.typography.bodyMedium,
                    color = LiftbookColors.TextSecondary,
                    maxLines = 1,
                )
            }
        }
        Text(
            text = row.target,
            style = MaterialTheme.typography.labelLarge,
            color = LiftbookColors.TextSecondary,
            modifier = Modifier.padding(horizontal = 10.dp),
        )
    }
}

@Composable
private fun WeekDots(done: Int, total: Int) {
    val description = stringResource(R.string.week_dots, done + 1, total, done)
    val filled = LiftbookColors.Mark
    val empty = LiftbookColors.TextTertiary
    Canvas(
        Modifier
            .size(width = (total * 6 + (total - 1) * 4).dp, height = 6.dp)
            .semantics { contentDescription = description },
    ) {
        val r = size.height / 2
        val step = size.height + 4.dp.toPx()
        repeat(total) { i ->
            val c = androidx.compose.ui.geometry.Offset(r + i * step, r)
            if (i < done) drawCircle(filled, r, c) else drawCircle(empty, r - 0.6.dp.toPx(), c, style = Stroke(1.2.dp.toPx()))
        }
    }
}
