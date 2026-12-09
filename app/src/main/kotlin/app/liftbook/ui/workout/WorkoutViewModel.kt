package app.liftbook.ui.workout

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
import java.time.LocalDate
import java.time.temporal.IsoFields

@Immutable
data class WorkoutRow(
    val id: Long,
    val name: String,
    val muscles: String,
    val group: MuscleGroup,
    val target: String,
)

@Immutable
data class WorkoutUiState(
    val loaded: Boolean = false,
    val date: LocalDate = LocalDate.now(),
    val rows: List<WorkoutRow> = emptyList(),
) {
    val isoWeek: Int get() = date.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR)
}

class WorkoutViewModel(repository: ProgramRepository) : ViewModel() {
    val state: StateFlow<WorkoutUiState> = repository.activeDay()
        .map { rows ->
            WorkoutUiState(
                loaded = true,
                rows = rows.map {
                    WorkoutRow(
                        id = it.id,
                        name = it.name,
                        muscles = it.primaryMuscles.displayText(),
                        group = it.primaryMuscles.first().group,
                        target = if (it.repMin == it.repMax) "${it.setTypes.size} × ${it.repMin}" else "${it.setTypes.size} × ${it.repMin}–${it.repMax}",
                    )
                },
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), WorkoutUiState())
}
