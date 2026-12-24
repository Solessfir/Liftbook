package app.liftbook.ui.stats

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.liftbook.LiftbookApp
import app.liftbook.R
import app.liftbook.data.Focus
import app.liftbook.data.FocusArea
import app.liftbook.data.FocusItem
import app.liftbook.data.FocusTargetSets
import app.liftbook.data.LiftTrend
import app.liftbook.data.PersonalRecord
import app.liftbook.data.RecordKind
import app.liftbook.data.Stats
import app.liftbook.data.StatsRange
import app.liftbook.data.WeightPoint
import app.liftbook.data.model.MuscleGroup
import app.liftbook.ui.MuscleNames
import app.liftbook.ui.components.GlassHeader
import app.liftbook.ui.components.LiftbookSnackbarHost
import app.liftbook.ui.components.LocalBackdrop
import app.liftbook.ui.components.MuscleDot
import app.liftbook.ui.components.backdropSource
import app.liftbook.ui.components.rememberPrefetchingListState
import app.liftbook.ui.components.screenContentPadding
import app.liftbook.ui.components.typingField
import app.liftbook.ui.groupName
import app.liftbook.ui.shortDate
import app.liftbook.ui.theme.Dimens
import app.liftbook.ui.theme.LiftbookColors
import app.liftbook.ui.workout.BottomSheetOverlay
import app.liftbook.ui.workout.Segmented
import app.liftbook.ui.workout.SheetButton
import app.liftbook.ui.workout.SheetTitle
import app.liftbook.ui.workout.formatKg
import app.liftbook.ui.workout.parseKg
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.abs

@Composable
fun StatsScreen(onExercise: (Long) -> Unit, onOverlayChange: (Boolean) -> Unit) {
    val app = LocalContext.current.applicationContext as LiftbookApp
    val vm = viewModel { StatsViewModel(app.container.statsRepository) }
    val stats by vm.stats.collectAsStateWithLifecycle()
    val range by vm.range.collectAsStateWithLifecycle()
    val lastWeight by vm.lastWeight.collectAsStateWithLifecycle()
    var weightSheet by rememberSaveable { mutableStateOf(false) }
    val backdrop = LocalBackdrop.current
    val snackbar = remember { SnackbarHostState() }
    val savedText = stringResource(R.string.body_weight_saved)
    val undoText = stringResource(R.string.undo)

    LaunchedEffect(weightSheet) { onOverlayChange(weightSheet) }
    DisposableEffect(Unit) { onDispose { onOverlayChange(false) } }
    LaunchedEffect(vm) {
        vm.weightSaved.collect {
            val result = snackbar.showSnackbar(savedText, actionLabel = undoText, duration = SnackbarDuration.Short)
            if (result == SnackbarResult.ActionPerformed) vm.undoWeight()
        }
    }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            state = rememberPrefetchingListState(),
            modifier = Modifier
                .fillMaxSize()
                .backdropSource(backdrop)
                .testTag("stats_list"),
            contentPadding = screenContentPadding(),
            verticalArrangement = Arrangement.spacedBy(Dimens.Gutter),
        ) {
            // Nothing until loaded: an item added above the first one later would open scrolled past it.
            val s = stats ?: return@LazyColumn
            s.focus?.let { focus -> item(key = "focus") { FocusCard(focus, onExercise) } }
            item(key = "range") {
                Segmented(StatsRange.entries, range, { rangeLabel(it) }) { vm.range.value = it }
            }
            if (!s.hasWorkouts) {
                item(key = "empty") {
                    Text(
                        text = stringResource(R.string.stats_empty),
                        style = MaterialTheme.typography.bodyLarge,
                        color = LiftbookColors.TextSecondary,
                        modifier = Modifier.padding(horizontal = Dimens.Inset, vertical = 24.dp),
                    )
                }
            } else {
                item(key = "consistency") { ConsistencyCard(s) }
                item(key = "time") { TimeCard(s) }
                s.overall?.takeIf { it.percentPerWeek.size >= 2 }?.let { o -> item(key = "overall") { OverallCard(o) } }
                if (s.lifts.isNotEmpty()) item(key = "strength") { StrengthCard(s.lifts, onExercise) }
                item(key = "volume") { VolumeCard(s) }
                if (s.averageFeel != null) item(key = "feel") { FeelCard(s) }
                if (s.records.isNotEmpty()) item(key = "records") { RecordsCard(s.records, onExercise) }
            }
            item(key = "weight") { BodyWeightCard(s.bodyWeight) { weightSheet = true } }
        }
        GlassHeader(backdrop) {
            Text(
                text = stringResource(R.string.nav_stats),
                style = MaterialTheme.typography.bodyMedium,
                color = LiftbookColors.TextSecondary,
            )
        }
        LiftbookSnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
        if (weightSheet) {
            BodyWeightSheet(lastWeight?.grams, onSave = { vm.saveWeight(it); weightSheet = false }) { weightSheet = false }
        }
    }
}

