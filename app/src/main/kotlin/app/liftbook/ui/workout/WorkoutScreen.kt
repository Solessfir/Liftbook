package app.liftbook.ui.workout

import androidx.activity.compose.BackHandler
import androidx.activity.compose.ReportDrawnWhen
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.liftbook.LiftbookApp
import app.liftbook.R
import app.liftbook.data.EditScope
import app.liftbook.data.PlanEdit
import app.liftbook.data.RoundDotsUi
import app.liftbook.data.WorkoutPage
import app.liftbook.ui.components.GlassHeader
import app.liftbook.ui.components.HeaderIconButton
import app.liftbook.ui.components.LiftbookIcons
import app.liftbook.ui.components.LocalBackdrop
import app.liftbook.ui.components.LocalExerciseDrag
import app.liftbook.ui.components.MuscleDot
import app.liftbook.ui.components.backdropSource
import app.liftbook.ui.components.rememberPrefetchingListState
import app.liftbook.ui.components.screenContentPadding
import app.liftbook.ui.nav.NavBarHeight
import app.liftbook.ui.nav.NavBarMargin
import app.liftbook.ui.programs.NewProgramSheet
import app.liftbook.ui.programs.dayLetter
import app.liftbook.ui.programs.programsViewModel
import app.liftbook.ui.theme.Dimens
import app.liftbook.ui.theme.LiftbookColors
import app.liftbook.ui.transfer.MenuAction
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private val MenuItems = listOf(
    MenuAction.Programs to R.string.programs,
    MenuAction.ExportAi to R.string.menu_export_ai,
    MenuAction.Import to R.string.menu_import,
    MenuAction.Export to R.string.menu_export,
    MenuAction.Settings to R.string.settings,
)

private val headerDate = DateTimeFormatter.ofPattern("EEE, MMM d")
private val CardShape = RoundedCornerShape(Dimens.CardRadius)

/**
 * [todayRequests] increments each time the Workout tab is tapped again; the pager returns to today.
 * [onEditingChange] lets the root hide the nav bar while the program is being edited.
 */
