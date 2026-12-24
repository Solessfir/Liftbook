package app.liftbook.ui.workout

import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.liftbook.data.EditScope
import app.liftbook.data.PageData
import app.liftbook.data.PageExercise
import app.liftbook.data.PlanEdit
import app.liftbook.data.RoundDotsUi
import app.liftbook.data.TransferRepository
import app.liftbook.data.WorkoutPage
import app.liftbook.data.WorkoutRepository
import app.liftbook.data.db.FocusRow
import app.liftbook.data.db.PickerRow
import app.liftbook.data.db.SetLogEntity
import app.liftbook.data.model.Equipment
import app.liftbook.data.model.Muscle
import app.liftbook.data.model.MuscleGroup
import app.liftbook.data.model.SetType
import app.liftbook.data.roundDots
import app.liftbook.ui.displayText
import java.net.URLEncoder
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

@Immutable
data class SetUi(
    val index: Int,
    val type: SetType,
    val weightGrams: Int?,
    val reps: Int?,
    val logId: Long?,
    /** The prefilled values (last time, or the set above), which a long-press goes back to. */
    val prefillWeightGrams: Int? = null,
    val prefillReps: Int? = null,
    val skipped: Boolean = false,
) {
    val done: Boolean get() = logId != null
}

@Immutable
data class ExerciseUi(
    /** Stable across reorders: the exercise and which occurrence of it this is. */
    val key: String,
    val exerciseId: Long,
    val position: Int,
    val name: String,
    val muscles: String,
    val group: MuscleGroup,
    val primaryMuscles: List<Muscle>,
    val secondaryMuscles: List<Muscle>,
    val target: String,
    val doneCount: Int,
    val sets: List<SetUi>,
    /** Previous session summary, or null the first time. */
    val lastTime: String?,
    val plates: String?,
    val note: String?,
    val incrementGrams: Int,
    val equipment: Equipment,
    /** Empty bar for the plate hint, null for non-bar exercises. */
    val barGrams: Int?,
    val barOverride: Int?,
    val repMin: Int,
    val repMax: Int,
    val howToUrl: String,
    /** Every open set has values, so one tap can log them all. */
    val canLogAll: Boolean,
    /** Advice imported from an AI reply, shown on today's and later pages. */
    val focus: FocusRow? = null,
    val skipped: Boolean = false,
) {
    /** Sets that aren't skipped. */
    val activeCount: Int get() = sets.count { !it.skipped }
}

@Immutable
data class PageUi(
    val page: WorkoutPage,
    val feel: Int?,
    val exercises: List<ExerciseUi>,
)

@Immutable
data class WorkoutUiState(
    val loaded: Boolean = false,
    val today: LocalDate = LocalDate.now(),
    val pages: List<WorkoutPage> = emptyList(),
    /** Program days, for the header dots and the day picker. */
    val days: List<DayUi> = emptyList(),
    /** Header dots for each page, aligned with [pages]. */
    val dots: List<RoundDotsUi> = emptyList(),
    /** The page the pager opens on: today's stored workout, else the first open day. */
    val todayIndex: Int = 0,
)

@Immutable
data class DayUi(val id: Long, val name: String)

/** A change that can be taken back from the snackbar. */
class UndoEvent(val kind: Kind, val exerciseName: String, internal val undo: suspend () -> Unit) {
    enum class Kind { Logged, Removed, Swapped, Added, FocusDismissed }
}

/** Values typed or swiped on a set that isn't logged yet. */
private data class Draft(val weightGrams: Int?, val reps: Int?)

private data class DraftKey(val date: LocalDate, val workoutPosition: Int, val dayId: Long?, val exercisePosition: Int, val set: Int)

