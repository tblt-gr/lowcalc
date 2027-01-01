package io.github.tbltgr.lowcalc.core.designsystem.component

import androidx.annotation.DrawableRes
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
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
 * [spokenLabel] is what TalkBack reads when the label alone would not say what the figure is.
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
) {
    Field(
        value = value,
        onValueChange = onValueChange,
        decoration = FieldDecoration(label, spokenLabel, icon, unit, placeholder, error),
        keyboard = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = imeAction),
        lines = TextFieldLineLimits.SingleLine,
        modifier = modifier,
    )
}

/**
 * A field for words, such as a name. A long text wraps and the field grows; a line break, typed or pasted, is
 * a space. The key of the keyboard goes on to the next field.
 */
@Composable
fun EntryField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    error: String? = null,
) {
    Field(
        value = value,
        onValueChange = onValueChange,
        decoration = FieldDecoration(label, error = error),
        keyboard =
            KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Next),
        lines = TextFieldLineLimits.MultiLine(),
        modifier = modifier,
    )
}
