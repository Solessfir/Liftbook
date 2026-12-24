package app.liftbook.ui.workout

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animate
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.liftbook.R
import app.liftbook.data.EditScope
import app.liftbook.data.PlanEdit
import app.liftbook.data.WorkoutPage
import app.liftbook.data.db.PickerRow
import app.liftbook.data.model.Equipment
import app.liftbook.data.model.SetType
import app.liftbook.ui.components.LocalBackdrop
import app.liftbook.ui.components.MuscleDot
import app.liftbook.ui.components.glass
import app.liftbook.ui.components.screenContentPadding
import app.liftbook.ui.components.typingField
import app.liftbook.ui.displayText
import app.liftbook.ui.exercises.NoExercisesFound
import app.liftbook.ui.theme.Dimens
import app.liftbook.ui.theme.LiftbookColors
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

/** What the edit overlays show: the sheet for one exercise, or the picker to swap or add one. */
internal sealed interface EditOverlay {
    data class Sheet(val key: String) : EditOverlay
    data class Swap(val key: String) : EditOverlay
    data object Add : EditOverlay
}

/**
 * The workout's exercises in edit mode: drag the handle (or long-press a row) to reorder, swipe a
 * row right to left to remove it, tap it to edit. Reorder, add and remove use the default scope.
 */
@Composable
internal fun EditPageContent(vm: WorkoutViewModel, page: WorkoutPage, onOverlay: (EditOverlay) -> Unit) {
    val ui by vm.page(page).collectAsStateWithLifecycle()
    val source = ui?.exercises.orEmpty()
    val list = remember(source) { source.toMutableStateList() }
    val haptics = LocalHapticFeedback.current
    var dragFrom by remember { mutableStateOf<Int?>(null) }
    var dragTo by remember { mutableIntStateOf(0) }
    val listState = rememberLazyListState()
    val reorder = rememberReorderableLazyListState(listState) { from, to ->
        val f = list.indexOfFirst { it.key == from.key }
        val t = list.indexOfFirst { it.key == to.key }
        if (f >= 0 && t >= 0) {
            if (dragFrom == null) dragFrom = f
            list.add(t, list.removeAt(f))
            dragTo = t
            haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
        }
    }
    val commitMove = {
        val from = dragFrom
        dragFrom = null
        if (from != null && from != dragTo) vm.edit(page, PlanEdit.Move(from, dragTo), vm.defaultScope(page))
    }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .testTag("edit_list"),
        contentPadding = screenContentPadding(),
    ) {
        items(list, key = { it.key }) { ex ->
            ReorderableItem(reorder, key = ex.key) { dragging ->
                val remove = {
                    val index = list.indexOfFirst { it.key == ex.key }
                    if (index >= 0) {
                        vm.edit(page, PlanEdit.Remove(index), vm.defaultScope(page), UndoEvent.Kind.Removed, ex.name)
                    }
                }
                EditRow(
                    exercise = ex,
                    dragging = dragging,
                    handle = Modifier.draggableHandle(
                        onDragStarted = { haptics.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate) },
                        onDragStopped = commitMove,
                    ),
                    rowDrag = Modifier.longPressDraggableHandle(
                        onDragStarted = { haptics.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate) },
                        onDragStopped = commitMove,
                    ),
                    onClick = { onOverlay(EditOverlay.Sheet(ex.key)) },
                    onRemove = remove,
                )
            }
        }
        item(key = "add", contentType = 1) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
                    .clip(ExpandedCardShape)
                    .clickable { onOverlay(EditOverlay.Add) }
                    .heightIn(min = 56.dp)
                    .padding(horizontal = Dimens.Inset),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.add_exercise), style = MaterialTheme.typography.titleMedium, color = LiftbookColors.TextSecondary)
            }
        }
    }
}

