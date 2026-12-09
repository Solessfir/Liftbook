package app.liftbook.ui.transfer

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.liftbook.LiftbookApp
import app.liftbook.R
import app.liftbook.data.ImportPreview
import app.liftbook.data.markdown.ProgramChange
import app.liftbook.ui.nav.NavBarHeight
import app.liftbook.ui.nav.NavBarMargin
import app.liftbook.ui.theme.Dimens
import app.liftbook.ui.theme.LiftbookColors
import app.liftbook.data.model.MuscleGroup
import app.liftbook.ui.workout.BottomSheetOverlay
import app.liftbook.ui.workout.Segmented
import app.liftbook.ui.workout.SheetButton
import app.liftbook.ui.workout.SheetCaption
import app.liftbook.ui.workout.SheetTitle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.format.DateTimeFormatter

private val PreviewDate = DateTimeFormatter.ofPattern("EEE, MMM d, yyyy")

/** Export, import, the AI round-trip and the backup folder, layered over the whole app. */
class TransferHostState(val vm: TransferViewModel, val openBackup: () -> Unit) {
    fun onMenu(action: MenuAction) = if (action == MenuAction.Backup) openBackup() else vm.open(action)
}

@Composable
fun rememberTransferHost(): Pair<TransferHostState, @Composable () -> Unit> {
    val app = LocalContext.current.applicationContext as LiftbookApp
    val context = LocalContext.current
    val c = app.container
    val vm = viewModel { TransferViewModel(c.transferRepository, c.backup, c.settings, c.incomingText) }
    val pickFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
            )
            vm.setBackupFolder(uri.toString())
        }
    }
    val state = remember(vm) { TransferHostState(vm) { pickFolder.launch(null) } }
    return state to { TransferHost(vm) }
}

@Composable
private fun TransferHost(vm: TransferViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val overlay by vm.overlay.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }

    var pendingSave by remember { mutableStateOf<String?>(null) }
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/markdown")) { uri ->
        val text = pendingSave
        pendingSave = null
        if (uri != null && text != null) scope.launch {
            withContext(Dispatchers.IO) { context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(text.toByteArray()) } }
            vm.notify(TransferMessage.Saved)
        }
    }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val text = withContext(Dispatchers.IO) { readText(context, uri) }
            if (text != null) vm.preview(text)
        }
    }

    val importedText = stringResource(R.string.imported)
    val undoText = stringResource(R.string.undo)
    val backupDone = stringResource(R.string.backup_done)
    val backupFailed = stringResource(R.string.backup_failed)
    val savedText = stringResource(R.string.saved)
    val copiedText = stringResource(R.string.copied)
    LaunchedEffect(vm) {
        vm.messages.collect { m ->
            snackbar.currentSnackbarData?.dismiss()
            launch {
                when (m) {
                    is TransferMessage.Imported -> {
                        val r = snackbar.showSnackbar(importedText, actionLabel = undoText, duration = SnackbarDuration.Long)
                        if (r == SnackbarResult.ActionPerformed) vm.undo(m.undo)
                    }
                    is TransferMessage.Backup -> snackbar.showSnackbar(if (m.ok) backupDone else backupFailed)
                    TransferMessage.Saved -> snackbar.showSnackbar(savedText)
                    TransferMessage.Copied -> snackbar.showSnackbar(copiedText)
                }
            }
        }
    }

    when (val o = overlay) {
        null -> Unit
        TransferOverlay.Export -> ExportSheet(
            vm = vm,
            onShare = { kind -> scope.launch { share(context, vm.exportText(kind)) } },
            onSave = { kind ->
                scope.launch {
                    pendingSave = vm.exportText(kind)
                    save.launch(vm.fileName(kind))
                }
            },
        )
        is TransferOverlay.Ai -> AiSheet(
            text = o.text,
            onDismiss = vm::close,
            onCopy = {
                copy(context, o.text)
                vm.close()
                vm.notify(TransferMessage.Copied)
            },
            onShare = {
                vm.close()
                share(context, o.text)
            },
        )
        TransferOverlay.Import -> BottomSheetOverlay(onDismiss = vm::close) {
            SheetTitle(stringResource(R.string.import_title))
            SheetButton(stringResource(R.string.import_clipboard), primary = true) {
                val text = clipboardText(context)
                if (text.isNullOrBlank()) vm.preview("") else vm.preview(text)
            }
            Spacer(Modifier.height(8.dp))
            SheetButton(stringResource(R.string.import_file), primary = false) {
                open.launch(arrayOf("text/*", "application/octet-stream"))
            }
        }
        is TransferOverlay.Preview -> PreviewScreen(o.preview, onCancel = vm::close, onApply = { vm.apply(o.preview) })
        is TransferOverlay.Failed -> BottomSheetOverlay(onDismiss = vm::close) {
            SheetTitle(stringResource(R.string.import_failed))
            Text(
                o.message,
                style = MaterialTheme.typography.bodyLarge,
                color = LiftbookColors.TextSecondary,
                modifier = Modifier.padding(horizontal = Dimens.Inset).padding(bottom = 16.dp),
            )
            SheetButton(stringResource(R.string.ok), primary = true, onClick = vm::close)
        }
    }

    Box(Modifier.fillMaxSize()) {
        SnackbarHost(
            snackbar,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(bottom = NavBarHeight + NavBarMargin * 2),
        ) { data ->
            Snackbar(
                data,
                shape = RoundedCornerShape(Dimens.CardRadius),
                containerColor = LiftbookColors.Surface3,
                contentColor = LiftbookColors.Text,
                actionColor = LiftbookColors.Text,
            )
        }
    }
}