@Composable
private fun rangeLabel(range: StatsRange): String = stringResource(
    when (range) {
        StatsRange.Weeks4 -> R.string.range_4w
        StatsRange.Weeks12 -> R.string.range_12w
        StatsRange.Year -> R.string.range_1y
        StatsRange.All -> R.string.range_all
    }
)

@Composable
private fun StatCard(
    title: String,
    value: String?,
    caption: String?,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Dimens.CardRadius))
            .background(LiftbookColors.Surface1)
            .padding(Dimens.Inset),
    ) {
        Row(Modifier.heightIn(min = 24.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.labelMedium, color = LiftbookColors.TextSecondary, modifier = Modifier.weight(1f))
            action?.invoke()
        }
        if (value != null) Text(value, style = MaterialTheme.typography.titleLarge)
        if (caption != null) Text(caption, style = MaterialTheme.typography.bodyMedium, color = LiftbookColors.TextSecondary)
        Spacer(Modifier.height(12.dp))
        content()
    }
}

/** Selected week in a chart; a second tap on it clears the selection. */
@Composable
private fun rememberSelection(key: Any): Pair<Int?, (Int) -> Unit> {
    var selected by remember(key) { mutableStateOf<Int?>(null) }
    return selected to { i -> selected = if (selected == i) null else i }
}

@Composable
private fun weekLabel(start: LocalDate): String = stringResource(R.string.week_of, shortDate(start))

@Composable
private fun WeekAxis(weeks: List<LocalDate>) {
    if (weeks.isEmpty()) return
    Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
        Text(shortDate(weeks.first()), style = MaterialTheme.typography.labelSmall, color = LiftbookColors.TextTertiary, modifier = Modifier.weight(1f))
        Text(stringResource(R.string.this_week), style = MaterialTheme.typography.labelSmall, color = LiftbookColors.TextTertiary)
    }
}

private fun oneDecimal(value: Float): String = String.format(Locale.getDefault(), "%.1f", value)

@Composable
private fun ConsistencyCard(s: Stats) {
    val (selected, select) = rememberSelection(s.weekStarts)
    val today = LocalDate.now()
    val value = if (selected != null) {
        pluralStringResource(R.plurals.workouts, s.workoutsPerWeek[selected], s.workoutsPerWeek[selected])
    } else {
        stringResource(R.string.per_week, oneDecimal(s.averagePerWeek))
    }
    val caption = if (selected != null) weekLabel(s.weekStarts[selected]) else {
        pluralStringResource(R.plurals.weeks_in_a_row, s.streakWeeks, s.streakWeeks) + " · " +
            pluralStringResource(R.plurals.workouts, s.totalWorkouts, s.totalWorkouts)
    }
    val visits = LiftbookColors.muscle(MuscleGroup.Legs)
    StatCard(stringResource(R.string.consistency), value, caption) {
        BarChart(
            s.workoutsPerWeek.map { it.toFloat() },
            LiftbookColors.Primary,
            selected,
            Modifier.chartSelection(s.weekStarts.size, select),
            height = 56.dp,
        )
        WeekAxis(s.weekStarts)
        Spacer(Modifier.height(16.dp))
        VisitGrid(s.grid, (ChronoUnit.DAYS.between(s.gridStart, today) + 1).toInt(), visits)
        Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            LegendSwatch(LiftbookColors.Surface3)
            LegendText(stringResource(R.string.rest_day))
            Spacer(Modifier.width(12.dp))
            // Older workouts may carry a feel score; otherwise every visit has the same shade.
            if (s.averageFeel != null) {
                for (alpha in listOf(0.37f, 0.65f, 1f)) {
                    LegendSwatch(visits.copy(alpha = alpha))
                    Spacer(Modifier.width(2.dp))
                }
                LegendText(stringResource(R.string.feel_low_high))
            } else {
                LegendSwatch(visits.copy(alpha = 0.6f))
                Spacer(Modifier.width(4.dp))
                LegendText(stringResource(R.string.nav_workout))
            }
        }
    }
}