@Composable
private fun EditRow(
    exercise: ExerciseUi,
    dragging: Boolean,
    handle: Modifier,
    rowDrag: Modifier,
    onClick: () -> Unit,
    onRemove: () -> Unit,
) {
    SwipeToRemove(onRemove) {
        Row(
            Modifier
                .fillMaxWidth()
                .clip(ExpandedCardShape)
                .background(if (dragging) LiftbookColors.Surface2 else LiftbookColors.Background)
                .then(rowDrag)
                .clickable(onClick = onClick)
                .headerHeight()
                .padding(start = Dimens.Inset, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(exercise.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                MuscleLine(exercise)
            }
            Text(
                text = exercise.target,
                style = MaterialTheme.typography.labelLarge,
                color = LiftbookColors.TextSecondary,
            )
            val description = stringResource(R.string.reorder, exercise.name)
            Box(
                handle
                    .size(48.dp)
                    .semantics { contentDescription = description },
                contentAlignment = Alignment.Center,
            ) {
                DragGrip()
            }
        }
    }
}

/**
 * Swipe right to left past the threshold to remove; the red wash says what will happen. With
 * [onSkip], a left to right swipe skips the row this time (or brings it back) and springs back.
 */
@Composable
internal fun SwipeToRemove(
    onRemove: () -> Unit,
    onSkip: (() -> Unit)? = null,
    skipped: Boolean = false,
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    // The swipe outlives recompositions, so it must call the latest callbacks.
    val remove by rememberUpdatedState(onRemove)
    val skip by rememberUpdatedState(onSkip)
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val threshold = with(LocalDensity.current) { SwipeThreshold.toPx() }
    val fling = with(LocalDensity.current) { SwipeFlingVelocity.toPx() }
    var offset by remember { mutableFloatStateOf(0f) }
    var width by remember { mutableIntStateOf(0) }
    var settling by remember { mutableStateOf<Job?>(null) }
    var committed by remember { mutableStateOf(false) }
    val direction by remember { derivedStateOf { sign(offset) } }

    // Not SwipeToDismissBox: it commits mid-drag once the row reaches the far edge, so a skip held there toggled over and over. Here nothing happens until release.
    fun dragBy(dx: Float) {
        val next = (offset + dx).coerceIn(-width.toFloat(), if (skip != null) width.toFloat() else 0f)
        if (abs(offset) < threshold && abs(next) >= threshold) {
            haptics.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
        }
        offset = next
    }
    fun settle(released: Boolean, velocity: Float) {
        val from = offset
        // A fling commits a short swipe, and one back toward the start cancels a long one.
        val commit = when {
            !released -> false
            velocity * from < 0f && abs(velocity) >= fling -> false
            else -> abs(from) >= threshold || (from != 0f && abs(velocity) >= fling)
        }
        committed = commit
        settling = scope.launch {
            if (commit && from < 0f) {
                animate(from, -width.toFloat()) { v, _ -> offset = v }
                remove()
                // Still here means the row stayed, or an equal one took over its key.
                delay(RemovedRowReturnMs)
            } else if (commit) {
                skip?.invoke()
            }
            animate(offset, 0f) { v, _ -> offset = v }
            committed = false
        }
    }
    Box(
        Modifier
            .onSizeChanged { width = it.width }
            // Not draggable: it reports a cancelled touch as a release, which would commit the swipe.
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val tracker = VelocityTracker()
                    tracker.addPointerInputChange(down)
                    var overSlop = 0f
                    val start = awaitHorizontalTouchSlopOrCancellation(down.id) { change, over ->
                        change.consume()
                        overSlop = over
                    }
                    // A committed row is on its way out or back; catching it must not commit again.
                    if (start == null || committed) return@awaitEachGesture
                    settling?.cancel()
                    tracker.addPointerInputChange(start)
                    dragBy(overSlop)
                    var released = false
                    try {
                        released = horizontalDrag(start.id) { change ->
                            tracker.addPointerInputChange(change)
                            dragBy(change.positionChange().x)
                            change.consume()
                        }
                        // The lift's timestamp tells a held finger from a fling.
                        currentEvent.changes.firstOrNull { it.changedToUpIgnoreConsumed() }?.let(tracker::addPointerInputChange)
                    } finally {
                        settle(released, tracker.calculateVelocity().x)
                    }
                }
            },
    ) {
        // Only while swiping: rounded rows would show it at their corners.
        if (direction != 0f) {
            val skipping = direction > 0f
            Box(
                Modifier
                    .matchParentSize()
                    .clip(ExpandedCardShape)
                    .background(if (skipping) LiftbookColors.Surface1 else RemoveWash)
                    .padding(horizontal = Dimens.Inset),
                contentAlignment = if (skipping) Alignment.CenterStart else Alignment.CenterEnd,
            ) {
                val label = if (!skipping) R.string.remove_set else if (skipped) R.string.unskip else R.string.skip_exercise
                Text(stringResource(label), style = MaterialTheme.typography.labelLarge, color = LiftbookColors.Text)
            }
        }
        Box(Modifier.offset { IntOffset(offset.roundToInt(), 0) }) { content() }
    }
}

