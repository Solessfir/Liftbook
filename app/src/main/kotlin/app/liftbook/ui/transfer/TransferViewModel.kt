package app.liftbook.ui.transfer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.liftbook.data.BackupWriter
import app.liftbook.data.ImportPreview
import app.liftbook.data.ImportUndo
import app.liftbook.data.SettingsStore
import app.liftbook.data.TransferRepository
import app.liftbook.data.markdown.LiftbookMarkdown
import app.liftbook.data.markdown.MdParseException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate

enum class MenuAction { Programs, ExportAi, Import, Export, Backup, Settings }

enum class ExportKind { Program, Week, History }

sealed interface TransferOverlay {
    data object Export : TransferOverlay
    data class Ai(val text: String) : TransferOverlay
    data object Import : TransferOverlay
    data class Preview(val preview: ImportPreview) : TransferOverlay
    data class Failed(val message: String) : TransferOverlay
}

sealed interface TransferMessage {
    data class Imported(val undo: ImportUndo) : TransferMessage
    data class Backup(val ok: Boolean) : TransferMessage
    data object Saved : TransferMessage
    data object Copied : TransferMessage
}

class TransferViewModel(
    private val transfer: TransferRepository,
    private val backup: BackupWriter,
    private val settings: SettingsStore,
    incoming: MutableStateFlow<String?>,
) : ViewModel() {
    private val _overlay = MutableStateFlow<TransferOverlay?>(null)
    val overlay: StateFlow<TransferOverlay?> = _overlay.asStateFlow()

    private val _messages = Channel<TransferMessage>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    val backupFolder: StateFlow<String?> =
        settings.backupFolder.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    init {
        viewModelScope.launch {
            incoming.filterNotNull().collect { text ->
                incoming.value = null
                preview(text)
            }
        }
    }

    fun open(action: MenuAction) {
        when (action) {
            MenuAction.Export -> _overlay.value = TransferOverlay.Export
            MenuAction.Import -> _overlay.value = TransferOverlay.Import
            MenuAction.ExportAi -> viewModelScope.launch {
                _overlay.value = TransferOverlay.Ai(transfer.aiReportText(LocalDate.now()))
            }
            MenuAction.Backup, MenuAction.Settings, MenuAction.Programs -> Unit
        }
    }

    fun close() {
        _overlay.value = null
    }

    suspend fun exportText(kind: ExportKind): String = when (kind) {
        ExportKind.Program -> LiftbookMarkdown.write(transfer.programDoc())
        ExportKind.Week -> transfer.weekDoc(LocalDate.now())?.let(LiftbookMarkdown::write).orEmpty()
        ExportKind.History -> transfer.historyText()
    }

    fun fileName(kind: ExportKind): String = when (kind) {
        ExportKind.Program -> "program.md"
        ExportKind.Week -> "${TransferRepository.weekId(LocalDate.now())}.md"
        ExportKind.History -> "liftbook-history.md"
    }

    fun preview(text: String) {
        viewModelScope.launch {
            _overlay.value = try {
                TransferOverlay.Preview(transfer.preview(text))
            } catch (e: MdParseException) {
                TransferOverlay.Failed(e.message.orEmpty())
            }
        }
    }

    fun apply(preview: ImportPreview) {
        viewModelScope.launch {
            val undo = transfer.apply(preview, Instant.now())
            _overlay.value = null
            _messages.send(TransferMessage.Imported(undo))
            backup.write()
        }
    }

    fun undo(undo: ImportUndo) {
        viewModelScope.launch {
            undo.undo()
            backup.write()
        }
    }

    fun setBackupFolder(uri: String) {
        viewModelScope.launch {
            settings.setBackupFolder(uri)
            _messages.send(TransferMessage.Backup(backup.write(all = true)))
        }
    }

    fun notify(message: TransferMessage) {
        viewModelScope.launch { _messages.send(message) }
    }
}