class WorkoutViewModel(
    private val repository: WorkoutRepository,
    private val transfer: TransferRepository,
    private val plates: Flow<List<Int>> = flowOf(DefaultPlatesGrams),
) : ViewModel() {
    private val drafts = MutableStateFlow<Map<DraftKey, Draft>>(emptyMap())
    private val pageFlows = HashMap<String, StateFlow<PageUi?>>()
    private val latest = HashMap<String, PageData>()
    // Writes run one at a time, so a fast double tap can't log or materialize twice.
    private val writes = Mutex()
    private val undoEvents = Channel<UndoEvent>(Channel.BUFFERED)
    // Kept here, not in the page, so an open exercise stays open across a trip to another tab.
    private val expandedByPage = HashMap<Pair<LocalDate, Int>, SnapshotStateList<String>>()

    fun expanded(page: WorkoutPage): SnapshotStateList<String> =
        expandedByPage.getOrPut(page.date to page.position) { mutableStateListOf() }
    val undo: Flow<UndoEvent> = undoEvents.receiveAsFlow()

    val state: StateFlow<WorkoutUiState> =
        combine(
            repository.pages { LocalDate.now() },
            repository.doneWorkouts(),
            repository.activeDays(),
        ) { pages, done, days ->
            val doneIds = done.mapTo(HashSet()) { it.id }
            val dayIds = days.map { it.id }
            val dots = roundDots(
                dayIds,
                pages.map { page ->
                    when (page) {
                        is WorkoutPage.Saved -> page.dayId to (page.workoutId in doneIds)
                        is WorkoutPage.Planned -> page.dayId to false
                    }
                },
            )
            WorkoutUiState(
                loaded = true,
                today = LocalDate.now(),
                pages = pages,
                days = days.map { DayUi(it.id, it.name) },
                dots = dots,
                todayIndex = pages.indexOfLast { it is WorkoutPage.Saved && it.date == LocalDate.now() }
                    .takeIf { it >= 0 }
                    ?: pages.indexOfFirst { it is WorkoutPage.Planned }.takeIf { it >= 0 }
                    ?: pages.lastIndex,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), WorkoutUiState())

    private val focus = transfer.activeFocus(Instant.now())
        .map { rows -> rows.associateBy { it.exerciseId } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    fun page(page: WorkoutPage): StateFlow<PageUi?> = pageFlows.getOrPut(page.cacheKey) {
        val showFocus = !page.date.isBefore(LocalDate.now())
        combine(repository.page(page), drafts, if (showFocus) focus else flowOf(emptyMap()), plates) { data, drafts, focus, plates ->
            latest[page.cacheKey] = data
            data.toUi(drafts, focus, plates)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    }

    /** Swiped or typed values: updates a logged set in place, otherwise keeps them as a draft. */
    fun setValues(page: WorkoutPage, exercise: Int, set: SetUi, weightGrams: Int?, reps: Int?) {
        val logId = set.logId
        if (logId != null) {
            write { repository.updateSet(logId, weightGrams ?: 0, reps ?: 0) }
        } else {
            drafts.update { it + (page.draftKey(exercise, set.index) to Draft(weightGrams, reps)) }
        }
    }

    /** ✓ on a set: logs it, or un-logs a done set (its values stay as a draft). */
    fun toggleSet(page: WorkoutPage, exercise: Int, set: SetUi) {
        val logId = set.logId
        if (logId != null) {
            drafts.update { it + (page.draftKey(exercise, set.index) to Draft(set.weightGrams, set.reps)) }
            write { repository.deleteSets(listOf(logId)) }
            return
        }
        val weight = set.weightGrams ?: return
        val reps = set.reps ?: return
        write {
            val ex = workoutExercise(page, exercise) ?: return@write
            repository.logSets(listOf(ex.log(set.index, set.type, weight, reps)))
            drafts.update { it - page.draftKey(exercise, set.index) }
        }
    }

    /** Logs every open set of an exercise with its shown values. */
    fun logAll(page: WorkoutPage, exercise: ExerciseUi) {
        if (!exercise.canLogAll) return
        val open = exercise.sets.filter { !it.done && !it.skipped }
        write {
            val ex = workoutExercise(page, exercise.position) ?: return@write
            val ids = repository.logSets(open.map { ex.log(it.index, it.type, it.weightGrams!!, it.reps!!) })
            drafts.update { d -> d - open.map { page.draftKey(exercise.position, it.index) }.toSet() }
            undoEvents.send(UndoEvent(UndoEvent.Kind.Logged, exercise.name) { repository.deleteSets(ids) })
        }
    }

    /** One more set below [after], with the same values, for this workout only. */
    fun addSet(page: WorkoutPage, exercise: Int, after: SetUi) {
        val index = after.index + 1
        write {
            val ex = workoutExercise(page, exercise) ?: return@write
            repository.addSet(ex.id, ex.setTypes, ex.skippedSets, index, after.type)
            drafts.update { d ->
                d.shifted(page, exercise, from = index, delta = 1) +
                    (page.draftKey(exercise, index) to Draft(after.weightGrams, after.reps))
            }
        }
    }

    /** Skips the exercise this time, or brings it back. */
    fun toggleSkip(page: WorkoutPage, exercise: ExerciseUi) {
        write {
            val ex = workoutExercise(page, exercise.position) ?: return@write
            repository.setSkipped(ex.id, !exercise.skipped)
        }
    }

    /** Skips one set this time, or brings it back; a done set is un-logged first, keeping its values. */
    fun toggleSetSkip(page: WorkoutPage, exercise: Int, set: SetUi) {
        write {
            val ex = workoutExercise(page, exercise) ?: return@write
            set.logId?.let {
                drafts.update { d -> d + (page.draftKey(exercise, set.index) to Draft(set.weightGrams, set.reps)) }
                repository.deleteSets(listOf(it))
            }
            repository.setSkippedSets(ex.id, ex.skippedSets xor (1 shl set.index))
        }
    }

    val picker: StateFlow<List<PickerRow>> =
        repository.pickerRows().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Later workouts follow the template, so only today and later can change it. */
    fun canEditFollowing(page: WorkoutPage): Boolean = !page.date.isBefore(LocalDate.now())

    fun defaultScope(page: WorkoutPage): EditScope =
        if (canEditFollowing(page)) EditScope.Following else EditScope.ThisWorkout

    /** A change to the exercise list; [kind] adds an undo snackbar naming [name]. */
    fun edit(page: WorkoutPage, edit: PlanEdit, scope: EditScope, kind: UndoEvent.Kind? = null, name: String = "") {
        write {
            val data = latest[page.cacheKey] ?: return@write
            val snapshot = repository.edit(page, data.exercises, edit, scope)
            // Drafts are keyed by position, which a structural change shifts.
            if (edit !is PlanEdit.Update) {
                drafts.update { d -> d.filterKeys { it.date != page.date || it.workoutPosition != page.position } }
            }
            if (kind != null) undoEvents.send(UndoEvent(kind, name) { repository.undo(snapshot) })
        }
    }

    /** Saves the edit sheet: the plan row, plus the exercise's own swipe step and bar. */
    fun saveExercise(page: WorkoutPage, exercise: ExerciseUi, update: PlanEdit.Update, scope: EditScope, incrementGrams: Int, barGrams: Int?) {
        write {
            if (incrementGrams != exercise.incrementGrams || barGrams != exercise.barOverride) {
                repository.updateExerciseWeights(exercise.exerciseId, incrementGrams, barGrams)
            }
        }
        edit(page, update, scope)
    }

    fun setFeel(page: WorkoutPage, feel: Int) {
        write {
            val (workoutId, _) = materialized(page) ?: return@write
            repository.setFeel(workoutId, feel)
        }
    }

    fun dismissFocus(note: FocusRow, name: String) {
        write {
            transfer.dismissFocus(note.id)
            undoEvents.send(UndoEvent(UndoEvent.Kind.FocusDismissed, name) { transfer.restoreFocus(note.id) })
        }
    }

    fun undo(event: UndoEvent) {
        write { event.undo() }
    }

    private fun write(block: suspend () -> Unit) {
        viewModelScope.launch { writes.withLock { block() } }
    }

    private suspend fun materialized(page: WorkoutPage): Pair<Long, List<Long>>? {
        val data = latest[page.cacheKey] ?: return null
        return repository.materialize(page, data.exercises)
    }

    /** The stored copy of the exercise at [position], creating the workout on first write. */
    private suspend fun workoutExercise(page: WorkoutPage, position: Int): StoredExercise? {
        val data = latest[page.cacheKey] ?: return null
        val index = data.exercises.indexOfFirst { it.position == position }
        if (index < 0) return null
        val (_, ids) = repository.materialize(page, data.exercises)
        val ex = data.exercises[index]
        return StoredExercise(ids[index], ex.exerciseId, ex.setTypes, ex.skippedSets)
    }

    private class StoredExercise(val id: Long, val exerciseId: Long, val setTypes: List<SetType>, val skippedSets: Int) {
        fun log(index: Int, type: SetType, weightGrams: Int, reps: Int) = SetLogEntity(
            workoutExerciseId = id,
            exerciseId = exerciseId,
            position = index,
            weightGrams = weightGrams,
            reps = reps,
            type = type,
            completedAt = Instant.now(),
        )
    }

    private fun Map<DraftKey, Draft>.shifted(page: WorkoutPage, exercise: Int, from: Int, delta: Int): Map<DraftKey, Draft> =
        entries.associate { (k, v) ->
            val moves = k.date == page.date && k.workoutPosition == page.position && k.exercisePosition == exercise && k.set >= from
            (if (moves) k.copy(set = k.set + delta) else k) to v
        }

    private fun PageData.toUi(drafts: Map<DraftKey, Draft>, focus: Map<Long, FocusRow>, plates: List<Int>): PageUi {
        val logsByExercise = logs.groupBy { it.workoutExerciseId }
        val previousByExercise = previous.groupBy { it.exerciseId }
        return PageUi(
            page = page,
            feel = feel,
            exercises = exercises.map { ex ->
                val logged = ex.workoutExerciseId?.let { logsByExercise[it] }.orEmpty().associateBy { it.position }
                val prev = previousByExercise[ex.exerciseId].orEmpty()
                var above: SetUi? = null
                // A value changed today carries down to the untouched sets below it: what was just lifted
                // beats what was lifted last time.
                var carryWeight: Int? = null
                var carryReps: Int? = null
                val sets = ex.setTypes.mapIndexed { i, type ->
                    val log = logged[i]
                    val draft = drafts[page.draftKey(ex.position, i)]
                    val last = prev.getOrNull(i) ?: prev.lastOrNull()
                    // An extra set or a first session falls back to the set above it.
                    val prefillWeight = last?.weightGrams ?: above?.weightGrams
                    val prefillReps = last?.reps ?: above?.reps
                    val touched = log != null || draft != null
                    SetUi(
                        index = i,
                        type = type,
                        weightGrams = log?.weightGrams ?: draft?.weightGrams ?: carryWeight ?: prefillWeight,
                        reps = log?.reps ?: draft?.reps ?: carryReps ?: prefillReps,
                        logId = log?.id,
                        prefillWeightGrams = prefillWeight,
                        prefillReps = prefillReps,
                        skipped = ex.skippedSets and (1 shl i) != 0,
                    ).also {
                        above = it
                        if (touched) {
                            carryWeight = it.weightGrams.takeIf { w -> w != prefillWeight }
                            carryReps = it.reps.takeIf { r -> r != prefillReps }
                        }
                    }
                }
                val open = sets.filter { !it.done && !it.skipped }
                val current = open.firstOrNull() ?: sets.lastOrNull()
                val occurrence = exercises.take(exercises.indexOf(ex)).count { it.exerciseId == ex.exerciseId }
                val bar = ex.barGrams ?: barGrams(ex.equipment)
                ExerciseUi(
                    key = "${ex.exerciseId}-$occurrence",
                    exerciseId = ex.exerciseId,
                    position = ex.position,
                    name = ex.name,
                    muscles = ex.primaryMuscles.displayText(),
                    group = ex.primaryMuscles.first().group,
                    primaryMuscles = ex.primaryMuscles,
                    secondaryMuscles = ex.secondaryMuscles,
                    target = ex.target(),
                    doneCount = sets.count { it.done },
                    sets = sets,
                    lastTime = prev.takeIf { it.isNotEmpty() }?.let { p -> setsSummary(p.map { SetValues(it.weightGrams, it.reps) }) },
                    plates = bar?.let { b -> current?.weightGrams?.let { platesPerSide(it, b, plates) } },
                    note = ex.note,
                    incrementGrams = ex.incrementGrams,
                    equipment = ex.equipment,
                    barGrams = bar,
                    barOverride = ex.barGrams,
                    repMin = ex.repMin,
                    repMax = ex.repMax,
                    howToUrl = ex.howToUrl ?: videoSearch(ex.name),
                    canLogAll = open.isNotEmpty() && open.all { it.weightGrams != null && it.reps != null },
                    focus = focus[ex.exerciseId],
                    skipped = ex.skipped,
                )
            },
        )
    }
}

private val WorkoutPage.cacheKey: String
    get() = when (this) {
        is WorkoutPage.Saved -> "s$workoutId"
        is WorkoutPage.Planned -> "p$date-$dayId"
    }

/** Survives a plan becoming a stored workout, so the page isn't rebuilt on the first ✓. */
internal val WorkoutPage.pagerKey: String
    get() = when (this) {
        is WorkoutPage.Saved -> "$date-$position-$dayId"
        is WorkoutPage.Planned -> "$date-$position-$dayId"
    }

private val WorkoutPage.dayId: Long?
    get() = when (this) {
        is WorkoutPage.Saved -> dayId
        is WorkoutPage.Planned -> dayId
    }

private fun WorkoutPage.draftKey(exercise: Int, set: Int) = DraftKey(date, position, dayId, exercise, set)

internal fun PageExercise.target(): String = "${setTypes.size} × ${repRange(repMin, repMax)}"

internal fun repRange(min: Int, max: Int): String = if (min == max) "$min" else "$min–$max"

private fun videoSearch(name: String): String =
    "https://www.youtube.com/results?search_query=" + URLEncoder.encode("$name proper form", Charsets.UTF_8)