@Composable
private fun DragGrip() {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        repeat(3) { Box(Modifier.width(16.dp).height(2.dp).clip(CircleShape).background(LiftbookColors.TextTertiary)) }
    }
}

private val RemoveWash = Color(0x40AC5859)
private val SwipeFlingVelocity = 600.dp
private const val RemovedRowReturnMs = 500L

/** Tap outside, back or a swipe down closes; the panel is glass over the dimmed list. */
@Composable
internal fun BottomSheetOverlay(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    BackHandler(onBack = onDismiss)
    val dismiss = rememberUpdatedState(onDismiss)
    val scope = rememberCoroutineScope()
    var drag by remember { mutableFloatStateOf(0f) }
    var height by remember { mutableIntStateOf(0) }
    val threshold = with(LocalDensity.current) { SheetDismissDistance.toPx() }
    // The content scrolls, so the sheet takes what the scroll leaves over: pulling down past the
    // top moves the sheet, pushing back up returns it before the content scrolls again.
    val pull = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (available.y >= 0f || drag <= 0f) return Offset.Zero
                val used = maxOf(available.y, -drag)
                drag += used
                return Offset(0f, used)
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (available.y <= 0f || source != NestedScrollSource.UserInput) return Offset.Zero
                drag += available.y
                return Offset(0f, available.y)
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (drag <= 0f) return Velocity.Zero
                val close = drag > threshold || available.y > SheetDismissVelocity
                scope.launch {
                    animate(drag, if (close) height.toFloat() else 0f, available.y) { v, _ -> drag = v }
                    if (close) dismiss.value()
                }
                return available
            }
        }
    }
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color(0x59000000))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss),
        )
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .offset { IntOffset(0, drag.roundToInt()) }
                .onSizeChanged { height = it.height }
                .fillMaxWidth()
                .glass(LocalBackdrop.current, SheetShape, LiftbookColors.Glass, blur = 32.dp)
                // Swallow taps so they don't reach the scrim.
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                .nestedScroll(pull)
                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Dimens.Gutter, vertical = 16.dp),
        ) {
            Box(Modifier.align(Alignment.CenterHorizontally).size(width = 32.dp, height = 4.dp).clip(CircleShape).background(LiftbookColors.Outline))
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}

private val SheetDismissDistance = 96.dp
private const val SheetDismissVelocity = 1500f

private val SheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)

private val StepOptions = listOf(1_000, 2_500, 5_000, 10_000)
private val BarOptions = listOf(10_000, 15_000, 20_000)

