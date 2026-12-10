package app.liftbook.ui.programs

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.liftbook.data.ProgramRepository
import app.liftbook.data.ProgramSnapshot
import app.liftbook.data.ProgramSummary
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** A delete that can be taken back from the snackbar. */
class ProgramUndo(val name: String, internal val snapshot: ProgramSnapshot)

class ProgramsViewModel(private val repository: ProgramRepository) : ViewModel() {
    val programs: StateFlow<List<ProgramSummary>> =
        repository.programs().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val undoEvents = Channel<ProgramUndo>(Channel.BUFFERED)
    val undo: Flow<ProgramUndo> = undoEvents.receiveAsFlow()

    fun activate(id: Long) = launch { repository.activate(id) }

    /** [onCreated] runs once the new program is active. */
    fun create(name: String, copyFrom: Long?, firstDay: String, onCreated: () -> Unit = {}) = launch {
        repository.create(name, copyFrom, firstDay)
        onCreated()
    }

    fun rename(id: Long, name: String) = launch { repository.rename(id, name) }

    fun renameDay(id: Long, name: String) = launch { repository.renameDay(id, name) }

    fun addDay(programId: Long, name: (Int) -> String, onAdded: (Long) -> Unit = {}) = launch {
        onAdded(repository.addDay(programId, name))
    }

    fun delete(id: Long, name: String) = launch { undoEvents.send(ProgramUndo(name, repository.delete(id))) }

    fun deleteDay(id: Long, name: String) = launch { undoEvents.send(ProgramUndo(name, repository.deleteDay(id))) }

    fun undo(event: ProgramUndo) = launch { repository.restore(event.snapshot) }

    private fun launch(block: suspend () -> Unit) {
        viewModelScope.launch { block() }
    }
}

/** "Workout A", "Workout B", ... for day [index]. */
internal fun dayLetter(index: Int): String =
    if (index < 26) ('A' + index).toString() else (index + 1).toString()
