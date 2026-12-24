package app.liftbook.ui.exercises

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.liftbook.LiftbookApp
import app.liftbook.R
import app.liftbook.data.model.MuscleGroup
import app.liftbook.ui.components.DragItem
import app.liftbook.ui.components.EquipmentIcon
import app.liftbook.ui.components.ExerciseDrag
import app.liftbook.ui.components.GlassHeader
import app.liftbook.ui.components.LiftbookIcons
import app.liftbook.ui.components.LocalBackdrop
import app.liftbook.ui.components.LocalExerciseDrag
import app.liftbook.ui.components.MuscleDot
import app.liftbook.ui.components.backdropSource
import app.liftbook.ui.components.rememberPrefetchingListState
import app.liftbook.ui.components.screenContentPadding
import app.liftbook.ui.components.typingField
import app.liftbook.ui.groupName
import app.liftbook.ui.theme.Dimens
import app.liftbook.ui.theme.LiftbookColors

@Composable
fun ExercisesScreen(onExercise: (Long) -> Unit) {
    val app = LocalContext.current.applicationContext as LiftbookApp
    val vm = viewModel { ExercisesViewModel(app.container.programRepository) }
    val state by vm.state.collectAsStateWithLifecycle()
    val backdrop = LocalBackdrop.current
    val drag = LocalExerciseDrag.current
    val query = rememberTextFieldState()
    var group by rememberSaveable { mutableStateOf<MuscleGroup?>(null) }
    val q = query.text.toString().trim()
    fun List<LibraryItem>.visible() = filter { (group == null || it.group == group) && (q.isEmpty() || it.name.contains(q, ignoreCase = true)) }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            state = rememberPrefetchingListState(),
            modifier = Modifier
                .fillMaxSize()
                .backdropSource(backdrop)
                .testTag("exercise_list"),
            contentPadding = screenContentPadding(),
        ) {
            item(key = "search", contentType = 2) { SearchField(query) }
            item(key = "groups", contentType = 3) { GroupChips(group) { group = if (group == it) null else it } }
            val inProgram = state.inProgram.visible()
            val library = state.library.visible()
            section(R.string.exercises_in_program, inProgram, onExercise, drag)
            section(R.string.exercises_library, library, onExercise, drag)
            if (q.isNotEmpty() && inProgram.isEmpty() && library.isEmpty()) item(key = "none") { NoExercisesFound() }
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

@Composable
internal fun NoExercisesFound() {
    Text(
        text = stringResource(R.string.no_exercises_found),
        style = MaterialTheme.typography.bodyMedium,
        color = LiftbookColors.TextSecondary,
        modifier = Modifier.padding(horizontal = Dimens.Inset, vertical = 16.dp),
    )
}

private fun LazyListScope.section(title: Int, items: List<LibraryItem>, onExercise: (Long) -> Unit, drag: ExerciseDrag) {
    if (items.isEmpty()) return
    item(key = "h$title", contentType = 1) {
        Text(
            text = stringResource(title),
            style = MaterialTheme.typography.labelMedium,
            color = LiftbookColors.TextSecondary,
            modifier = Modifier.padding(start = Dimens.Inset, end = Dimens.Inset, top = 12.dp, bottom = 4.dp),
        )
    }
    items(items, key = { it.id }, contentType = { 0 }) { item ->
        LibraryRowItem(
            item = item,
            onClick = { onExercise(item.id) },
            onCarry = { drag.start(DragItem(item.id, item.name, item.muscles, item.group, item.equipment)) },
        )
    }
}

@Composable
private fun LibraryRowItem(item: LibraryItem, onClick: () -> Unit, onCarry: () -> Unit) {
    val haptics = LocalHapticFeedback.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 68.dp)
            .clip(RoundedCornerShape(16.dp))
            .combinedClickable(
                role = Role.Button,
                onLongClickLabel = stringResource(R.string.carry_to_workout),
                onLongClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onCarry()
                },
                onClick = onClick,
            )
            .then(if (item.rating < 0) Modifier.alpha(0.5f) else Modifier)
            .padding(horizontal = Dimens.Inset, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        EquipmentIcon(item.equipment)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(item.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically) {
                MuscleDot(item.group)
                Spacer(Modifier.width(6.dp))
                Text(item.muscles, style = MaterialTheme.typography.bodyMedium, color = LiftbookColors.TextSecondary, maxLines = 1)
            }
        }
        item.days?.let {
            Text(it, style = MaterialTheme.typography.labelLarge, color = LiftbookColors.TextSecondary, maxLines = 1)
        }
    }
}

@Composable
private fun SearchField(state: TextFieldState) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(LiftbookColors.Surface1)
            .padding(horizontal = Dimens.Inset),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(LiftbookIcons.Search, contentDescription = null, tint = LiftbookColors.TextTertiary, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (state.text.isEmpty()) {
                Text(stringResource(R.string.search), style = MaterialTheme.typography.bodyLarge, color = LiftbookColors.TextTertiary)
            }
            BasicTextField(
                state = state,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = LiftbookColors.Text),
                cursorBrush = SolidColor(LiftbookColors.Text),
                lineLimits = TextFieldLineLimits.SingleLine,
                modifier = Modifier.typingField().fillMaxWidth().testTag("exercise_search"),
            )
        }
    }
}

@Composable
private fun GroupChips(selected: MuscleGroup?, onSelect: (MuscleGroup) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            // Out to the screen edges, so a cut-off chip reads as more to scroll to.
            .layout { measurable, constraints ->
                val gutter = Dimens.Gutter.roundToPx()
                val row = measurable.measure(constraints.copy(minWidth = constraints.maxWidth + 2 * gutter, maxWidth = constraints.maxWidth + 2 * gutter))
                layout(constraints.maxWidth, row.height) { row.place(-gutter, 0) }
            }
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = Dimens.Gutter),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        for (g in MuscleGroup.entries) {
            val active = g == selected
            Row(
                Modifier
                    .height(36.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (active) LiftbookColors.Tonal else LiftbookColors.Surface1)
                    .clickable(role = Role.RadioButton) { onSelect(g) }
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MuscleDot(g)
                Spacer(Modifier.width(6.dp))
                Text(groupName(g), style = MaterialTheme.typography.labelLarge, color = if (active) LiftbookColors.Text else LiftbookColors.TextSecondary)
            }
        }
    }
}
