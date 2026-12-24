package app.liftbook.ui.programs

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.liftbook.LiftbookApp
import app.liftbook.R
import app.liftbook.data.ProgramSummary
import app.liftbook.data.db.DaySummary
import app.liftbook.ui.components.GlassHeader
import app.liftbook.ui.components.HeaderIconButton
import app.liftbook.ui.components.LiftbookIcons
import app.liftbook.ui.components.LiftbookSnackbarHost
import app.liftbook.ui.components.LocalBackdrop
import app.liftbook.ui.components.backdropSource
import app.liftbook.ui.components.screenContentPadding
import app.liftbook.ui.theme.Dimens
import app.liftbook.ui.theme.LiftbookColors
import app.liftbook.ui.workout.SwipeToRemove
import kotlinx.coroutines.launch

@Composable
internal fun programsViewModel(): ProgramsViewModel {
    val app = LocalContext.current.applicationContext as LiftbookApp
    return viewModel { ProgramsViewModel(app.container.programRepository) }
}

private sealed interface NameRequest {
    data object NewProgram : NameRequest
    data class Program(val program: ProgramSummary) : NameRequest
    data class Day(val day: DaySummary) : NameRequest
}

/** Every program with its days: switch, rename, copy and delete; days are added, renamed and swiped away. */
@Composable
fun ProgramsScreen(onOverlayChange: (Boolean) -> Unit, onBack: () -> Unit) {
    val vm = programsViewModel()
    val programs by vm.programs.collectAsStateWithLifecycle()
    val backdrop = LocalBackdrop.current
    var request by remember { mutableStateOf<NameRequest?>(null) }
    val snackbar = remember { SnackbarHostState() }
    val deletedText = stringResource(R.string.deleted)
    val undoText = stringResource(R.string.undo)
    LaunchedEffect(vm) {
        vm.undo.collect { event ->
            snackbar.currentSnackbarData?.dismiss()
            launch {
                val result = snackbar.showSnackbar(deletedText.format(event.name), undoText, duration = SnackbarDuration.Short)
                if (result == SnackbarResult.ActionPerformed) vm.undo(event)
            }
        }
    }
    val dayName = stringResource(R.string.day_name)
    // The nav bar draws above this screen and would cover a sheet's buttons.
    LaunchedEffect(request != null) { onOverlayChange(request != null) }
    DisposableEffect(Unit) { onDispose { onOverlayChange(false) } }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().backdropSource(backdrop),
            contentPadding = screenContentPadding(),
            verticalArrangement = Arrangement.spacedBy(Dimens.Gutter),
        ) {
            items(programs, key = { it.id }) { program ->
                ProgramCard(
                    program = program,
                    onActivate = { vm.activate(program.id) },
                    onRename = { request = NameRequest.Program(program) },
                    onDuplicate = { vm.create(program.name, program.id, dayName.format(dayLetter(0))) },
                    onDelete = { vm.delete(program.id, program.name) },
                    onRenameDay = { request = NameRequest.Day(it) },
                    onDeleteDay = { vm.deleteDay(it.id, it.name) },
                    onAddDay = { vm.addDay(program.id, { i -> dayName.format(dayLetter(i)) }) },
                )
            }
            item(key = "new") {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .clip(RoundedCornerShape(Dimens.CardRadius))
                        .clickable(role = Role.Button) { request = NameRequest.NewProgram }
                        .padding(horizontal = Dimens.Inset),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(stringResource(R.string.new_program), style = MaterialTheme.typography.bodyLarge, color = LiftbookColors.TextSecondary)
                }
            }
        }
        GlassHeader(backdrop, startPadding = 8.dp) {
            HeaderIconButton(LiftbookIcons.Back, stringResource(R.string.back), LiftbookColors.Text, onBack)
            Text(stringResource(R.string.programs), style = MaterialTheme.typography.bodyMedium, color = LiftbookColors.TextSecondary)
        }
        LiftbookSnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }

    when (val r = request) {
        NameRequest.NewProgram -> NewProgramSheet(vm, programs, onDone = { request = null })
        is NameRequest.Program -> NameSheet(
            title = stringResource(R.string.rename_program),
            initial = r.program.name,
            confirm = stringResource(R.string.save),
            onConfirm = { vm.rename(r.program.id, it); request = null },
            onDismiss = { request = null },
        )
        is NameRequest.Day -> NameSheet(
            title = stringResource(R.string.rename_day),
            initial = r.day.name,
            confirm = stringResource(R.string.save),
            onConfirm = { vm.renameDay(r.day.id, it); request = null },
            onDismiss = { request = null },
        )
        null -> Unit
    }
}