@Composable
private fun LegendSwatch(color: Color) {
    Box(Modifier.size(10.dp).clip(RoundedCornerShape(3.dp)).background(color))
}

@Composable
private fun LegendText(text: String) {
    Text(text, style = MaterialTheme.typography.labelSmall, color = LiftbookColors.TextTertiary, modifier = Modifier.padding(start = 4.dp))
}

@Composable
private fun TimeCard(s: Stats) {
    val (selected, select) = rememberSelection(s.weekStarts)
    val minutes = if (selected != null) s.minutesPerWeek[selected] else s.averageMinutes
    val value = minutes?.let { stringResource(R.string.minutes, it) } ?: if (selected != null) "–" else null
    val caption = when {
        selected != null -> weekLabel(s.weekStarts[selected])
        s.averageMinutes == null -> stringResource(R.string.time_empty)
        else -> stringResource(R.string.time_average)
    }
    StatCard(stringResource(R.string.time_in_gym), value, caption) {
        if (s.averageMinutes != null) {
            BarChart(
                s.minutesPerWeek.map { it?.toFloat() ?: 0f },
                LiftbookColors.Primary,
                selected,
                Modifier.chartSelection(s.weekStarts.size, select),
                height = 72.dp,
            )
            WeekAxis(s.weekStarts)
        }
    }
}

@Composable
private fun StrengthCard(lifts: List<LiftTrend>, onExercise: (Long) -> Unit) {
    StatCard(stringResource(R.string.strength), null, stringResource(R.string.strength_caption)) {
        for (lift in lifts) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(role = Role.Button) { onExercise(lift.exerciseId) },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(lift.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(change(lift.change), style = MaterialTheme.typography.bodyMedium, color = LiftbookColors.TextSecondary)
                }
                LineChart(
                    lift.points.map { it.toFloat() },
                    LiftbookColors.muscle(lift.group),
                    selected = null,
                    modifier = Modifier.width(88.dp),
                    height = 32.dp,
                    markers = false,
                )
                Text(
                    stringResource(R.string.kg, formatKg(roundTo500(lift.current))),
                    style = MaterialTheme.typography.labelLarge,
                    // One width for every row keeps the lines aligned; larger text needs more of it.
                    modifier = Modifier.width(72.dp * LocalDensity.current.fontScale.coerceAtLeast(1f)).padding(start = 8.dp),
                    textAlign = TextAlign.End,
                )
            }
        }
    }
}

@Composable
private fun OverallCard(o: app.liftbook.data.OverallStrength) {
    var selected by remember { mutableStateOf<Int?>(null) }
    val shown = o.percentPerWeek[selected ?: o.percentPerWeek.lastIndex]
    StatCard(
        stringResource(R.string.overall_strength),
        when (val percent = oneDecimal(abs(shown))) {
            oneDecimal(0f) -> stringResource(R.string.no_change)
            else -> (if (shown > 0f) "+" else "−") + percent + "%"
        },
        stringResource(R.string.overall_strength_caption, shortDate(o.since)),
    ) {
        LineChart(
            o.percentPerWeek,
            LiftbookColors.Text,
            selected,
            Modifier.chartSelection(o.percentPerWeek.size) { selected = if (selected == it) null else it },
        )
    }
}

/** e1RM is an estimate; half a kilo is all the precision it deserves. */
private fun roundTo500(grams: Int) = (grams + 250) / 500 * 500

