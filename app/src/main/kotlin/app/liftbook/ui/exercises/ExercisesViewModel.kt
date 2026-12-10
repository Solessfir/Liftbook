package app.liftbook.ui.exercises

import app.liftbook.data.model.Equipment
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.liftbook.data.ProgramRepository
import app.liftbook.data.model.MuscleGroup
import app.liftbook.ui.displayText
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

@Immutable
data class LibraryItem(
    val id: Long,
    val name: String,
    val muscles: String,
    val group: MuscleGroup,
    val rating: Int,
    val equipment: Equipment,
)

@Immutable
data class ExercisesUiState(
    val inProgram: List<LibraryItem> = emptyList(),
    val library: List<LibraryItem> = emptyList(),
)

class ExercisesViewModel(repository: ProgramRepository) : ViewModel() {
    val state: StateFlow<ExercisesUiState> = repository.library()
        .map { rows ->
            val items = rows.map {
                LibraryItem(it.id, it.name, it.primaryMuscles.displayText(), it.primaryMuscles.first().group, it.rating, it.equipment) to it.inProgram
            }
            ExercisesUiState(
                inProgram = items.filter { it.second }.map { it.first },
                // Disliked exercises sink to the bottom.
                library = items.filterNot { it.second }.map { it.first }.sortedBy { if (it.rating < 0) 1 else 0 },
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ExercisesUiState())
}