/** Starts empty, or as a copy of the active program; either way the new one becomes active. */
@Composable
internal fun NewProgramSheet(vm: ProgramsViewModel, programs: List<ProgramSummary>, onDone: () -> Unit, onCreated: () -> Unit = {}) {
    val active = programs.firstOrNull { it.active }
    val firstDay = stringResource(R.string.day_name, dayLetter(0))
    NameSheet(
        title = stringResource(R.string.new_program),
        initial = stringResource(R.string.program_default, programs.size + 1),
        confirm = stringResource(R.string.start_empty),
        onConfirm = { vm.create(it, null, firstDay, onCreated); onDone() },
        onDismiss = onDone,
        secondary = active?.let { p -> stringResource(R.string.copy_program, p.name) to { name: String -> vm.create(name, p.id, firstDay, onCreated); onDone() } },
    )
}

@Composable
private fun ProgramCard(
    program: ProgramSummary,
    onActivate: () -> Unit,
    onRename: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    onRenameDay: (DaySummary) -> Unit,
    onDeleteDay: (DaySummary) -> Unit,
    onAddDay: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Dimens.CardRadius))
            .background(if (program.active) LiftbookColors.Surface1 else LiftbookColors.Background)
            .padding(vertical = 4.dp),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clickable(enabled = !program.active, role = Role.Button, onClickLabel = stringResource(R.string.use_program), onClick = onActivate)
                .padding(start = Dimens.Inset),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                program.name,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (program.active) {
                Text(stringResource(R.string.active_program), style = MaterialTheme.typography.bodyMedium, color = LiftbookColors.TextSecondary)
            }
            Box {
                var menu by remember { mutableStateOf(false) }
                HeaderIconButton(LiftbookIcons.More, stringResource(R.string.more_options), LiftbookColors.TextSecondary) { menu = true }
                DropdownMenu(
                    expanded = menu,
                    onDismissRequest = { menu = false },
                    shape = RoundedCornerShape(Dimens.CardRadius),
                    containerColor = LiftbookColors.Surface3,
                ) {
                    if (!program.active) MenuItem(R.string.use_program) { menu = false; onActivate() }
                    MenuItem(R.string.rename) { menu = false; onRename() }
                    MenuItem(R.string.duplicate) { menu = false; onDuplicate() }
                    // The active program always stays, so there is a plan to show.
                    if (!program.active) MenuItem(R.string.delete) { menu = false; onDelete() }
                }
            }
        }
        for (day in program.days) {
            key(day.id) {
                SwipeToRemove({ onDeleteDay(day) }) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .background(if (program.active) LiftbookColors.Surface1 else LiftbookColors.Background)
                            .heightIn(min = 52.dp)
                            .clickable(role = Role.Button, onClickLabel = stringResource(R.string.rename_day)) { onRenameDay(day) }
                            .padding(horizontal = Dimens.Inset),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(day.name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                        Text(
                            pluralStringResource(R.plurals.exercise_count, day.exercises, day.exercises),
                            style = MaterialTheme.typography.bodyMedium,
                            color = LiftbookColors.TextSecondary,
                        )
                    }
                }
            }
        }
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .clickable(role = Role.Button, onClick = onAddDay)
                .padding(horizontal = Dimens.Inset),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(R.string.add_day), style = MaterialTheme.typography.bodyLarge, color = LiftbookColors.TextSecondary)
        }
    }
}

@Composable
private fun MenuItem(label: Int, onClick: () -> Unit) {
    DropdownMenuItem(text = { Text(stringResource(label)) }, onClick = onClick)
}