@Composable
fun WorkoutScreen(todayRequests: Int = 0, onEditingChange: (Boolean) -> Unit = {}, onMenu: (MenuAction) -> Unit = {}) {
    val app = LocalContext.current.applicationContext as LiftbookApp
    val vm = viewModel { WorkoutViewModel(app.container.workoutRepository, app.container.transferRepository, app.container.settings.plates) }
    val state by vm.state.collectAsStateWithLifecycle()
    val pages = state.pages
    if (!state.loaded || pages.isEmpty()) {
        Box(Modifier.fillMaxSize().backdropSource(LocalBackdrop.current))
        return
    }

    // Cold start counts as done only when today's exercises are on screen.
    val today by vm.page(pages[state.todayIndex]).collectAsStateWithLifecycle()
    ReportDrawnWhen { today != null }

    // One page past the last day adds days and programs.
    val pagerState = rememberPagerState(initialPage = state.todayIndex) { pages.size + 1 }
    val scope = rememberCoroutineScope()
    // Read when pressed: today's page moves once its workout is stored, and the header's gesture
    // handler outlives recompositions.
    val todayIndex by rememberUpdatedState(state.todayIndex)
    val toToday: () -> Unit = { scope.launch { pagerState.animateScrollToPage(todayIndex) } }
    LaunchedEffect(todayRequests) { if (todayRequests > 0) pagerState.animateScrollToPage(state.todayIndex) }
    // A day just added, or a program just made, opens on its own plan once the pages include it.
    var goTo by remember { mutableStateOf<GoTo?>(null) }
    LaunchedEffect(goTo, pages) {
        val index = when (val g = goTo) {
            is GoTo.Day -> pages.indexOfFirst { it is WorkoutPage.Planned && it.dayId == g.id }
            GoTo.Today -> state.todayIndex
            null -> -1
        }
        if (index >= 0) {
            goTo = null
            // Outside this effect: the pages often update again and would cancel the scroll.
            scope.launch { pagerState.animateScrollToPage(index) }
        }
    }

    var editing by rememberSaveable { mutableStateOf(false) }
    var overlay by remember { mutableStateOf<EditOverlay?>(null) }
    var infoKey by remember { mutableStateOf<String?>(null) }
    // The nav bar steps aside for edit mode and for the info sheet, which covers its spot.
    LaunchedEffect(editing, infoKey, overlay) { onEditingChange(editing || infoKey != null || overlay != null) }
    // A carried exercise drops into the plain list.
    val carrying = LocalExerciseDrag.current.item != null
    LaunchedEffect(carrying) {
        if (carrying) {
            editing = false
            overlay = null
            infoKey = null
        }
    }
    BackHandler(enabled = editing && overlay == null) { editing = false }

    val snackbar = remember { SnackbarHostState() }
    val loggedText = stringResource(R.string.logged)
    val removedText = stringResource(R.string.set_removed)
    val exerciseRemovedText = stringResource(R.string.exercise_removed)
    val skippedText = stringResource(R.string.exercise_skipped)
    val swappedText = stringResource(R.string.swapped)
    val addedText = stringResource(R.string.exercise_added)
    val focusDismissedText = stringResource(R.string.focus_dismissed)
    val undoText = stringResource(R.string.undo)
    LaunchedEffect(vm) {
        vm.undo.collect { event ->
            snackbar.currentSnackbarData?.dismiss()
            launch {
                val text = when (event.kind) {
                    UndoEvent.Kind.Logged -> loggedText
                    UndoEvent.Kind.SetRemoved -> removedText
                    UndoEvent.Kind.Removed -> exerciseRemovedText
                    UndoEvent.Kind.Skipped -> skippedText
                    UndoEvent.Kind.Swapped -> swappedText
                    UndoEvent.Kind.Added -> addedText
                    UndoEvent.Kind.FocusDismissed -> focusDismissedText
                }.format(event.exerciseName)
                val result = snackbar.showSnackbar(text, actionLabel = undoText, duration = SnackbarDuration.Short)
                if (result == SnackbarResult.ActionPerformed) vm.undo(event)
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        HorizontalPager(
            state = pagerState,
            key = { pages.getOrNull(it)?.pagerKey ?: "end" },
            // Composing a whole page takes about two frames. Neighbours are kept composed, and a
            // page that enters mid-swipe stays an empty shell until the pager is at rest, so the
            // expensive frame never lands inside an animation.
            beyondViewportPageCount = 1,
            // Pages change only from the header, so swipes on the list are free for values and sets.
            userScrollEnabled = false,
            // Recorded as a whole: pages kept composed off screen would otherwise overwrite the backdrop.
            modifier = Modifier.fillMaxSize().backdropSource(LocalBackdrop.current),
        ) { index ->
            var ready by remember { mutableStateOf(index == pagerState.currentPage) }
            if (index == pages.size) {
                ProgramEndPage(onDay = { goTo = GoTo.Day(it) }, onProgram = { goTo = GoTo.Today }, onPrograms = { onMenu(MenuAction.Programs) })
            } else if (editing && index == pagerState.currentPage) {
                EditPageContent(vm, pages[index]) { overlay = it }
            } else if (ready) {
                WorkoutPageContent(vm, pages[index], current = index == pagerState.currentPage, pagerMoving = { pagerState.isScrollInProgress }, onInfo = { infoKey = it })
            } else {
                LaunchedEffect(Unit) {
                    snapshotFlow { pagerState.isScrollInProgress }.first { !it }
                    ready = true
                }
            }
        }

        val current = pages[pagerState.currentPage.coerceIn(pages.indices)]
        val atEnd = pagerState.currentPage == pages.size
        GlassHeader(
            backdrop = LocalBackdrop.current,
            endPadding = Dimens.Gutter,
            modifier = Modifier
                .testTag("workout_header")
                .pointerInput(pages.size) { detectTapGestures(onLongPress = { toToday() }) }
                .scrollable(
                    state = pagerState,
                    orientation = Orientation.Horizontal,
                    enabled = !editing,
                    // A drag to the right goes back in time, against the pager's scroll direction.
                    reverseDirection = true,
                    flingBehavior = PagerDefaults.flingBehavior(pagerState),
                ),
        ) {
            if (editing) {
                Text(
                    text = stringResource(R.string.edit_program),
                    style = MaterialTheme.typography.bodyMedium,
                    color = LiftbookColors.Text,
                    modifier = Modifier.weight(1f),
                )
                HeaderIconButton(LiftbookIcons.Check, stringResource(R.string.done), LiftbookColors.Text) { editing = false }
                return@GlassHeader
            }
            if (atEnd) {
                Text(
                    text = stringResource(R.string.programs),
                    style = MaterialTheme.typography.bodyMedium,
                    color = LiftbookColors.TextSecondary,
                    modifier = Modifier.weight(1f),
                )
                return@GlassHeader
            }
            Text(
                text = headerDate.format(current.date),
                style = MaterialTheme.typography.bodyMedium,
                // Brighter when looking at another day than today.
                color = if (current.date == state.today) LiftbookColors.TextSecondary else LiftbookColors.Text,
            )
            Spacer(Modifier.width(2.dp))
            state.dots.getOrNull(pagerState.currentPage)?.let { dots ->
                DayDots(
                    dots = dots,
                    days = state.days,
                    // Jumps to that day: its plan when it's still open, else where it was last done.
                    onPick = { day ->
                        val index = pages.indexOfFirst { it is WorkoutPage.Planned && it.dayId == day }.takeIf { it >= 0 }
                            ?: pages.indexOfLast { it is WorkoutPage.Saved && it.dayId == day }.takeIf { it >= 0 }
                        if (index != null) scope.launch { pagerState.animateScrollToPage(index) }
                    },
                )
            }
            Spacer(Modifier.weight(1f))
            Box {
                var menu by remember { mutableStateOf(false) }
                HeaderIconButton(LiftbookIcons.More, stringResource(R.string.more_options), LiftbookColors.TextSecondary) { menu = true }
                DropdownMenu(
                    expanded = menu,
                    onDismissRequest = { menu = false },
                    shape = RoundedCornerShape(Dimens.CardRadius),
                    containerColor = LiftbookColors.Surface3,
                ) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.edit_program)) },
                        onClick = {
                            menu = false
                            editing = true
                        },
                    )
                    for ((action, label) in MenuItems) {
                        DropdownMenuItem(
                            text = { Text(stringResource(label)) },
                            onClick = {
                                menu = false
                                onMenu(action)
                            },
                        )
                    }
                }
            }
        }

        val page = current
        val shown = vm.page(page).collectAsStateWithLifecycle().value?.exercises.orEmpty()
        val indexOf = { key: String -> shown.indexOfFirst { it.key == key } }
        val canFollowing = vm.canEditFollowing(page)
        when (val o = overlay) {
            is EditOverlay.Sheet -> shown.firstOrNull { it.key == o.key }?.let { ex ->
                EditSheet(
                    exercise = ex,
                    canEditFollowing = canFollowing,
                    onSwap = { overlay = EditOverlay.Swap(o.key) },
                    onSave = { update, scope, step, bar ->
                        val i = indexOf(o.key)
                        if (i >= 0) vm.saveExercise(page, ex, update(i), scope, step, bar)
                        overlay = null
                    },
                    onDismiss = { overlay = null },
                )
            }
            is EditOverlay.Swap -> shown.firstOrNull { it.key == o.key }?.let { ex ->
                ExercisePicker(vm, ex, canFollowing, onPick = { id, name, scope ->
                    val i = indexOf(o.key)
                    if (i >= 0) vm.edit(page, PlanEdit.Swap(i, id), scope, UndoEvent.Kind.Swapped, name)
                    overlay = null
                }, onDismiss = { overlay = if (editing) EditOverlay.Sheet(o.key) else null })
            }
            EditOverlay.Add -> ExercisePicker(vm, null, canFollowing, onPick = { id, _, scope ->
                vm.edit(page, PlanEdit.Add(id), scope)
                overlay = null
            }, onDismiss = { overlay = null })
            null -> Unit
        }
        if (!editing) infoKey?.let { key ->
            shown.firstOrNull { it.key == key }?.let {
                ExerciseInfoSheet(it, onSwap = {
                    infoKey = null
                    overlay = EditOverlay.Swap(key)
                }) { infoKey = null }
            }
        }

        SnackbarHost(
            hostState = snackbar,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(bottom = if (editing) 16.dp else NavBarMargin + NavBarHeight + 8.dp, start = Dimens.Gutter, end = Dimens.Gutter),
        ) { data ->
            Snackbar(
                snackbarData = data,
                shape = RoundedCornerShape(16.dp),
                containerColor = LiftbookColors.Surface3,
                contentColor = LiftbookColors.Text,
                actionColor = LiftbookColors.Primary,
            )
        }
    }
}




