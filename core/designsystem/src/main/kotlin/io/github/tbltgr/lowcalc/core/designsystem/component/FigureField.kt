package io.github.tbltgr.lowcalc.core.designsystem.component

import androidx.annotation.DrawableRes
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType

/** The unit of a figure: [symbol] is written, [spoken] is what TalkBack reads in its place. */
data class FieldUnit(
    val symbol: String,
    val spoken: String,
)

/**
 * A field for a figure, typed on the decimal keyboard, with its [unit] and, while it is empty, [placeholder].
 * [spokenLabel] is what TalkBack reads when the label alone would not say what the figure is. With [onNext],
 * the key "Next" of the keyboard calls it rather than go to what follows.
 */
@Composable
fun FigureField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    unit: FieldUnit,
    placeholder: String,
    modifier: Modifier = Modifier,
    spokenLabel: String = label,
    @DrawableRes icon: Int? = null,
    error: String? = null,
    imeAction: ImeAction = ImeAction.Next,
    onNext: (() -> Unit)? = null,
) {
    Field(
        value = value,
        onValueChange = onValueChange,
        decoration = FieldDecoration(label, spokenLabel, icon, unit, placeholder, error),
        keyboard = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = imeAction),
        lines = TextFieldLineLimits.SingleLine,
        modifier = modifier,
        onNext = onNext,
        refusesTooLong = true,
    )
}

/**
 * A field for words, such as a name. A long text wraps and the field grows; a line break that is pasted is a
 * space. Neither Tab nor Enter is written: Tab goes to what follows, or back with Shift, and Enter does what the
 * key "Next" of the keyboard does, which is [onNext] when there is one.
 */
@Composable
fun EntryField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    error: String? = null,
    onNext: (() -> Unit)? = null,
) {
    val focus = LocalFocusManager.current
    Field(
        value = value,
        onValueChange = onValueChange,
        decoration = FieldDecoration(label, error = error),
        keyboard =
            KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Next),
        lines = TextFieldLineLimits.MultiLine(),
        // Before the field sees the key, which it would write.
        modifier =
            modifier.onPreviewKeyEvent { event ->
                val enter = event.key == Key.Enter || event.key == Key.NumPadEnter
                if (event.key != Key.Tab && !enter) return@onPreviewKeyEvent false
                if (event.type == KeyEventType.KeyDown) {
                    when {
                        enter && onNext != null -> onNext()
                        event.key == Key.Tab && event.isShiftPressed -> focus.moveFocus(FocusDirection.Previous)
                        else -> focus.moveFocus(FocusDirection.Next)
                    }
                }
                true
            },
        onNext = onNext,
    )
}