/** Sets, reps, set types, swipe step, bar, note, swap and scope for one exercise. */
@Composable
internal fun EditSheet(
    exercise: ExerciseUi,
    canEditFollowing: Boolean,
    onSwap: () -> Unit,
    /** [update] builds the edit for the row's current index, which only the caller knows. */
    onSave: (update: (index: Int) -> PlanEdit.Update, scope: EditScope, incrementGrams: Int, barGrams: Int?) -> Unit,
    onDismiss: () -> Unit,
) {
    var types by remember(exercise.key) { mutableStateOf(exercise.sets.map { it.type }) }
    var repMin by remember(exercise.key) { mutableIntStateOf(exercise.repMin) }
    var repMax by remember(exercise.key) { mutableIntStateOf(exercise.repMax) }
    var step by remember(exercise.key) { mutableIntStateOf(exercise.incrementGrams) }
    var bar by remember(exercise.key) { mutableStateOf(exercise.barGrams) }
    var scope by rememberSaveable(exercise.key) { mutableStateOf(if (canEditFollowing) EditScope.Following else EditScope.ThisWorkout) }
    val note = rememberTextFieldState(exercise.note.orEmpty())

    BottomSheetOverlay(onDismiss) {
        SheetTitle(exercise.name)
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(Dimens.CardRadius))
                .background(LiftbookColors.GlassOverlay)
                .padding(start = Dimens.Inset, end = 8.dp, top = 4.dp, bottom = 4.dp),
        ) {
            Stepper(stringResource(R.string.sets), "${types.size}") { delta ->
                val n = (types.size + delta).coerceIn(1, MaxSets)
                types = if (n > types.size) types + SetType.Working else types.take(n)
            }
            Stepper(stringResource(R.string.reps_min), "$repMin") { delta ->
                repMin = (repMin + delta).coerceIn(1, MaxReps)
                if (repMax < repMin) repMax = repMin
            }
            Stepper(stringResource(R.string.reps_max), "$repMax") { delta ->
                repMax = (repMax + delta).coerceIn(1, MaxReps)
                if (repMin > repMax) repMin = repMax
            }
        }

        SheetCaption(stringResource(R.string.set_types))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            types.forEachIndexed { i, type ->
                val label = "${i + 1} · ${setTypeName(type)}"
                Box(
                    Modifier
                        .height(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (type == SetType.Working) LiftbookColors.GlassOverlay else LiftbookColors.Tonal)
                        .clickable(role = Role.Button) {
                            types = types.toMutableList().also { it[i] = SetType.entries[(type.ordinal + 1) % SetType.entries.size] }
                        }
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(label, style = MaterialTheme.typography.labelLarge, color = LiftbookColors.Text)
                }
            }
        }

        SheetCaption(stringResource(R.string.swipe_step))
        val steps = (StepOptions + step).distinct().sorted()
        Segmented(steps, step, { stringResource(R.string.kg, formatKg(it)) }) { step = it }

        if (exercise.equipment == Equipment.Barbell || exercise.equipment == Equipment.EzBar) {
            SheetCaption(stringResource(R.string.bar_weight))
            val current = bar ?: barGrams(exercise.equipment)!!
            Segmented((BarOptions + current).distinct().sorted(), current, { stringResource(R.string.kg, formatKg(it)) }) { bar = it }
        }

        SheetCaption(stringResource(R.string.note))
        BasicTextField(
            state = note,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = LiftbookColors.Text),
            cursorBrush = SolidColor(LiftbookColors.Text),
            lineLimits = TextFieldLineLimits.MultiLine(maxHeightInLines = 3),
            modifier = Modifier.typingField()
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(LiftbookColors.GlassOverlay)
                .padding(horizontal = Dimens.Inset, vertical = 12.dp),
        )

        Spacer(Modifier.height(12.dp))
        SheetButton(stringResource(R.string.swap), primary = false, onClick = onSwap)

        if (canEditFollowing) {
            SheetCaption(stringResource(R.string.apply_to))
            ScopeChoice(scope) { scope = it }
        }
        Spacer(Modifier.height(12.dp))
        SheetButton(stringResource(R.string.save), primary = true) {
            val text = note.text.toString().trim().ifEmpty { null }
            val explicitBar = bar?.takeIf { it != barGrams(exercise.equipment) }
            onSave({ index -> PlanEdit.Update(index, repMin, repMax, types, text) }, scope, step, explicitBar)
        }
    }
}

