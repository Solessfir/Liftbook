package app.liftbook.ui

import app.liftbook.data.model.Muscle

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
