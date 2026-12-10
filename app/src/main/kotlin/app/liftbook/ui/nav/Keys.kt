package app.liftbook.ui.nav

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable
data object WorkoutKey : NavKey

@Serializable
data object StatsKey : NavKey

@Serializable
data object ExercisesKey : NavKey

@Serializable
data object SettingsKey : NavKey

@Serializable
data object ProgramsKey : NavKey

@Serializable
data class ExerciseKey(val id: Long) : NavKey
