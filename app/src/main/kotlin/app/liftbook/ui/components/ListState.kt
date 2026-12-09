package app.liftbook.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable

/**
 * List state that composes and measures a full screen of rows ahead during idle time. At 120 Hz,
 * rows composed inside a fling frame (mostly text measure) were the slowest frames.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun rememberPrefetchingListState(): LazyListState =
    rememberLazyListState(cacheWindow = LazyLayoutCacheWindow(aheadFraction = 1f, behindFraction = 0.5f))
