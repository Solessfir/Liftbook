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
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

@Immutable
data class LibraryItem(
    val id: Long,
    val name: String,
    val muscles: String,
    val group: MuscleGroup,
    val rating: Int,
    val equipment: Equipment,
    /** The program days using it, shortened ("A · C"); null outside the program. */
    val days: String? = null,
)

@Immutable
data class ExercisesUiState(
    val inProgram: List<LibraryItem> = emptyList(),
    val library: List<LibraryItem> = emptyList(),
)

class ExercisesViewModel(repository: ProgramRepository) : ViewModel() {
    val state: StateFlow<ExercisesUiState> = combine(repository.library(), repository.exerciseDays()) { rows, days ->
        val labels = dayLabels(days.distinctBy { it.position }.map { it.day })
        val byExercise = days.groupBy({ it.exerciseId }, { labels.getValue(it.day) })
        val items = rows.map {
            LibraryItem(
                it.id, it.name, it.primaryMuscles.displayText(), it.primaryMuscles.first().group, it.rating, it.equipment,
                days = byExercise[it.id]?.distinct()?.joinToString(" · "),
            ) to it.inProgram
        }
        ExercisesUiState(
            inProgram = items.filter { it.second }.map { it.first },
            // Disliked exercises sink to the bottom.
            library = items.filterNot { it.second }.map { it.first }.sortedBy { if (it.rating < 0) 1 else 0 },
        )
    }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ExercisesUiState())
}

/** Day names without the words they all share: "Workout A", "Workout B" become "A", "B". */
internal fun dayLabels(names: List<String>): Map<String, String> {
    val words = names.map { it.split(' ') }
    var shared = 0
    while (words.isNotEmpty() && words.all { it.size > shared + 1 && it[shared] == words[0][shared] }) shared++
    return names.zip(words).associate { (name, w) -> name to w.drop(shared).joinToString(" ") }
}
