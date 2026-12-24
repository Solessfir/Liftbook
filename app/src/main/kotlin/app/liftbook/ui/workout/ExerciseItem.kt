package app.liftbook.ui.workout

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndSelectAll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import app.liftbook.R
import app.liftbook.ui.components.EquipmentIcon
import app.liftbook.ui.components.typingField
import app.liftbook.ui.theme.Dimens
import app.liftbook.ui.theme.LiftbookColors
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

internal enum class Field { Weight, Reps }

/** ✓ was tapped on a set that still lacks a value: that chip opens for typing. */
internal data class EditRequest(val exercise: Int, val set: Int, val field: Field)

private val ChipShape = RoundedCornerShape(12.dp)
internal val SwipeThreshold = 88.dp
private val StepDistance = 24.dp
// Matches EquipmentIcon's size and end padding, so set marks and captions line up with the header.
private val LeadWidth = 24.dp
private val LeadGap = 12.dp
private const val SkippedAlpha = 0.38f

@Composable
internal fun ExerciseItem(
    exercise: ExerciseUi,
    expanded: Boolean,
    editRequest: EditRequest?,
    onEditStarted: () -> Unit,
    onToggle: () -> Unit,
    onInfo: () -> Unit,
    onLogAll: () -> Unit,
    onValues: (SetUi, Int?, Int?) -> Unit,
    onCheck: (SetUi) -> Unit,
    onAdd: (SetUi) -> Unit,
    onSkip: (SetUi) -> Unit,
    onDismissFocus: () -> Unit = {},
) {
    val haptics = LocalHapticFeedback.current
    Column(
        Modifier
            .fillMaxWidth()
            .clip(ExpandedCardShape)
            // Opaque either way, so a swipe to remove slides it over the wash behind.
            .background(if (expanded) LiftbookColors.Surface1 else LiftbookColors.Background)
            .testTag("exercise_row"),
    ) {
        // The start inset puts the name on the keyline; the end inset plus the target's own 10 dp
        // puts the target text on it too.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .headerHeight()
                .clip(ExpandedCardShape)
                .combinedClickable(
                    onClick = onToggle,
                    onLongClickLabel = stringResource(R.string.exercise_info, exercise.name),
                    onLongClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onInfo()
                    },
                )
                .padding(start = Dimens.Inset, end = Dimens.Inset - 10.dp, top = 10.dp, bottom = 10.dp)
                .alpha(if (exercise.skipped) SkippedAlpha else 1f)
                .testTag("exercise_header"),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            EquipmentIcon(exercise.equipment)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = exercise.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (exercise.focus != null) {
                        Box(
                            Modifier
                                .padding(start = 8.dp)
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(LiftbookColors.Mark)
                        )
                    }
                }
                MuscleLine(exercise)
            }
            Target(exercise, onLogAll)
        }
        ExpandBody(expanded) {
            Column(Modifier.padding(start = Dimens.Inset, end = Dimens.Inset, bottom = Dimens.Inset)) {
                // Captions sit on the name's keyline; set marks center under the equipment icon.
                Column(Modifier.padding(start = LeadWidth + LeadGap)) {
                        val caption = when {
                            exercise.lastTime != null -> stringResource(R.string.last_time, exercise.lastTime)
                            exercise.sets.any { it.weightGrams == null || it.reps == null } -> stringResource(R.string.first_time)
                            else -> null
                        }
                        caption?.let { Caption(it) }
                        exercise.plates?.let { Caption(stringResource(R.string.plates_per_side, it), tertiary = true) }
                        exercise.note?.let { Caption(it, tertiary = true) }
                        exercise.focus?.let { FocusCaption(it.text, onDismissFocus) }
                }
                for (set in exercise.sets) {
                    androidx.compose.runtime.key(set.index) {
                        SetRow(
                            set = set,
                            incrementGrams = exercise.incrementGrams,
                            editRequest = editRequest?.takeIf { it.set == set.index }?.field,
                            onEditStarted = onEditStarted,
                            onValues = { w, r -> onValues(set, w, r) },
                            onCheck = { onCheck(set) },
                            onAdd = { onAdd(set) },
                            onSkip = { onSkip(set) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FocusCaption(text: String, onDismiss: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = LiftbookColors.Text,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = stringResource(R.string.focus_dismiss),
            style = MaterialTheme.typography.labelLarge,
            color = LiftbookColors.TextSecondary,
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .clickable(role = Role.Button, onClick = onDismiss)
                .padding(horizontal = 10.dp, vertical = 12.dp),
        )
    }
}

@Composable
private fun Caption(text: String, tertiary: Boolean = false) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = if (tertiary) LiftbookColors.TextTertiary else LiftbookColors.TextSecondary,
    )
}

/** "3 × 8", "2 / 3" while in progress, a check when done. Tapping logs every open set. */
@Composable
private fun Target(exercise: ExerciseUi, onLogAll: () -> Unit) {
    val done = exercise.activeCount > 0 && exercise.doneCount >= exercise.activeCount
    val description = if (done) {
        stringResource(R.string.exercise_done, exercise.name)
    } else {
        stringResource(R.string.log_all, exercise.name)
    }
    Box(
        Modifier
            .height(44.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = !done && !exercise.skipped, role = Role.Button, onClick = onLogAll)
            .semantics { contentDescription = description }
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        when {
            exercise.skipped -> TargetText(stringResource(R.string.skipped))
            done -> CheckMark(done = true)
            exercise.doneCount > 0 -> TargetText("${exercise.doneCount} / ${exercise.activeCount} × ${repRange(exercise.repMin, exercise.repMax)}")
            else -> TargetText(exercise.target)
        }
    }
}

@Composable
private fun TargetText(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge, color = LiftbookColors.TextSecondary)
}

/**
 * One set: `n  [62.5 kg] × [7]  ✓`. A horizontal swipe that starts on a chip changes that value;
 * one that starts elsewhere on the row adds a set (left to right) or removes it (right to left).
 */
@Composable
private fun SetRow(
    set: SetUi,
    incrementGrams: Int,
    editRequest: Field?,
    onEditStarted: () -> Unit,
    onValues: (Int?, Int?) -> Unit,
    onCheck: () -> Unit,
    onAdd: () -> Unit,
    onSkip: () -> Unit,
) {
    // The swipe handler outlives recompositions, so it must call the latest callbacks.
    val add by rememberUpdatedState(onAdd)
    val skip by rememberUpdatedState(onSkip)
    val offset = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val threshold = with(LocalDensity.current) { SwipeThreshold.toPx() }
    val weightText = set.weightGrams?.let { formatKg(it) } ?: "–"
    val doneNow by rememberUpdatedState(set.done)
    val skippedNow by rememberUpdatedState(set.skipped)
    val check by rememberUpdatedState(onCheck)
    var repsNext by remember { mutableStateOf(false) }
    val toggleLabel = stringResource(if (set.done) R.string.set_undo else R.string.set_log)
    val description = if (set.done) {
        stringResource(R.string.set_done, set.index + 1, weightText, set.reps ?: 0)
    } else {
        stringResource(R.string.set_open, set.index + 1, weightText, set.reps?.toString() ?: "–")
    }

    Box(Modifier.fillMaxWidth().height(52.dp)) {
        // Revealed behind the row while it is swiped.
        Row(Modifier.matchParentSize().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            SwipeHint(stringResource(R.string.add_set), Modifier.graphicsLayer { alpha = (offset.value / threshold).coerceIn(0f, 1f) })
            Spacer(Modifier.weight(1f))
            SwipeHint(
                stringResource(if (set.skipped) R.string.unskip else R.string.skip_set),
                Modifier.graphicsLayer { alpha = (-offset.value / threshold).coerceIn(0f, 1f) },
            )
        }
        Row(
            Modifier
                .matchParentSize()
                .offset { IntOffset(offset.value.roundToInt(), 0) }
                .background(LiftbookColors.Surface1)
                .alpha(if (set.skipped) SkippedAlpha else 1f)
                .pointerInput(Unit) {
                    var crossed = false
                    detectHorizontalDragGestures(
                        onDragStart = { crossed = false },
                        onDragEnd = {
                            val o = offset.value
                            scope.launch {
                                when {
                                    o >= threshold -> {
                                        offset.animateTo(0f)
                                        add()
                                    }
                                    o <= -threshold -> {
                                        skip()
                                        offset.animateTo(0f)
                                    }
                                    else -> offset.animateTo(0f)
                                }
                            }
                        },
                        onDragCancel = { scope.launch { offset.animateTo(0f) } },
                    ) { change, dx ->
                        change.consume()
                        val next = offset.value + dx
                        if (abs(next) >= threshold != crossed) {
                            crossed = abs(next) >= threshold
                            if (crossed) haptics.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
                        }
                        scope.launch { offset.snapTo(next) }
                    }
                }
                // Chips take their own taps, so a double tap anywhere else on the row toggles the set.
                .pointerInput(Unit) {
                    detectTapGestures(onDoubleTap = {
                        if (skippedNow) return@detectTapGestures
                        if (!doneNow) haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                        check()
                    })
                }
                .semantics(mergeDescendants = false) {
                    contentDescription = description
                    onClick(label = toggleLabel) { check(); true }
                }
                .testTag("set_row"),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SetMark(set.index, set.done, Modifier.padding(end = LeadGap).width(LeadWidth))
            ValueChip(
                value = set.weightGrams,
                step = incrementGrams,
                format = { stringResourceKg(it) },
                editText = { formatKg(it) },
                parse = ::parseKg,
                keyboardType = KeyboardType.Decimal,
                reset = set.prefillWeightGrams,
                editRequested = editRequest == Field.Weight,
                onEditStarted = onEditStarted,
                onValue = { onValues(it, set.reps) },
                onImeDone = { if (set.reps == null) repsNext = true },
                dim = !set.done,
                label = stringResource(R.string.weight),
                modifier = Modifier.widthIn(min = 96.dp).testTag("weight_chip"),
            )
            Text(
                text = "×",
                style = MaterialTheme.typography.labelLarge,
                color = LiftbookColors.TextTertiary,
                modifier = Modifier.padding(horizontal = 8.dp),
            )
            ValueChip(
                value = set.reps,
                step = 1,
                format = { "$it" },
                editText = { "$it" },
                parse = { it.trim().toIntOrNull()?.takeIf { r -> r >= 0 } },
                keyboardType = KeyboardType.Number,
                reset = set.prefillReps,
                editRequested = editRequest == Field.Reps || repsNext,
                onEditStarted = {
                    repsNext = false
                    onEditStarted()
                },
                dim = !set.done,
                onValue = { onValues(set.weightGrams, it) },
                label = stringResource(R.string.reps),
                modifier = Modifier.widthIn(min = 56.dp).testTag("reps_chip"),
            )
            Spacer(Modifier.weight(1f))
        }
    }
}

@Composable
private fun stringResourceKg(grams: Int): String = stringResource(R.string.kg, formatKg(grams))

@Composable
private fun SwipeHint(text: String, modifier: Modifier) {
    Text(text, style = MaterialTheme.typography.labelLarge, color = LiftbookColors.TextSecondary, modifier = modifier)
}

/**
 * A value that changes in [step]s while swiped sideways (one haptic tick per step) and opens for
 * typing when tapped. Changes commit on release, so a list scroll never writes per pixel.
 */
@Composable
private fun ValueChip(
    value: Int?,
    step: Int,
    format: @Composable (Int) -> String,
    editText: (Int) -> String,
    parse: (String) -> Int?,
    keyboardType: KeyboardType,
    reset: Int?,
    editRequested: Boolean,
    onEditStarted: () -> Unit,
    onValue: (Int) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    onImeDone: () -> Unit = {},
    dim: Boolean = false,
) {
    val haptics = LocalHapticFeedback.current
    val stepPx = with(LocalDensity.current) { StepDistance.toPx() }
    val commit by rememberUpdatedState(onValue)
    var steps by remember { mutableIntStateOf(0) }
    // Shown from release until the stored value catches up, so the chip doesn't flash the old value.
    var pending by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(value) { pending = null }
    var editing by remember { mutableStateOf(false) }
    LaunchedEffect(editRequested) {
        if (editRequested) {
            editing = true
            onEditStarted()
        }
    }

    val base = pending ?: value
    // An empty chip counts up from zero once a swipe starts moving it.
    val shown = if (base == null && steps == 0) null else ((base ?: 0) + steps * step).coerceAtLeast(0)

    Box(
        modifier
            .height(40.dp)
            .clip(ChipShape)
            .background(LiftbookColors.GlassOverlay)
            .pointerInput(base, step) {
                var acc = 0f
                detectHorizontalDragGestures(
                    onDragStart = { acc = 0f },
                    onDragEnd = {
                        val result = ((base ?: 0) + steps * step).coerceAtLeast(0)
                        if (steps != 0) {
                            pending = result
                            commit(result)
                        }
                        steps = 0
                    },
                    onDragCancel = { steps = 0 },
                ) { change, dx ->
                    change.consume()
                    acc += dx
                    val min = -((base ?: 0) / step)
                    val next = (acc / stepPx).toInt().coerceAtLeast(min)
                    if (next != steps) {
                        steps = next
                        haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    }
                }
            }
            .combinedClickable(
                onClickLabel = label,
                onLongClickLabel = stringResource(R.string.reset_value),
                onLongClick = {
                    if (reset != null && reset != base) {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        pending = reset
                        onValue(reset)
                    }
                },
            ) { editing = true }
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (editing) {
            ValueField(
                initial = base?.let(editText).orEmpty(),
                keyboardType = keyboardType,
                onImeDone = onImeDone,
                onDone = { text ->
                    editing = false
                    parse(text)?.let {
                        if (it != base) {
                            pending = it
                            onValue(it)
                        }
                    }
                },
            )
        } else {
            Text(
                text = shown?.let { format(it) } ?: "–",
                style = MaterialTheme.typography.labelLarge,
                // Logged values are bright; prefilled ones that aren't done yet stay quiet.
                color = if (dim && steps == 0) LiftbookColors.TextSecondary else LiftbookColors.Text,
                maxLines = 1,
            )
        }
    }
}

/** The set number, or a check once the set is done; the check draws itself in when it happens. */
@Composable
private fun SetMark(index: Int, done: Boolean, modifier: Modifier = Modifier) {
    // Starts full when the row first shows a done set, so only a fresh check animates.
    val progress = remember { Animatable(if (done) 1f else 0f) }
    LaunchedEffect(done) {
        if (done) progress.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow))
        else progress.snapTo(0f)
    }
    Box(modifier.height(20.dp), contentAlignment = Alignment.Center) {
        if (!done) {
            Text("${index + 1}", style = MaterialTheme.typography.labelMedium, color = LiftbookColors.TextTertiary)
        } else {
            val tick = LiftbookColors.OnPrimary
            val fill = LiftbookColors.Mark
            Canvas(Modifier.size(16.dp)) {
                val p = progress.value
                val r = size.minDimension / 2 * p.coerceAtMost(1.1f)
                drawCircle(fill, r)
                val w = size.width
                val path = androidx.compose.ui.graphics.Path().apply {
                    moveTo(w * 0.28f, w * 0.52f)
                    lineTo(w * 0.44f, w * 0.67f)
                    lineTo(w * 0.73f, w * 0.36f)
                }
                val measure = androidx.compose.ui.graphics.PathMeasure().apply { setPath(path, false) }
                val drawn = androidx.compose.ui.graphics.Path()
                measure.getSegment(0f, measure.length * ((p - 0.3f) / 0.7f).coerceIn(0f, 1f), drawn, true)
                drawPath(drawn, tick, style = Stroke(width = 2.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
            }
        }
    }
}

@Composable
private fun ValueField(initial: String, keyboardType: KeyboardType, onImeDone: () -> Unit, onDone: (String) -> Unit) {
    val state = remember { TextFieldState().apply { setTextAndSelectAll(initial) } }
    val focus = remember { FocusRequester() }
    var focused by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { focus.requestFocus() }
    BasicTextField(
        state = state,
        textStyle = MaterialTheme.typography.labelLarge.copy(color = LiftbookColors.Text, textAlign = TextAlign.Center),
        cursorBrush = SolidColor(LiftbookColors.Text),
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = ImeAction.Done),
        onKeyboardAction = {
            onDone(state.text.toString())
            onImeDone()
        },
        lineLimits = androidx.compose.foundation.text.input.TextFieldLineLimits.SingleLine,
        modifier = Modifier.typingField()
            .width(64.dp)
            .focusRequester(focus)
            .onFocusChanged {
                // Leaving the field (tapping elsewhere) commits like Done.
                if (focused && !it.isFocused) onDone(state.text.toString())
                focused = it.isFocused
            },
    )
}
