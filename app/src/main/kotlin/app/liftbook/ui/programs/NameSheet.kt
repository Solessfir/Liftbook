package app.liftbook.ui.programs

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.selectAll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.unit.dp
import app.liftbook.ui.components.typingField
import app.liftbook.ui.theme.Dimens
import app.liftbook.ui.theme.LiftbookColors
import app.liftbook.ui.workout.BottomSheetOverlay
import app.liftbook.ui.workout.SheetButton
import app.liftbook.ui.workout.SheetTitle

/** A name to type, prefilled and selected so a new one replaces it in one go. */
@Composable
internal fun NameSheet(
    title: String,
    initial: String,
    confirm: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
    secondary: Pair<String, (String) -> Unit>? = null,
) {
    val name = rememberTextFieldState(initial)
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        name.edit { selectAll() }
        focus.requestFocus()
    }
    val text = { name.text.toString().trim().ifEmpty { initial } }
    BottomSheetOverlay(onDismiss) {
        SheetTitle(title)
        BasicTextField(
            state = name,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = LiftbookColors.Text),
            cursorBrush = SolidColor(LiftbookColors.Text),
            lineLimits = TextFieldLineLimits.SingleLine,
            onKeyboardAction = { onConfirm(text()) },
            modifier = Modifier.typingField()
                .focusRequester(focus)
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(LiftbookColors.GlassOverlay)
                .padding(horizontal = Dimens.Inset, vertical = 14.dp),
        )
        Spacer(Modifier.height(16.dp))
        secondary?.let { (label, action) ->
            SheetButton(label, primary = false) { action(text()) }
            Spacer(Modifier.height(8.dp))
        }
        SheetButton(confirm, primary = true) { onConfirm(text()) }
    }
}
