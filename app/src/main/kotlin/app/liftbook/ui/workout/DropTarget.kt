package app.liftbook.ui.workout

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import app.liftbook.ui.components.ExerciseDrag
import app.liftbook.ui.components.LocalExerciseDrag
import app.liftbook.ui.theme.LiftbookColors

private const val GapKey = "drop-gap"
private val GapHeight = 76.dp

/** Where a carried exercise would land on a workout page. */
@Stable
internal class DropTarget(
    private val list: LazyListState,
    private val drag: ExerciseDrag,
    private val active: () -> Boolean,
    private val keys: () -> List<String>,
) {
    var top by mutableFloatStateOf(0f)

    /** Insert before this exercise index (the list size appends); null when nothing is carried here. */
    val index: Int? by derivedStateOf {
        if (!active() || drag.item == null) return@derivedStateOf null
        // Item offsets start below the list's top padding (the header area).
        val y = drag.position.y - top + list.layoutInfo.viewportStartOffset
        val ordinal = keys().withIndex().associate { (i, k) -> k to i }
        val items = list.layoutInfo.visibleItemsInfo
        val gap = items.firstOrNull { it.key == GapKey }
        // Measured without the gap, so the gap opening doesn't move the answer.
        val rows = items.mapNotNull { info ->
            val i = ordinal[info.key] ?: return@mapNotNull null
            val shift = if (gap != null && gap.offset < info.offset) gap.size else 0
            i to (info.offset - shift + info.size / 2f)
        }
        if (rows.isEmpty()) return@derivedStateOf keys().size
        rows.firstOrNull { it.second > y }?.first ?: (rows.last().first + 1)
    }

    val modifier: Modifier = Modifier.onGloballyPositioned { top = it.positionInRoot().y }
}

@Composable
internal fun rememberDropTarget(list: LazyListState, active: Boolean, keys: List<String>): DropTarget {
    val drag = LocalExerciseDrag.current
    val isActive by rememberUpdatedState(active)
    val currentKeys by rememberUpdatedState(keys)
    val target = remember(list, drag) { DropTarget(list, drag, { isActive }, { currentKeys }) }
    val edge = with(LocalDensity.current) { 96.dp.toPx() }
    val carrying = active && drag.item != null
    // Near the top or bottom of the list, scroll so every slot can be reached.
    LaunchedEffect(carrying) {
        while (carrying && drag.item != null) {
            val info = list.layoutInfo
            val y = drag.position.y - target.top
            val top = info.beforeContentPadding + edge
            val bottom = info.viewportSize.height - info.afterContentPadding - edge
            val speed = when {
                y < top -> -(top - y) / 6f
                y > bottom -> (y - bottom) / 6f
                else -> 0f
            }
            if (speed != 0f) list.scrollBy(speed)
            withFrameNanos { }
        }
    }
    return target
}

internal fun LazyListScope.dropGap() {
    item(key = GapKey, contentType = 2) {
        Box(
            Modifier
                .animateItem()
                .fillMaxWidth()
                .height(GapHeight)
                .padding(vertical = 4.dp)
                .clip(ExpandedCardShape)
                .background(LiftbookColors.GlassOverlay),
        )
    }
}