@Composable
private fun ExportSheet(vm: TransferViewModel, onShare: (ExportKind) -> Unit, onSave: (ExportKind) -> Unit) {
    var kind by rememberSaveable { mutableStateOf(ExportKind.Program) }
    BottomSheetOverlay(onDismiss = vm::close) {
        SheetTitle(stringResource(R.string.export_title))
        Segmented(
            options = ExportKind.entries,
            selected = kind,
            label = {
                stringResource(
                    when (it) {
                        ExportKind.Program -> R.string.export_program
                        ExportKind.Week -> R.string.export_week
                        ExportKind.History -> R.string.export_history
                    }
                )
            },
            onSelect = { kind = it },
        )
        Spacer(Modifier.height(16.dp))
        SheetButton(stringResource(R.string.share), primary = true) { onShare(kind) }
        Spacer(Modifier.height(8.dp))
        SheetButton(stringResource(R.string.save_file), primary = false) { onSave(kind) }
    }
}

@Composable
private fun AiSheet(text: String, onDismiss: () -> Unit, onCopy: () -> Unit, onShare: () -> Unit) {
    BottomSheetOverlay(onDismiss = onDismiss) {
        SheetTitle(stringResource(R.string.ai_title))
        Text(
            stringResource(R.string.ai_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = LiftbookColors.TextSecondary,
            modifier = Modifier.padding(horizontal = Dimens.Inset),
        )
        SheetCaption(stringResource(R.string.ai_size, text.lines().size, "%.1f".format(text.length / 1024f)))
        Text(
            text.lines().take(12).joinToString("\n"),
            style = MaterialTheme.typography.bodySmall,
            color = LiftbookColors.TextTertiary,
            maxLines = 12,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(Dimens.CardRadius - 8.dp))
                .background(LiftbookColors.Background)
                .padding(Dimens.Inset),
        )
        Spacer(Modifier.height(16.dp))
        SheetButton(stringResource(R.string.share), primary = true, onClick = onShare)
        Spacer(Modifier.height(8.dp))
        SheetButton(stringResource(R.string.copy), primary = false, onClick = onCopy)
    }
}