@Composable
private fun change(grams: Int): String {
    val rounded = roundTo500(abs(grams))
    return when {
        rounded == 0 -> stringResource(R.string.no_change)
        grams > 0 -> "+" + stringResource(R.string.kg, formatKg(rounded))
        else -> "−" + stringResource(R.string.kg, formatKg(rounded))
    }
}


@Composable
private fun VolumeCard(s: Stats) {
    val (selected, select) = rememberSelection(s.weekStarts)
    val week = selected ?: s.weekStarts.lastIndex
    val sets = s.setsPerWeek[week]
    val value = pluralStringResource(R.plurals.sets, sets.sum(), sets.sum())
    val tonnes = oneDecimal(s.tonnagePerWeek[week] / 1_000_000f)
    val caption = (if (selected != null) weekLabel(s.weekStarts[selected]) else stringResource(R.string.this_week)) +
        " · " + stringResource(R.string.tonnage, tonnes)
    val groups = MuscleGroup.entries
    StatCard(stringResource(R.string.volume), value, caption) {
        StackedBarChart(s.setsPerWeek, groups.map { LiftbookColors.muscle(it) }, selected, Modifier.chartSelection(s.weekStarts.size, select))
        WeekAxis(s.weekStarts)
        val used = groups.filter { g -> s.setsPerWeek.any { it[g.ordinal] > 0 } }
        FlowRow(
            Modifier.padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            for (g in used) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    MuscleDot(g)
                    Text(
                        "${groupName(g)} ${sets[g.ordinal]}",
                        style = MaterialTheme.typography.labelSmall,
                        color = LiftbookColors.TextSecondary,
                        modifier = Modifier.padding(start = 4.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun FeelCard(s: Stats) {
    val (selected, select) = rememberSelection(s.weekStarts)
    val feel = if (selected != null) s.feelPerWeek[selected] else s.averageFeel
    val value = feel?.let { oneDecimal(it) } ?: "–"
    val caption = if (selected != null) weekLabel(s.weekStarts[selected]) else stringResource(R.string.feel_average)
    StatCard(stringResource(R.string.feel), value, caption) {
        LineChart(
            s.feelPerWeek,
            LiftbookColors.Primary,
            selected,
            Modifier.chartSelection(s.weekStarts.size, select),
            height = 72.dp,
            range = 1f..10f,
        )
        WeekAxis(s.weekStarts)
    }
}

@Composable
private fun FocusCard(focus: Focus, onExercise: (Long) -> Unit) {
    StatCard(
        stringResource(R.string.focus),
        null,
        stringResource(if (focus.fromProgram) R.string.focus_from_program else R.string.focus_last_weeks),
    ) {
        if (focus.items.isEmpty()) {
            Text(stringResource(R.string.focus_none), style = MaterialTheme.typography.bodyLarge)
        }
        for (item in focus.items) {
            val exerciseId = (item as? FocusItem.Stalled)?.exerciseId
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .then(if (exerciseId != null) Modifier.clickable(role = Role.Button) { onExercise(exerciseId) } else Modifier),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val group = when (item) {
                    is FocusItem.LowVolume -> item.area.group
                    is FocusItem.Stalled -> null
                    is FocusItem.Balance -> if (item.morePull) MuscleGroup.Back else MuscleGroup.Chest
                }
                // A lift has no single muscle color; the empty slot keeps its text in line.
                if (group != null) MuscleDot(group, Modifier.padding(end = 10.dp)) else Spacer(Modifier.width(18.dp))
                Column(Modifier.weight(1f)) {
                    val (title, detail) = when (item) {
                        is FocusItem.LowVolume -> areaName(item.area) to
                            stringResource(R.string.focus_low, setCount(item.setsPerWeek), FocusTargetSets)
                        is FocusItem.Stalled -> item.name to stringResource(R.string.focus_stalled, item.weeks)
                        is FocusItem.Balance -> {
                            val pull = stringResource(R.string.focus_pulling)
                            val push = stringResource(R.string.focus_pushing)
                            val (want, other) = if (item.morePull) (pull to item.pull) to (push to item.push) else (push to item.push) to (pull to item.pull)
                            want.first to stringResource(
                                R.string.focus_balance,
                                "${setCount(want.second)} ${want.first.lowercase()}",
                                "${setCount(other.second)} ${other.first.lowercase()}",
                            )
                        }
                    }
                    Text(title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(detail, style = MaterialTheme.typography.bodyMedium, color = LiftbookColors.TextSecondary)
                }
            }
        }
    }
}

/** "4", or "4.5" when a secondary muscle adds a half. */
private fun setCount(v: Float): String = if (v % 1f == 0f) v.toInt().toString() else oneDecimal(v)

@Composable
private fun areaName(area: FocusArea): String = when (area) {
    FocusArea.Back -> groupName(MuscleGroup.Back)
    else -> MuscleNames.of(area.muscles.first())
}

@Composable
private fun RecordsCard(records: List<PersonalRecord>, onExercise: (Long) -> Unit) {
    StatCard(stringResource(R.string.records), null, null) {
        for (r in records) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(role = Role.Button) { onExercise(r.exerciseId) },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(r.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        stringResource(if (r.kind == RecordKind.Weight) R.string.record_heaviest else R.string.record_e1rm) + " · " + shortDate(r.date),
                        style = MaterialTheme.typography.bodyMedium,
                        color = LiftbookColors.TextSecondary,
                    )
                }
                Text("${formatKg(r.weightGrams)} × ${r.reps}", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun BodyWeightCard(points: List<WeightPoint>, onAdd: () -> Unit) {
    val (selected, select) = rememberSelection(points)
    val point = selected?.let { points[it] } ?: points.lastOrNull()
    val value = point?.let { stringResource(R.string.kg, formatKg(it.grams)) }
    val caption = when {
        point == null -> stringResource(R.string.body_weight_empty)
        selected != null -> shortDate(point.date)
        else -> stringResource(R.string.body_weight_average, formatKg((point.averageGrams + 50) / 100 * 100))
    }
    StatCard(
        stringResource(R.string.body_weight),
        value,
        caption,
        action = {
            Text(
                stringResource(R.string.add),
                style = MaterialTheme.typography.labelLarge,
                color = LiftbookColors.Text,
                // Pulled out by its own padding so the label ends on the keyline.
                modifier = Modifier
                    .offset(x = 12.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(role = Role.Button, onClick = onAdd)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            )
        },
    ) {
        if (points.size >= 2) {
            LineChart(
                points.map { it.grams / 1000f },
                LiftbookColors.Primary,
                selected,
                Modifier.chartSelection(points.size, select),
                height = 72.dp,
                secondary = points.map { it.averageGrams / 1000f },
            )
        }
    }
}

@Composable
private fun BodyWeightSheet(initialGrams: Int?, onSave: (Int) -> Unit, onDismiss: () -> Unit) {
    val text = rememberTextFieldState(initialGrams?.let { formatKg(it) }.orEmpty())
    val focus = remember { FocusRequester() }
    val grams = parseKg(text.text.toString())?.takeIf { it in 20_000..400_000 }
    LaunchedEffect(Unit) { focus.requestFocus() }
    BottomSheetOverlay(onDismiss) {
        SheetTitle(stringResource(R.string.body_weight))
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(LiftbookColors.GlassOverlay)
                .padding(horizontal = Dimens.Inset, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicTextField(
                state = text,
                textStyle = MaterialTheme.typography.titleLarge.copy(color = LiftbookColors.Text),
                cursorBrush = SolidColor(LiftbookColors.Text),
                lineLimits = TextFieldLineLimits.SingleLine,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                onKeyboardAction = { grams?.let(onSave) },
                modifier = Modifier.typingField().weight(1f).focusRequester(focus),
            )
            Text(stringResource(R.string.kg_unit), style = MaterialTheme.typography.titleLarge, color = LiftbookColors.TextSecondary)
        }
        Spacer(Modifier.height(12.dp))
        SheetButton(stringResource(R.string.save), primary = true, enabled = grams != null) { grams?.let(onSave) }
    }
}