@Composable
private fun WorkoutPageContent(
    vm: WorkoutViewModel,
    page: WorkoutPage,
    current: Boolean,
    pagerMoving: () -> Boolean,
    onInfo: (key: String) -> Unit,
) {
    val fresh by vm.page(page).collectAsStateWithLifecycle()
    // A planned page turns into a saved one on its first write; keep showing the old data until the new flow loads.
    val held = remember { arrayOfNulls<PageUi>(1) }
    val ui = fresh?.also { held[0] = it } ?: held[0]
    val expanded = remember(page) { vm.expanded(page) }
    var editRequest by remember { mutableStateOf<EditRequest?>(null) }
    val listState = rememberPrefetchingListState()
    val exercises = ui?.exercises.orEmpty()
    val drop = rememberDropTarget(listState, active = current, keys = remember(exercises) { exercises.map { it.key } })
    if (current) {
        val haptics = LocalHapticFeedback.current
        val drag = LocalExerciseDrag.current
        LaunchedEffect(drop.index) { if (drop.index != null) haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick) }
        DisposableEffect(drag, page, exercises.size) {
            drag.onDrop = { item ->
                val at = drop.index?.takeIf { it < exercises.size }
                vm.edit(page, PlanEdit.Add(item.exerciseId, at), vm.defaultScope(page), UndoEvent.Kind.Added, item.name)
            }
            onDispose { drag.onDrop = null }
        }
    }

    // Warming waits while anything moves under a finger: a frame spent warming then would show as a stutter.
    var touching by remember { mutableStateOf(false) }
    val warmer = remember(listState) { BodyWarmer { !touching && !listState.isScrollInProgress && !pagerMoving() } }
    CompositionLocalProvider(LocalBodyWarmer provides warmer.takeIf { current }) {
    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) touching = awaitPointerEvent(PointerEventPass.Initial).changes.any { it.pressed }
                }
            }
            .then(drop.modifier)
            .testTag("workout_list"),
        contentPadding = screenContentPadding(),
    ) {
        if (ui == null) return@LazyColumn
        if (exercises.isEmpty() && drop.index == null) {
            item(key = "empty", contentType = 2) {
                Text(
                    stringResource(R.string.empty_day),
                    style = MaterialTheme.typography.bodyLarge,
                    color = LiftbookColors.TextSecondary,
                    modifier = Modifier.padding(horizontal = Dimens.Inset, vertical = 16.dp),
                )
            }
        }
        // Asked at the start of today's workout, and kept for a week on logged workouts that missed it.
        // Picking a number answers it and it goes away.
        val today = LocalDate.now()
        val logged = exercises.any { it.doneCount > 0 }
        if (ui.feel == null && exercises.isNotEmpty() && (page.date == today || (logged && page.date.isAfter(today.minusDays(7))))) {
            item(key = "feel", contentType = 3) {
                FeelPrompt(page.date == today, Modifier.animateItem()) { vm.setFeel(page, it) }
            }
        }
        exercises.forEachIndexed { i, ex ->
            if (drop.index == i) dropGap()
            item(key = ex.key, contentType = 0) {
                val isExpanded = ex.key in expanded
                Box(Modifier.animateItem()) {
                    SwipeToRemove(
                        onRemove = { vm.edit(page, PlanEdit.Remove(i), vm.defaultScope(page), UndoEvent.Kind.Removed, ex.name) },
                        onSkip = { vm.edit(page, PlanEdit.Remove(i), EditScope.ThisWorkout, UndoEvent.Kind.Skipped, ex.name) },
                    ) {
                        ExerciseItem(
                            exercise = ex,
                            expanded = isExpanded,
                            editRequest = editRequest?.takeIf { it.exercise == ex.position },
                            onEditStarted = { editRequest = null },
                            onToggle = { if (isExpanded) expanded.remove(ex.key) else expanded.add(ex.key) },
                            onInfo = { onInfo(ex.key) },
                            onLogAll = {
                                if (ex.canLogAll) {
                                    vm.logAll(page, ex)
                                } else if (!isExpanded) {
                                    expanded.add(ex.key)
                                }
                            },
                            onValues = { set, w, r -> vm.setValues(page, ex.position, set, w, r) },
                            onDismissFocus = { ex.focus?.let { vm.dismissFocus(it, ex.name) } },
                            onCheck = { set ->
                                when {
                                    set.done || (set.weightGrams != null && set.reps != null) -> vm.toggleSet(page, ex.position, set)
                                    set.weightGrams == null -> editRequest = EditRequest(ex.position, set.index, Field.Weight)
                                    else -> editRequest = EditRequest(ex.position, set.index, Field.Reps)
                                }
                            },
                            onAdd = { set -> vm.addSet(page, ex.position, set) },
                            onRemove = { set -> vm.removeSet(page, ex.position, set, ex.name) },
                        )
                    }
                }
            }
        }
        if ((drop.index ?: -1) >= exercises.size) dropGap()
    }
    }
}

