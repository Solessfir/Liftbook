package app.liftbook.ui.nav

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animate
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.scene.Scene
import androidx.navigation3.ui.NavDisplay
import app.liftbook.LiftbookApp
import app.liftbook.ui.components.CarriedExercise
import app.liftbook.ui.components.ExerciseDrag
import app.liftbook.ui.components.LocalBackdrop
import app.liftbook.ui.components.LocalExerciseDrag
import app.liftbook.ui.components.LocalTypingField
import app.liftbook.ui.components.TypingField
import app.liftbook.ui.components.carryExercises
import app.liftbook.ui.components.endTypingOnTouchOutside
import app.liftbook.ui.components.rememberBackdrop
import app.liftbook.ui.exercises.ExerciseDetailScreen
import app.liftbook.ui.exercises.ExercisesScreen
import app.liftbook.ui.programs.ProgramsScreen
import app.liftbook.ui.settings.SettingsScreen
import app.liftbook.ui.stats.StatsScreen
import app.liftbook.ui.transfer.MenuAction
import app.liftbook.ui.transfer.rememberTransferHost
import app.liftbook.ui.workout.WorkoutScreen

private const val TabMarker = "liftbook.tab"
private val Tab = mapOf(TabMarker to true)
private val Instant = EnterTransition.None togetherWith ExitTransition.None
// Plain slides: the default predictive back shrinks and fades the screen.
private val push = slideInHorizontally { it } togetherWith slideOutHorizontally { -it / 4 }
private val pop = slideInHorizontally { -it / 4 } togetherWith slideOutHorizontally { it }

/** Tab switches from the nav bar swap screens at once; detail screens slide. */
private fun AnimatedContentTransitionScope<Scene<NavKey>>.betweenTabs(): Boolean =
    initialState.entries.lastOrNull()?.metadata?.containsKey(TabMarker) == true &&
        targetState.entries.lastOrNull()?.metadata?.containsKey(TabMarker) == true

@Composable
fun LiftbookRoot() {
    val backStack = rememberNavBackStack(WorkoutKey)
    val backdrop = rememberBackdrop()
    val density = LocalDensity.current
    val hideRange = with(density) { (NavBarHeight + 48.dp).toPx() }
    // Read only inside graphicsLayer, so hiding the bar never recomposes anything.
    val navOffset = remember { mutableFloatStateOf(0f) }
    val todayRequests = remember { mutableIntStateOf(0) }
    val navHidden = remember { mutableStateOf(false) }
    val app = LocalContext.current.applicationContext as LiftbookApp
    val session = viewModel { SessionViewModel(app.container.sessionRepository, app.container.workoutRepository) { app.container.health.sync() } }
    val sessionRunning by session.running.collectAsStateWithLifecycle()
    val sessionStart by session.startedAt.collectAsStateWithLifecycle()
    val (transfer, transferHost) = rememberTransferHost()
    val view = LocalView.current
    DisposableEffect(sessionRunning) {
        view.keepScreenOn = sessionRunning
        onDispose { view.keepScreenOn = false }
    }
    val hideOnScroll = remember(hideRange) {
        object : NestedScrollConnection {
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                // Pulling down at the top of a list shows it too: a short list never scrolls up.
                val delta = consumed.y + available.y.coerceAtLeast(0f)
                navOffset.floatValue = (navOffset.floatValue - delta).coerceIn(0f, hideRange)
                return Offset.Zero
            }

            // A scroll never leaves the bar half hidden: it settles shown or hidden.
            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                val from = navOffset.floatValue
                val to = if (from < hideRange / 2) 0f else hideRange
                if (from != to) animate(from, to) { value, _ -> navOffset.floatValue = value }
                return Velocity.Zero
            }
        }
    }

    val typing = remember { TypingField() }
    val drag = remember { ExerciseDrag() }
    CompositionLocalProvider(LocalBackdrop provides backdrop, LocalTypingField provides typing, LocalExerciseDrag provides drag) {
    Box(
        Modifier
            .fillMaxSize()
            .endTypingOnTouchOutside(typing)
            .carryExercises(drag)
            .semantics { testTagsAsResourceId = true },
    ) {
        NavDisplay(
            backStack = backStack,
            modifier = Modifier
                .fillMaxSize()
                .nestedScroll(hideOnScroll),
            onBack = { backStack.removeLastOrNull() },
            transitionSpec = { if (betweenTabs()) Instant else push },
            popTransitionSpec = { if (betweenTabs()) Instant else pop },
            predictivePopTransitionSpec = { if (betweenTabs()) Instant else pop },
            entryDecorators = listOf(
                rememberSaveableStateHolderNavEntryDecorator(),
                rememberViewModelStoreNavEntryDecorator(),
            ),
            entryProvider = entryProvider {
                entry<WorkoutKey>(metadata = Tab) { WorkoutScreen(todayRequests.intValue, { navHidden.value = it }) { action ->
                    when (action) {
                        MenuAction.Settings -> backStack.add(SettingsKey)
                        MenuAction.Programs -> backStack.add(ProgramsKey)
                        else -> transfer.onMenu(action)
                    }
                } }
                entry<StatsKey>(metadata = Tab) { StatsScreen({ backStack.add(ExerciseKey(it)) }, { navHidden.value = it }) }
                entry<ExercisesKey>(metadata = Tab) { ExercisesScreen { backStack.add(ExerciseKey(it)) } }
                entry<ProgramsKey> { ProgramsScreen({ navHidden.value = it }) { backStack.removeLastOrNull() } }
                entry<SettingsKey> { SettingsScreen({ transfer.onMenu(MenuAction.Backup) }) { backStack.removeLastOrNull() } }
                entry<ExerciseKey> { ExerciseDetailScreen(it.id) { backStack.removeLastOrNull() } }
            },
        )

        // A detail screen keeps its tab selected.
        val top = backStack.lastOrNull { it is WorkoutKey || it is StatsKey || it is ExercisesKey } ?: WorkoutKey
        val last = backStack.lastOrNull() ?: WorkoutKey
        fun open(key: NavKey) {
            navOffset.floatValue = 0f
            if (key != last) {
                // Workout is the root; other tabs sit one level above it so back returns there.
                while (backStack.size > 1) backStack.removeAt(backStack.lastIndex)
                if (key != WorkoutKey) backStack.add(key)
            }
        }
        // An exercise picked up in the library goes to the workout last looked at.
        val carrying = drag.item != null
        LaunchedEffect(carrying) { if (carrying) open(WorkoutKey) }
        FloatingNavBar(
            selected = top,
            sessionRunning = sessionRunning,
            sessionStart = sessionStart,
            onSession = session::toggle,
            onSelect = { key ->
                if (key == top && key == WorkoutKey) todayRequests.intValue++
                open(key as NavKey)
            },
            backdrop = backdrop,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(NavBarMargin)
                .fillMaxWidth()
                .graphicsLayer { translationY = if (navHidden.value) hideRange * 2 else navOffset.floatValue },
        )
        CarriedExercise(drag)
        transferHost()
    }
    }
}
