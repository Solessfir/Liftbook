package app.liftbook.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.graphics.Color
import app.liftbook.data.model.MuscleGroup

object LiftbookColors {
    val Background = Color(0xFF0E0E0F)
    val Surface1 = Color(0xFF18181A)
    val Surface2 = Color(0xFF1F1F21)
    val Surface3 = Color(0xFF28282B)
    val Outline = Color(0xFF4A4A4F)
    val OutlineVariant = Color(0xFF38383B)
    val Text = Color(0xFFECECEE)
    val TextSecondary = Color(0xFFA8A8AD)
    /** Darkest grey that still meets 4.5:1 for text on the background. */
    val TextTertiary = Color(0xFF8E8E93)
    /** Near-white, only for small state marks (done check, selected tab glyph). */
    val Mark = Color(0xFFF2F2F2)
    val Tonal = Color(0xFF48484D)

    // Desaturated, so the session button reads as state without turning the bar into a traffic light.
    val Go = Color(0xFF86BC92)
    val Halt = Color(0xFFD9827B)
    val Primary = Color(0xFFC9C9CE)
    val OnPrimary = Color(0xFF111113)

    /** Glass layers: translucent base over blurred content, inner surfaces as white overlays. */
    val Glass = Color(0xB8202023)
    val GlassHeader = Color(0xB80E0E0F)
    val GlassOverlay = Color(0x0FFFFFFF)

    // Muted, CVD-checked hue per muscle group. Core has no hue on purpose.
    private val Legs = Color(0xFF5E97D0)
    private val Back = Color(0xFFC39553)
    private val Shoulders = Color(0xFF906EB5)
    private val Arms = Color(0xFF36ADA1)
    private val Chest = Color(0xFFAC5859)

    fun muscle(group: MuscleGroup): Color = when (group) {
        MuscleGroup.Legs -> Legs
        MuscleGroup.Back -> Back
        MuscleGroup.Shoulders -> Shoulders
        MuscleGroup.Arms -> Arms
        MuscleGroup.Chest -> Chest
        MuscleGroup.Core -> TextTertiary
    }
}

internal val LiftbookColorScheme = darkColorScheme(
    primary = LiftbookColors.Primary,
    onPrimary = LiftbookColors.OnPrimary,
    primaryContainer = LiftbookColors.Tonal,
    onPrimaryContainer = LiftbookColors.Text,
    secondary = LiftbookColors.Primary,
    onSecondary = LiftbookColors.OnPrimary,
    secondaryContainer = LiftbookColors.Tonal,
    onSecondaryContainer = LiftbookColors.Text,
    tertiary = LiftbookColors.Primary,
    onTertiary = LiftbookColors.OnPrimary,
    background = LiftbookColors.Background,
    onBackground = LiftbookColors.Text,
    surface = LiftbookColors.Background,
    onSurface = LiftbookColors.Text,
    surfaceVariant = LiftbookColors.Surface3,
    onSurfaceVariant = LiftbookColors.TextSecondary,
    surfaceContainerLowest = LiftbookColors.Background,
    surfaceContainerLow = LiftbookColors.Surface1,
    surfaceContainer = LiftbookColors.Surface1,
    surfaceContainerHigh = LiftbookColors.Surface2,
    surfaceContainerHighest = LiftbookColors.Surface3,
    inverseSurface = LiftbookColors.Text,
    inverseOnSurface = LiftbookColors.OnPrimary,
    outline = LiftbookColors.Outline,
    outlineVariant = LiftbookColors.OutlineVariant,
    scrim = Color.Black,
)