private const val MaxSets = 10
private const val MaxReps = 50

@Composable
private fun setTypeName(type: SetType): String = stringResource(
    when (type) {
        SetType.WarmUp -> R.string.set_warm_up
        SetType.Working -> R.string.set_working
        SetType.Drop -> R.string.set_drop
        SetType.Failure -> R.string.set_failure
    }
)

@Composable
internal fun SheetTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleLarge,
        modifier = Modifier.padding(start = Dimens.Inset, bottom = 12.dp),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
internal fun SheetCaption(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = LiftbookColors.TextSecondary,
        modifier = Modifier.padding(start = Dimens.Inset, top = 16.dp, bottom = 8.dp),
    )
}

@Composable
private fun Stepper(label: String, value: String, onStep: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().height(52.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        StepButton("−", stringResource(R.string.decrease, label)) { onStep(-1) }
        Text(value, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center, modifier = Modifier.width(44.dp))
        StepButton("+", stringResource(R.string.increase, label)) { onStep(1) }
    }
}

@Composable
private fun StepButton(symbol: String, description: String, onClick: () -> Unit) {
    Box(
        Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(LiftbookColors.GlassOverlay)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Text(symbol, style = MaterialTheme.typography.titleMedium, color = LiftbookColors.Text)
    }
}

/** Container 20 with 4 padding, so segments are 16: concentric. */
@Composable
internal fun <T> Segmented(options: List<T>, selected: T, label: @Composable (T) -> String, onSelect: (T) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(LiftbookColors.GlassOverlay)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        for (option in options) {
            val isSelected = option == selected
            Box(
                Modifier
                    .weight(1f)
                    .height(40.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .then(if (isSelected) Modifier.background(LiftbookColors.Tonal) else Modifier)
                    .clickable(role = Role.RadioButton) { onSelect(option) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label(option),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (isSelected) LiftbookColors.Text else LiftbookColors.TextSecondary,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun ScopeChoice(scope: EditScope, onScope: (EditScope) -> Unit) {
    Segmented(EditScope.entries.toList(), scope, {
        stringResource(if (it == EditScope.ThisWorkout) R.string.scope_this else R.string.scope_following)
    }, onScope)
}

@Composable
internal fun SheetButton(text: String, primary: Boolean, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(RoundedCornerShape(26.dp))
            .graphicsLayer { alpha = if (enabled) 1f else 0.4f }
            .background(if (primary) LiftbookColors.Primary else LiftbookColors.GlassOverlay)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge, color = if (primary) LiftbookColors.OnPrimary else LiftbookColors.Text)
    }
}

/**
 * Full-screen list to swap an exercise or add one. Same-muscle exercises come first, liked ones
 * first within each part; disliked and not-in-my-gym ones are hidden.
 */
@Composable
internal fun ExercisePicker(
    vm: WorkoutViewModel,
    replacing: ExerciseUi?,
    canEditFollowing: Boolean,
    onPick: (exerciseId: Long, name: String, scope: EditScope) -> Unit,
    onDismiss: () -> Unit,
) {
    BackHandler(onBack = onDismiss)
    val rows by vm.picker.collectAsStateWithLifecycle()
    val query = rememberTextFieldState()
    var selected by remember { mutableStateOf<PickerRow?>(null) }
    var scope by remember { mutableStateOf(if (canEditFollowing) EditScope.Following else EditScope.ThisWorkout) }
    val group = replacing?.group
    val q = query.text.toString().trim()
    val visible = rows.filter { it.rating >= 0 && !it.unavailable && it.id != replacing?.exerciseId }
    val hidden = rows.count { it.rating < 0 || it.unavailable }
    val matching = visible.filter { q.isEmpty() || it.name.contains(q, ignoreCase = true) }
        .sortedWith(compareBy<PickerRow>({ group == null || it.primaryMuscles.firstOrNull()?.group != group }, { -it.rating }))
    val same = if (group == null) emptyList() else matching.filter { it.primaryMuscles.firstOrNull()?.group == group }
    val others = matching - same.toSet()

    Box(
        Modifier
            .fillMaxSize()
            .background(LiftbookColors.Background)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
    ) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.navigationBars).union(WindowInsets.ime))) {
            Text(
                text = stringResource(if (replacing != null) R.string.swap_title else R.string.add_exercise),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(start = Dimens.Keyline, top = 16.dp, bottom = 12.dp),
            )
            Box(
                Modifier
                    .padding(horizontal = Dimens.Gutter)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(LiftbookColors.GlassOverlay)
                    .padding(horizontal = Dimens.Inset, vertical = 12.dp),
            ) {
                if (query.text.isEmpty()) {
                    Text(stringResource(R.string.search), style = MaterialTheme.typography.bodyLarge, color = LiftbookColors.TextTertiary)
                }
                BasicTextField(
                    state = query,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = LiftbookColors.Text),
                    cursorBrush = SolidColor(LiftbookColors.Text),
                    lineLimits = TextFieldLineLimits.SingleLine,
                    modifier = Modifier.typingField().fillMaxWidth().testTag("picker_search"),
                )
            }
            LazyColumn(
                Modifier.weight(1f).testTag("picker_list"),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = Dimens.Gutter, vertical = 8.dp),
            ) {
                if (same.isNotEmpty()) {
                    item(key = "same") { PickerCaption(stringResource(R.string.same_muscle)) }
                    items(same, key = { it.id }) { PickerItem(it, it.id == selected?.id) { selected = it } }
                    if (others.isNotEmpty()) item(key = "others") { PickerCaption(stringResource(R.string.other_exercises)) }
                }
                items(others, key = { it.id }) { PickerItem(it, it.id == selected?.id) { selected = it } }
                if (matching.isEmpty() && q.isNotEmpty()) item(key = "none") { NoExercisesFound() }
                if (hidden > 0) {
                    item(key = "hidden") {
                        Text(
                            stringResource(R.string.hidden_count, hidden),
                            style = MaterialTheme.typography.bodyMedium,
                            color = LiftbookColors.TextTertiary,
                            modifier = Modifier.padding(start = Dimens.Inset, top = 12.dp),
                        )
                    }
                }
            }
            Column(Modifier.padding(horizontal = Dimens.Gutter, vertical = 8.dp)) {
                if (canEditFollowing) {
                    ScopeChoice(scope) { scope = it }
                    Spacer(Modifier.height(8.dp))
                }
                val pick = selected
                SheetButton(
                    text = when {
                        pick == null -> stringResource(if (replacing != null) R.string.swap else R.string.add)
                        replacing != null -> stringResource(R.string.swap_to, pick.name)
                        else -> stringResource(R.string.add_named, pick.name)
                    },
                    primary = true,
                    enabled = pick != null,
                ) { pick?.let { onPick(it.id, it.name, scope) } }
            }
        }
    }
}

@Composable
private fun PickerCaption(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = LiftbookColors.TextSecondary,
        modifier = Modifier.padding(start = Dimens.Inset, top = 16.dp, bottom = 4.dp),
    )
}

@Composable
private fun PickerItem(row: PickerRow, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .then(if (selected) Modifier.background(LiftbookColors.Tonal) else Modifier)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .heightIn(min = 60.dp)
            .padding(horizontal = Dimens.Inset, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(row.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically) {
                row.primaryMuscles.firstOrNull()?.let { MuscleDot(it.group) }
                Spacer(Modifier.width(6.dp))
                Text(row.primaryMuscles.displayText(), style = MaterialTheme.typography.bodyMedium, color = LiftbookColors.TextSecondary, maxLines = 1)
            }
        }
        if (row.rating > 0) {
            Text("♥", style = MaterialTheme.typography.labelLarge, color = LiftbookColors.TextTertiary)
        }
    }
}
