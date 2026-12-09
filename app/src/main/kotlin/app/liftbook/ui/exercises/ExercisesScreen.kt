package app.liftbook.ui.exercises

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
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

@Composable
fun ExercisesScreen() {
    val app = LocalContext.current.applicationContext as LiftbookApp
    val vm = viewModel { ExercisesViewModel(app.container.programRepository) }
    val state by vm.state.collectAsStateWithLifecycle()
    val backdrop = LocalBackdrop.current

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            state = rememberPrefetchingListState(),
            modifier = Modifier
                .fillMaxSize()
                .backdropSource(backdrop)
                .testTag("exercise_list"),
            contentPadding = screenContentPadding(),
        ) {
            section(R.string.exercises_in_program, state.inProgram)
            section(R.string.exercises_library, state.library)
        }
        GlassHeader(backdrop) {
            Text(
                text = stringResource(R.string.nav_exercises),
                style = MaterialTheme.typography.bodyMedium,
                color = LiftbookColors.TextSecondary,
            )
        }
    }
}

private fun LazyListScope.section(title: Int, items: List<LibraryItem>) {
    if (items.isEmpty()) return
    item(key = "h$title", contentType = 1) {
        Text(
            text = stringResource(title),
            style = MaterialTheme.typography.labelMedium,
            color = LiftbookColors.TextSecondary,
            modifier = Modifier.padding(start = Dimens.Inset, end = Dimens.Inset, top = 12.dp, bottom = 4.dp),
        )
    }
    items(items, key = { it.id }, contentType = { 0 }) { LibraryRowItem(it) }
}

@Composable
private fun LibraryRowItem(item: LibraryItem) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 68.dp)
            .then(if (item.rating < 0) Modifier.alpha(0.5f) else Modifier)
            .padding(horizontal = Dimens.Inset, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(item.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically) {
                MuscleDot(item.group)
                Spacer(Modifier.width(6.dp))
                Text(item.muscles, style = MaterialTheme.typography.bodyMedium, color = LiftbookColors.TextSecondary, maxLines = 1)
            }
        }
    }
}
