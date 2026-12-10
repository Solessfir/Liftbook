package app.liftbook.ui

import android.content.Context
import android.content.res.Resources
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import app.liftbook.R
import app.liftbook.data.model.Muscle
import app.liftbook.data.model.MuscleGroup
import java.util.Locale

/** "Quads, glutes": first muscle capitalized, the rest lowercase, as in the original table. */
fun List<Muscle>.displayText(): String = mapIndexed { i, m ->
    val words = MuscleNames.of(m)
    if (i == 0) words else words.lowercase()
}.joinToString(", ")

/**
 * Localized muscle names for code outside composition (ViewModels build the row text). Reloaded
 * when the app language changes; without [init] (unit tests) the enum names are used.
 */
object MuscleNames {
    private var resources: Resources? = null
    private var locale: Locale? = null
    private var names: Array<String> = emptyArray()

    fun init(context: Context) {
        resources = context.applicationContext.resources
    }

    @Synchronized
    fun of(muscle: Muscle): String {
        val res = resources ?: return muscle.name
        val current = res.configuration.locales[0]
        if (current != locale) {
            names = res.getStringArray(R.array.muscles)
            locale = current
        }
        return names.getOrNull(muscle.ordinal) ?: muscle.name
    }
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
