package app.liftbook.ui.components

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.liftbook.ui.nav.NavBarHeight
import app.liftbook.ui.nav.NavBarMargin
import app.liftbook.ui.theme.Dimens
import app.liftbook.ui.theme.LiftbookColors

/** Glass top bar; content scrolls underneath it. Text starts on the keyline. */
@Composable
fun GlassHeader(
    backdrop: Backdrop,
    modifier: Modifier = Modifier,
    endPadding: Dp = Dimens.Keyline,
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .glass(backdrop, RectangleShape, LiftbookColors.GlassHeader, blur = 24.dp)
            .windowInsetsPadding(WindowInsets.statusBars)
            .height(Dimens.HeaderHeight)
            .padding(start = Dimens.Keyline, end = endPadding),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

/** Padding for a scrolling list that runs under the glass header and the floating nav bar. */
@Composable
fun screenContentPadding(top: Dp = 4.dp): PaddingValues {
    val status = WindowInsets.statusBars.asPaddingValues()
    val nav = WindowInsets.navigationBars.asPaddingValues()
    val dir = LocalLayoutDirection.current
    return PaddingValues(
        start = Dimens.Gutter + status.calculateStartPadding(dir),
        end = Dimens.Gutter + status.calculateEndPadding(dir),
        top = status.calculateTopPadding() + Dimens.HeaderHeight + top,
        bottom = nav.calculateBottomPadding() + NavBarMargin + NavBarHeight + 16.dp,
    )
}
