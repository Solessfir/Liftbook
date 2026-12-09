package app.liftbook.ui.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.liftbook.data.Stats
import app.liftbook.data.StatsRange
import app.liftbook.data.StatsRepository
import app.liftbook.data.db.BodyWeightEntity
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

class StatsViewModel(private val repository: StatsRepository) : ViewModel() {
    val range = MutableStateFlow(StatsRange.Weeks12)

    /** Null until the first computation finishes, so the screen never flashes an empty state. */
    val stats: StateFlow<Stats?> = repository.stats(range)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val lastWeight: StateFlow<BodyWeightEntity?> = repository.lastBodyWeight()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private var undo: (suspend () -> Unit)? = null
    private val saved = Channel<Unit>(Channel.CONFLATED)
    val weightSaved = saved.receiveAsFlow()

    fun saveWeight(grams: Int) {
        viewModelScope.launch {
            undo = repository.saveBodyWeight(LocalDate.now(), grams)
            saved.send(Unit)
        }
    }

    fun undoWeight() {
        val action = undo ?: return
        undo = null
        viewModelScope.launch { action() }
    }
}
