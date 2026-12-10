package app.liftbook.ui.exercises

import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import app.liftbook.LiftbookApp
import app.liftbook.R
import app.liftbook.data.ExerciseHistory
import app.liftbook.data.ExerciseSession
import app.liftbook.data.StatsRepository
import app.liftbook.data.db.ExerciseEntity
import app.liftbook.data.db.TagState
import app.liftbook.data.model.TagKind
import app.liftbook.ui.components.GlassHeader
import app.liftbook.ui.components.HeaderIconButton
import app.liftbook.ui.components.LiftbookIcons
import app.liftbook.ui.components.LocalBackdrop
import app.liftbook.ui.components.MuscleDot
import app.liftbook.ui.components.backdropSource
import app.liftbook.ui.components.screenContentPadding
import app.liftbook.ui.components.typingField
import app.liftbook.ui.displayText
import app.liftbook.ui.stats.LineChart
import app.liftbook.ui.stats.chartSelection
import app.liftbook.ui.theme.Dimens
import app.liftbook.ui.theme.LiftbookColors
import app.liftbook.ui.workout.Segmented
import app.liftbook.ui.workout.SetValues
import app.liftbook.ui.workout.formatKg
import app.liftbook.ui.workout.setsSummary
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ExerciseDetailViewModel(private val repository: StatsRepository, private val id: Long) : ViewModel() {
    val exercise: StateFlow<ExerciseEntity?> = repository.exercise(id)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val history: StateFlow<ExerciseHistory?> = repository.history(id)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val tags: StateFlow<List<TagState>> = repository.tags(id)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Tapping the active thumb again clears the rating. */
    fun rate(rating: Int) {
        val current = exercise.value?.rating ?: return
        viewModelScope.launch { repository.setRating(id, if (current == rating) 0 else rating) }
    }

    fun toggle(tag: TagState) {
        viewModelScope.launch { repository.setTag(id, tag.id, !tag.active) }
    }

    fun addTag(name: String) {
        viewModelScope.launch { repository.addTag(id, name) }
    }
}

private enum class ChartMetric { TopSet, E1rm }

@Composable
fun ExerciseDetailScreen(id: Long, onBack: () -> Unit) {
    val app = LocalContext.current.applicationContext as LiftbookApp
    val vm = viewModel { ExerciseDetailViewModel(app.container.statsRepository, id) }
    val exercise by vm.exercise.collectAsStateWithLifecycle()
    val history by vm.history.collectAsStateWithLifecycle()
    val tags by vm.tags.collectAsStateWithLifecycle()
    val backdrop = LocalBackdrop.current
    val e = exercise

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .backdropSource(backdrop)
                .testTag("exercise_detail"),
            contentPadding = screenContentPadding(),
            verticalArrangement = Arrangement.spacedBy(Dimens.Gutter),
        ) {
            if (e == null) return@LazyColumn
            item(key = "title") { TitleBlock(e, tags, vm::toggle, vm::addTag) }
            val h = history ?: return@LazyColumn
            if (h.sessions.isEmpty()) {
                item(key = "empty") {
                    Text(
                        stringResource(R.string.not_logged_yet),
                        style = MaterialTheme.typography.bodyLarge,
                        color = LiftbookColors.TextSecondary,
                        modifier = Modifier.padding(horizontal = Dimens.Inset, vertical = 16.dp),
                    )
                }
                return@LazyColumn
            }
            item(key = "chart") { ChartCard(h, LiftbookColors.muscle(e.primaryMuscles.first().group)) }
            item(key = "records") { RecordsCard(h) }
            item(key = "history") {
                Text(
                    stringResource(R.string.history),
                    style = MaterialTheme.typography.labelMedium,
                    color = LiftbookColors.TextSecondary,
                    modifier = Modifier.padding(start = Dimens.Inset, top = 8.dp),
                )
            }
            items(h.sessions.asReversed(), key = { it.workoutId }) { HistoryRow(it) }
        }
        // The back glyph sits on the text keyline: 8 dp padding + 12 dp inside the 48 dp button.
        GlassHeader(backdrop, startPadding = 8.dp, endPadding = Dimens.Gutter) {
            HeaderIconButton(LiftbookIcons.Back, stringResource(R.string.back), LiftbookColors.Text, onBack)
            Text(
                e?.name.orEmpty(),
                style = MaterialTheme.typography.bodyMedium,
                color = LiftbookColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (e != null) {
                HeaderIconButton(LiftbookIcons.Thumb, stringResource(R.string.like), if (e.rating > 0) LiftbookColors.Mark else LiftbookColors.TextTertiary) { vm.rate(1) }
                Box(Modifier.rotate(180f)) {
                    HeaderIconButton(LiftbookIcons.Thumb, stringResource(R.string.dislike), if (e.rating < 0) LiftbookColors.Mark else LiftbookColors.TextTertiary) { vm.rate(-1) }
                }
            }
        }
    }
}

