package app.liftbook.ui.theme

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.liftbook.ui.components.InstantIndication

/** Layout constants shared by every screen (see the visual rules in AGENTS.md). */
object Dimens {
    /** Screen edge to any container. */
    val Gutter = 8.dp
    /** Container edge to its content. */
    val Inset = 12.dp
    /** Screen edge to text: Gutter + Inset. */
    val Keyline = 20.dp
    val CardRadius = 24.dp
    val HeaderHeight = 56.dp
}

private val LiftbookTypography = Typography(
    titleLarge = TextStyle(fontSize = 24.sp, lineHeight = 30.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.2).sp),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    labelLarge = TextStyle(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium),
    labelMedium = TextStyle(fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold),
    labelSmall = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.SemiBold),
)

private val LiftbookShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(Dimens.CardRadius),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun LiftbookTheme(content: @Composable () -> Unit) {
    MaterialExpressiveTheme(
        colorScheme = LiftbookColorScheme,
        motionScheme = MotionScheme.expressive(),
        typography = LiftbookTypography,
        shapes = LiftbookShapes,
    ) {
        // No Surface at the root (the window already paints the background), so set the text color here.
        CompositionLocalProvider(
            LocalContentColor provides LiftbookColors.Text,
            LocalIndication provides InstantIndication,
            content = content,
        )
    }
}