@Composable
private fun PreviewScreen(preview: ImportPreview, onCancel: () -> Unit, onApply: () -> Unit) {
    BackHandler(onBack = onCancel)
    val errorColor = LiftbookColors.muscle(MuscleGroup.Chest)
    Column(
        Modifier
            .fillMaxSize()
            .background(LiftbookColors.Background)
            .clickable(enabled = false) {}
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars),
    ) {
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Dimens.Keyline, vertical = 16.dp),
        ) {
            Text(stringResource(R.string.import_title), style = MaterialTheme.typography.titleLarge)
            if (preview.errors.isNotEmpty()) {
                Section(stringResource(R.string.preview_errors))
                preview.errors.forEach { Line(it, color = errorColor) }
            }
            preview.programName?.let {
                Section(stringResource(R.string.preview_program))
                Line(stringResource(R.string.preview_rename, it))
            }
            if (preview.changes.isNotEmpty()) {
                if (preview.programName == null) Section(stringResource(R.string.preview_program))
                for (c in preview.changes) {
                    Line(
                        when (c) {
                            is ProgramChange.Added -> stringResource(R.string.preview_added, c.name, c.scheme)
                            is ProgramChange.Removed -> stringResource(R.string.preview_removed, c.name)
                            is ProgramChange.Changed -> stringResource(R.string.preview_changed, c.name, c.from, c.to)
                            ProgramChange.Reordered -> stringResource(R.string.preview_reordered)
                        }
                    )
                }
            }
            if (preview.newExercises.isNotEmpty()) {
                Section(stringResource(R.string.preview_new))
                for ((name, suggestion) in preview.newExercises) {
                    Line(if (suggestion != null) stringResource(R.string.preview_did_you_mean, name, suggestion) else name)
                }
            }
            if (preview.workoutsAdded.isNotEmpty() || preview.workoutsSkipped.isNotEmpty()) {
                Section(stringResource(R.string.preview_workouts))
                preview.workoutsAdded.forEach { Line(stringResource(R.string.preview_workout_added, it.format(PreviewDate))) }
                preview.workoutsSkipped.forEach {
                    Line(stringResource(R.string.preview_workout_skipped, it.format(PreviewDate)), color = LiftbookColors.TextTertiary)
                }
            }
            if (preview.focus.isNotEmpty()) {
                Section(stringResource(R.string.preview_focus))
                preview.focus.forEach {
                    Line("${it.exercise}: ${it.text}", color = if (it.known) LiftbookColors.Text else LiftbookColors.TextTertiary)
                }
            }
            if (preview.warnings.isNotEmpty()) {
                Section(stringResource(R.string.preview_warnings))
                preview.warnings.forEach { Line(it, color = LiftbookColors.TextSecondary) }
            }
            if (preview.isEmpty && preview.errors.isEmpty()) {
                Spacer(Modifier.height(16.dp))
                Line(stringResource(R.string.preview_nothing), color = LiftbookColors.TextSecondary)
            }
            if (preview.advice.isNotBlank()) {
                var open by rememberSaveable { mutableStateOf(false) }
                Section(stringResource(R.string.preview_advice))
                Text(
                    preview.advice,
                    style = MaterialTheme.typography.bodyMedium,
                    color = LiftbookColors.TextSecondary,
                    maxLines = if (open) Int.MAX_VALUE else 6,
                    modifier = Modifier.clickable { open = !open },
                )
            }
        }
        Row(
            Modifier.padding(horizontal = Dimens.Gutter, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(Modifier.weight(1f)) { SheetButton(stringResource(R.string.cancel), primary = false, onClick = onCancel) }
            Box(Modifier.weight(1f)) {
                SheetButton(
                    stringResource(R.string.apply),
                    primary = true,
                    enabled = preview.errors.isEmpty() && !preview.isEmpty,
                    onClick = onApply,
                )
            }
        }
    }
}

@Composable
private fun Section(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = LiftbookColors.TextSecondary,
        modifier = Modifier.padding(top = 20.dp, bottom = 6.dp),
    )
}

@Composable
private fun Line(text: String, color: androidx.compose.ui.graphics.Color = LiftbookColors.Text) {
    Text(text, style = MaterialTheme.typography.bodyLarge, color = color, modifier = Modifier.padding(vertical = 3.dp))
}

private fun share(context: Context, text: String) {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    context.startActivity(Intent.createChooser(send, null))
}

private fun copy(context: Context, text: String) {
    context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Liftbook", text))
}

private fun clipboardText(context: Context): String? =
    context.getSystemService(ClipboardManager::class.java).primaryClip
        ?.takeIf { it.itemCount > 0 }
        ?.getItemAt(0)
        ?.coerceToText(context)
        ?.toString()

private fun readText(context: Context, uri: Uri): String? =
    runCatching { context.contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() } }.getOrNull()