@Composable
private fun TitleBlock(e: ExerciseEntity, tags: List<TagState>, onToggle: (TagState) -> Unit, onAdd: (String) -> Unit) {
    val context = LocalContext.current
    Column(Modifier.padding(horizontal = Dimens.Inset)) {
        Text(e.name, style = MaterialTheme.typography.titleLarge)
        Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            MuscleDot(e.primaryMuscles.first().group)
            Text(
                e.primaryMuscles.displayText(),
                style = MaterialTheme.typography.bodyMedium,
                color = LiftbookColors.TextSecondary,
                modifier = Modifier.padding(start = 6.dp).weight(1f),
            )
            val url = e.howToUrl
            if (url != null) {
                Text(
                    stringResource(R.string.how_to_short),
                    style = MaterialTheme.typography.labelLarge,
                    color = LiftbookColors.Text,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(role = Role.Button) {
                            CustomTabsIntent.Builder()
                                .setColorScheme(CustomTabsIntent.COLOR_SCHEME_DARK)
                                .build()
                                .launchUrl(context, url.toUri())
                        }
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                )
            }
        }
        FlowRow(
            Modifier.padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            for (tag in tags) {
                TagChip(if (tag.kind == TagKind.Unavailable) stringResource(R.string.tag_not_in_gym) else tag.name, tag.active) { onToggle(tag) }
            }
            NewTagChip(onAdd)
        }
    }
}

@Composable
private fun TagChip(text: String, active: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .height(36.dp)
            .clip(RoundedCornerShape(12.dp))
            .then(if (active) Modifier.background(LiftbookColors.Tonal) else Modifier.border(1.dp, LiftbookColors.OutlineVariant, RoundedCornerShape(12.dp)))
            .clickable(role = Role.Checkbox, onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge, color = if (active) LiftbookColors.Text else LiftbookColors.TextSecondary)
    }
}

@Composable
private fun NewTagChip(onAdd: (String) -> Unit) {
    var editing by rememberSaveable { mutableStateOf(false) }
    val text = rememberTextFieldState()
    val focus = remember { FocusRequester() }
    if (!editing) {
        TagChip(stringResource(R.string.new_tag), active = false) { editing = true }
        return
    }
    val focusManager = LocalFocusManager.current
    var wasFocused by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { focus.requestFocus() }
    BasicTextField(
        state = text,
        textStyle = MaterialTheme.typography.labelLarge.copy(color = LiftbookColors.Text),
        cursorBrush = SolidColor(LiftbookColors.Text),
        lineLimits = TextFieldLineLimits.SingleLine,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        onKeyboardAction = { focusManager.clearFocus() },
        modifier = Modifier.typingField()
            .height(36.dp)
            .widthIn(min = 96.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(LiftbookColors.Surface2)
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .focusRequester(focus)
            .onFocusChanged {
                // Done and a touch elsewhere both end here, adding whatever was typed.
                if (wasFocused && !it.isFocused) {
                    if (text.text.isNotBlank()) onAdd(text.text.toString())
                    text.clearText()
                    editing = false
                }
                wasFocused = it.isFocused
            },
    )
}

@Composable
private fun Card(content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Dimens.CardRadius))
            .background(LiftbookColors.Surface1)
            .padding(Dimens.Inset),
    ) { content() }
}

