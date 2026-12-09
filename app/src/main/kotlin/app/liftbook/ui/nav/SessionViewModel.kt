package app.liftbook.ui.nav

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.liftbook.data.SessionRepository
import app.liftbook.data.WorkoutRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate

class SessionViewModel(
    private val sessions: SessionRepository,
    private val workouts: WorkoutRepository,
) : ViewModel() {
    val running: StateFlow<Boolean> =
        sessions.running.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    init {
        // Auto-stop needs no background work: it is checked whenever the app is open.
        viewModelScope.launch {
            while (true) {
                sessions.closeStale(Instant.now())
                delay(60_000)
            }
        }
    }

    fun toggle() {
        viewModelScope.launch { sessions.toggle(Instant.now()) { workouts.todayWorkoutId(LocalDate.now()) } }
    }
}
