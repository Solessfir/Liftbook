package app.liftbook.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import app.liftbook.R
import app.liftbook.data.model.Muscle
import app.liftbook.data.model.MuscleGroup

/** "Quads, glutes": first muscle capitalized, the rest lowercase, as in the original table. */
fun List<Muscle>.displayText(): String = mapIndexed { i, m ->
    val words = m.displayName()
    if (i == 0) words else words.lowercase()
}.joinToString(", ")

private fun Muscle.displayName(): String = when (this) {
    Muscle.UpperBack -> "Upper back"
    Muscle.LowerBack -> "Lower back"
    Muscle.FrontDelts -> "Front delts"
    Muscle.SideDelts -> "Side delts"
    Muscle.RearDelts -> "Rear delts"
    Muscle.UpperChest -> "Upper chest"
    else -> name
}

@Composable
fun groupName(group: MuscleGroup): String = stringResource(
    when (group) {
        MuscleGroup.Legs -> R.string.group_legs
        MuscleGroup.Back -> R.string.group_back
        MuscleGroup.Shoulders -> R.string.group_shoulders
        MuscleGroup.Arms -> R.string.group_arms
        MuscleGroup.Chest -> R.string.group_chest
        MuscleGroup.Core -> R.string.group_core
    }
)