@Composable
private fun FeelPrompt(today: Boolean, modifier: Modifier, onFeel: (Int) -> Unit) {
    Column(modifier.padding(bottom = 12.dp)) {
        Text(
            text = stringResource(if (today) R.string.feel_prompt else R.string.feel_prompt_past),
            style = MaterialTheme.typography.labelMedium,
            color = LiftbookColors.TextSecondary,
            modifier = Modifier.padding(start = Dimens.Inset, top = 4.dp, bottom = 8.dp),
        )
        // Container 20 with 4 padding, so segments are 16: concentric.
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(LiftbookColors.GlassOverlay)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            for (n in 1..10) {
                Box(
                    Modifier
                        .weight(1f)
                        .height(40.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(role = Role.Button) { onFeel(n) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text("$n", style = MaterialTheme.typography.labelLarge, color = LiftbookColors.TextSecondary, textAlign = TextAlign.Center)
                }
            }
        }
    }
}

private sealed interface GoTo {
    data class Day(val id: Long) : GoTo
    data object Today : GoTo
}

/** Past the last day: add a day to the active program, start a new one, or manage them all. */
@Composable
private fun ProgramEndPage(onDay: (Long) -> Unit, onProgram: () -> Unit, onPrograms: () -> Unit) {
    val programs = programsViewModel()
    val list by programs.programs.collectAsStateWithLifecycle()
    val active = list.firstOrNull { it.active }
    var naming by remember { mutableStateOf(false) }
    val dayName = stringResource(R.string.day_name)
    Column(
        Modifier.fillMaxSize().padding(screenContentPadding()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        active?.let {
            Text(
                it.name,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(start = Dimens.Inset, top = 8.dp, bottom = 8.dp),
            )
            SheetButton(stringResource(R.string.add_day), primary = false) {
                programs.addDay(it.id, { i -> dayName.format(dayLetter(i)) }, onDay)
            }
        }
        SheetButton(stringResource(R.string.new_program), primary = false) { naming = true }
        SheetButton(stringResource(R.string.programs), primary = false, onClick = onPrograms)
    }
    if (naming) NewProgramSheet(programs, list, onDone = { naming = false }, onCreated = onProgram)
}

/** One dot per program day: full when done this round, larger for the page's own day. Tapping picks a day to go to. */
@Composable
private fun DayDots(dots: RoundDotsUi, days: List<DayUi>, onPick: ((Long) -> Unit)?) {
    val total = dots.done.size
    if (total == 0) return
    val description = stringResource(
        R.string.round_dots,
        days.getOrNull(dots.current)?.name.orEmpty(),
        dots.done.count { it },
        total,
    )
    val on = LiftbookColors.Mark
    val off = LiftbookColors.TextTertiary
    var menu by remember { mutableStateOf(false) }
    Box {
        Canvas(
            Modifier
                .clip(RoundedCornerShape(12.dp))
                .then(
                    if (onPick != null) {
                        Modifier.clickable(onClickLabel = stringResource(R.string.pick_day)) { menu = true }
                    } else {
                        Modifier
                    },
                )
                .padding(horizontal = 8.dp, vertical = 19.5.dp)
                .size(width = (total * 9 + (total - 1) * 3).dp, height = 9.dp)
                .semantics { contentDescription = description },
        ) {
            val slot = size.height
            val step = slot + 3.dp.toPx()
            val stroke = 1.2.dp.toPx()
            repeat(total) { i ->
                val c = Offset(slot / 2 + i * step, slot / 2)
                val r = if (i == dots.current) slot / 2 else 3.dp.toPx()
                if (dots.done[i]) drawCircle(on, r, c) else drawCircle(off, r - stroke / 2, c, style = Stroke(stroke))
            }
        }
        if (onPick != null) {
            DropdownMenu(
                expanded = menu,
                onDismissRequest = { menu = false },
                shape = RoundedCornerShape(Dimens.CardRadius),
                containerColor = LiftbookColors.Surface3,
            ) {
                days.forEachIndexed { i, day ->
                    DropdownMenuItem(
                        text = { Text(day.name) },
                        trailingIcon = if (dots.done[i]) {
                            { Icon(LiftbookIcons.Check, contentDescription = stringResource(R.string.done_this_round), tint = LiftbookColors.TextSecondary) }
                        } else {
                            null
                        },
                        leadingIcon = {
                            Box(Modifier.size(8.dp).clip(CircleShape).background(if (i == dots.current) on else Color.Transparent))
                        },
                        onClick = {
                            menu = false
                            onPick(day.id)
                        },
                    )
                }
            }
        }
    }
}

/** The done / open check used for sets and finished exercises: one style everywhere. */
@Composable
internal fun CheckMark(done: Boolean, modifier: Modifier = Modifier) {
    val ring = LiftbookColors.TextTertiary
    val fill = LiftbookColors.Mark
    val tick = LiftbookColors.OnPrimary
    Canvas(modifier.size(20.dp)) {
        val r = size.minDimension / 2
        if (done) {
            drawCircle(fill, r)
            val w = size.width
            val path = androidx.compose.ui.graphics.Path().apply {
                moveTo(w * 0.28f, w * 0.52f)
                lineTo(w * 0.44f, w * 0.67f)
                lineTo(w * 0.73f, w * 0.36f)
            }
            drawPath(path, tick, style = Stroke(width = 2.2.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
        } else {
            drawCircle(ring, r - 0.75.dp.toPx(), style = Stroke(1.5.dp.toPx()))
        }
    }
}

internal val ExpandedCardShape = CardShape


@Composable
internal fun MuscleLine(exercise: ExerciseUi) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        MuscleDot(exercise.group)
        Spacer(Modifier.width(6.dp))
        Text(
            text = exercise.muscles,
            style = MaterialTheme.typography.bodyMedium,
            color = LiftbookColors.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Builds rows' bodies ahead of a tap, one row per frame while the list is at rest, so expanding
 * only animates a height instead of composing and measuring every set in the tap's first frame.
 */
@Stable
internal class BodyWarmer(private val idle: () -> Boolean) {
    private val turn = Mutex()

    suspend fun await() = turn.withLock {
        snapshotFlow { idle() }.first { it }
        // Two frames: the body this caller warms composes in the first, the next caller's in the second.
        withFrameNanos {}
        withFrameNanos {}
    }
}

internal val LocalBodyWarmer = staticCompositionLocalOf<BodyWarmer?> { null }

/** Expanding body that stays composed and measured while collapsed once warmed, so opening it is cheap. */
@Composable
internal fun ExpandBody(visible: Boolean, content: @Composable () -> Unit) {
    val warmer = LocalBodyWarmer.current
    var warm by remember { mutableStateOf(false) }
    if (warmer != null) {
        LaunchedEffect(warmer) {
            delay(WarmDelayMs)
            warmer.await()
            warm = true
        }
    }
    // A page fills with every row collapsed and cold; until one is opened or warmed it costs nothing.
    var used by remember { mutableStateOf(false) }
    if (visible) used = true
    if (!used && !warm) return
    val progress = remember { Animatable(0f) }
    LaunchedEffect(visible) {
        progress.animateTo(if (visible) 1f else 0f, spring(stiffness = Spring.StiffnessMediumLow, visibilityThreshold = 0.001f))
    }
    Layout(
        content = content,
        modifier = Modifier
            .clipToBounds()
            .graphicsLayer { alpha = progress.value },
    ) { measurables, constraints ->
        val placeables = measurables.map { it.measure(constraints.copy(minHeight = 0)) }
        val width = placeables.maxOfOrNull { it.width } ?: 0
        val full = placeables.maxOfOrNull { it.height } ?: 0
        val p = progress.value
        val height = (full * p).roundToInt()
        // Revealed from the bottom up, like expandVertically's default. Unplaced, a collapsed body
        // takes no input and stays out of the accessibility tree.
        layout(width, height) { if (p > 0f) placeables.forEach { it.place(0, height - full) } }
    }
}

/** Long enough that paging through workouts never warms the pages only passed through. */
private const val WarmDelayMs = 1_000L

internal fun Modifier.headerHeight() = heightIn(min = 68.dp)

