package app.liftbook.ui.components

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalFocusManager

/** Where the text field being typed in sits, so a touch anywhere else can end the edit. */
class TypingField {
    var bounds: Rect? = null
}

val LocalTypingField = staticCompositionLocalOf { TypingField() }

/**
 * On the root: a touch outside the focused text field clears focus, which commits it like Done.
 * Compose keeps focus on a field until something else takes it, so without this the cursor stays.
 */
@Composable
fun Modifier.endTypingOnTouchOutside(field: TypingField): Modifier {
    val focus = LocalFocusManager.current
    return pointerInput(field) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val bounds = field.bounds ?: return@awaitEachGesture
            if (!bounds.contains(down.position)) focus.clearFocus()
        }
    }
}

private class FieldState {
    var focused = false
    var bounds: Rect? = null
}

/** Marks a text field for [endTypingOnTouchOutside]. */
@Composable
fun Modifier.typingField(): Modifier {
    val field = LocalTypingField.current
    val state = remember { FieldState() }
    return onGloballyPositioned {
        state.bounds = it.boundsInRoot()
        if (state.focused) field.bounds = state.bounds
    }.onFocusChanged {
        state.focused = it.isFocused
        if (it.isFocused) field.bounds = state.bounds else if (field.bounds == state.bounds) field.bounds = null
    }
}