@Composable
private fun shortDate(date: LocalDate): String {
    val pattern = stringResource(R.string.date_short)
    return remember(pattern, date) { date.format(DateTimeFormatter.ofPattern(pattern, Locale.getDefault())) }
}

@Composable
private fun ChartCard(h: ExerciseHistory, color: Color) {
    var metric by rememberSaveable { mutableStateOf(ChartMetric.TopSet) }
    var selected by remember(h) { mutableStateOf<Int?>(null) }
    val sessions = h.sessions
    val shown = selected?.let { sessions[it] } ?: sessions.last()
    val kgFormat = stringResource(R.string.kg)
    val kg = { grams: Int -> kgFormat.format(formatKg(grams)) }
    Card {
        Segmented(ChartMetric.entries, metric, {
            stringResource(if (it == ChartMetric.TopSet) R.string.top_set else R.string.e1rm)
        }) { metric = it }
        Spacer(Modifier.height(12.dp))
        val value = when (metric) {
            ChartMetric.TopSet -> "${formatKg(shown.topWeight)} × ${shown.topReps}"
            ChartMetric.E1rm -> shown.e1rm?.let { kg((it + 250) / 500 * 500) } ?: "–"
        }
        Text(value, style = MaterialTheme.typography.titleLarge)
        Text(shortDate(shown.date), style = MaterialTheme.typography.bodyMedium, color = LiftbookColors.TextSecondary)
        Spacer(Modifier.height(12.dp))
        LineChart(
            sessions.map { if (metric == ChartMetric.TopSet) it.topWeight / 1000f else it.e1rm?.div(1000f) },
            color,
            selected,
            Modifier.chartSelection(sessions.size) { selected = if (selected == it) null else it },
            height = 120.dp,
        )
        if (sessions.size > 1) {
            Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
                Text(shortDate(sessions.first().date), style = MaterialTheme.typography.labelSmall, color = LiftbookColors.TextTertiary, modifier = Modifier.weight(1f))
                Text(shortDate(sessions.last().date), style = MaterialTheme.typography.labelSmall, color = LiftbookColors.TextTertiary)
            }
        }
    }
}

@Composable
private fun RecordsCard(h: ExerciseHistory) {
    Card {
        Text(stringResource(R.string.records), style = MaterialTheme.typography.labelMedium, color = LiftbookColors.TextSecondary)
        Spacer(Modifier.height(4.dp))
        h.heaviest?.let { RecordRow(stringResource(R.string.record_heaviest), "${formatKg(it.topWeight)} × ${it.topReps}", shortDate(it.date)) }
        h.bestE1rm?.let {
            RecordRow(stringResource(R.string.e1rm), stringResource(R.string.kg, formatKg((it.e1rm!! + 250) / 500 * 500)), shortDate(it.date))
        }
        h.mostReps?.let { (reps, weight, date) -> RecordRow(stringResource(R.string.record_most_reps), "${formatKg(weight)} × $reps", shortDate(date)) }
    }
}

@Composable
private fun RecordRow(label: String, value: String, date: String) {
    Row(Modifier.fillMaxWidth().heightIn(min = 44.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyLarge)
            Text(date, style = MaterialTheme.typography.bodyMedium, color = LiftbookColors.TextSecondary)
        }
        Text(value, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun HistoryRow(s: ExerciseSession) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .padding(horizontal = Dimens.Inset, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(shortDate(s.date), style = MaterialTheme.typography.bodyMedium, color = LiftbookColors.TextSecondary)
            Text(setsSummary(s.sets.map { SetValues(it.first, it.second) }), style = MaterialTheme.typography.bodyLarge)
        }
        if (s.feel != null) {
            Text(
                stringResource(R.string.feel_value, s.feel),
                style = MaterialTheme.typography.labelMedium,
                color = LiftbookColors.TextSecondary,
                modifier = Modifier.width(64.dp),
                textAlign = TextAlign.End,
            )
        }
    }
}
