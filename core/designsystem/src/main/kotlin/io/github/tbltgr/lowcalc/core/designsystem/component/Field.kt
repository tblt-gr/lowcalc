package io.github.tbltgr.lowcalc.core.designsystem.component

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.ImeAction
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme

/**
 * How much a field takes, far above what any value needs, so that what is kept to be restored stays small. A
 * longer paste is cut in words, and refused whole in a figure, which a cut would turn into another.
 */
internal const val MAX_TYPED_LENGTH = 1_000

/** Marks, for the tests, the room the text of a field is drawn in. */
const val FIGURE_INPUT_TAG = "figure_input"

/** What is drawn and said around what is typed. */
internal data class FieldDecoration(
    val label: String,
    val spokenLabel: String = label,
    @DrawableRes val icon: Int? = null,
    val unit: FieldUnit? = null,
    val placeholder: String? = null,
    val error: String? = null,
    /** With false, [label] is not written, and the box is narrow. TalkBack still reads [spokenLabel]. */
    val showLabel: Boolean = true,
)

/**
 * A field of a form: its label, what is typed in a box, and under it what is wrong. The whole of it takes a
 * touch, and TalkBack reads it as one. While it has the focus it stays in view, error included. [onNext] is
 * what the key "Next" of the keyboard does, in place of going to what follows. [frame] places the field among
 * what goes with it, above the error, all of which then stays in view; [inputModifier] is for the field alone.
 */
@Composable
internal fun Field(
    value: String,
    onValueChange: (String) -> Unit,
    decoration: FieldDecoration,
    keyboard: KeyboardOptions,
    lines: TextFieldLineLimits,
    modifier: Modifier = Modifier,
    inputModifier: Modifier = Modifier,
    onNext: (() -> Unit)? = null,
    refusesTooLong: Boolean = false,
    frame: @Composable (input: @Composable () -> Unit) -> Unit = { it() },
) {
    val colors = LowCalcTheme.colors
    val input = rememberSyncedText(value)
    val report by rememberUpdatedState(onValueChange)
    var focused by remember { mutableStateOf(false) }
    // The focus of the input alone: what the frame holds beside it does not light its outline.
    Column(modifier.keptInView(focused, decoration.error)) {
        frame {
            BasicTextField(
                state = input.field,
                modifier =
                    inputModifier
                        .onFocusChanged { focused = it.hasFocus }
                        .fillMaxWidth()
                        .semantics { decoration.error?.let { error(it) } },
                // Sees what the user types, not what the caller sets.
                inputTransformation =
                    InputTransformation {
                        for (index in length - 1 downTo 0) {
                            if (charAt(index) == '\n') replace(index, index + 1, " ")
                        }
                        if (refusesTooLong && length > MAX_TYPED_LENGTH) {
                            // The caret and the selection come back with the text.
                            revertAllChanges()
                        } else {
                            cut(MAX_TYPED_LENGTH)
                            input.report(asCharSequence().toString(), report)
                        }
                    },
                lineLimits = lines,
                textStyle = LowCalcTheme.typography.bodyRegular.copy(color = colors.textPrimary),
                cursorBrush = SolidColor(colors.accent),
                keyboardOptions = keyboard,
                onKeyboardAction = { default ->
                    if (onNext != null && keyboard.imeAction == ImeAction.Next) onNext() else default()
                },
                decorator = { textField ->
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(LowCalcTheme.spacing.xxs),
                    ) {
                        if (decoration.showLabel) FieldLabel(decoration)
                        FieldBox(
                            decoration,
                            empty = input.field.text.isEmpty(),
                            focused = focused,
                            textField = textField,
                        )
                    }
                },
            )
        }
        FieldError(decoration.error, decoration.spokenLabel)
    }
}

/** Keeps the first [length] characters, never the half of one. */
internal fun TextFieldBuffer.cut(length: Int) {
    if (this.length <= length) return
    val end = if (charAt(length - 1).isHighSurrogate()) length - 1 else length
    replace(end, this.length, "")
}

@Composable
private fun FieldLabel(
    decoration: FieldDecoration,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(LowCalcTheme.spacing.xxs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        decoration.icon?.let {
            Icon(
                painter = painterResource(it),
                // The label beside it says the same.
                contentDescription = null,
                modifier = Modifier.size(with(LocalDensity.current) { LowCalcTheme.sizes.figureIcon.toDp() }),
                tint = LowCalcTheme.colors.textSecondary,
            )
        }
        Text(
            text = decoration.label,
            modifier = Modifier.spokenAs(decoration.spokenLabel, decoration.label),
            color = LowCalcTheme.colors.textSecondary,
            style = LowCalcTheme.typography.label,
        )
    }
}

@Composable
private fun FieldBox(
    decoration: FieldDecoration,
    empty: Boolean,
    focused: Boolean,
    modifier: Modifier = Modifier,
    textField: @Composable () -> Unit,
) {
    val colors = LowCalcTheme.colors
    val shape = LowCalcTheme.shapes.control
    val line =
        when {
            decoration.error != null -> colors.destructive
            focused -> colors.accent
            else -> colors.hairline
        }
    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(shape)
                .background(colors.surface)
                .border(LowCalcTheme.sizes.hairline, line, shape)
                .heightIn(min = LowCalcTheme.sizes.touchTarget)
                .padding(
                    horizontal =
                        if (decoration.showLabel) LowCalcTheme.spacing.sm else LowCalcTheme.spacing.xxs,
                ),
        contentAlignment = Alignment.CenterStart,
    ) {
        // Nothing to see: the name TalkBack reads, which no label carries. It has a size, or TalkBack would not get
        // it.
        if (!decoration.showLabel) {
            Spacer(
                Modifier
                    .size(LowCalcTheme.sizes.hairline)
                    .clearAndSetSemantics { text = AnnotatedString(decoration.spokenLabel) },
            )
        }
        Row(
            horizontalArrangement =
                Arrangement.spacedBy(
                    if (decoration.showLabel) LowCalcTheme.spacing.xs else LowCalcTheme.spacing.xxs,
                ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.weight(1f).padding(vertical = LowCalcTheme.spacing.sm).testTag(FIGURE_INPUT_TAG),
            ) { textField() }
            decoration.unit?.let {
                Text(
                    text = it.symbol,
                    modifier = Modifier.spokenAs(it.spoken, it.symbol),
                    color = colors.textSecondary,
                    style = LowCalcTheme.typography.bodyRegular,
                )
            }
        }
        // Composed after the unit, so that TalkBack says what is unknown once it has said in what.
        if (empty && decoration.placeholder != null) {
            Text(
                text = decoration.placeholder,
                color = colors.textMuted,
                style = LowCalcTheme.typography.bodyRegular,
            )
        }
    }
}

/** Has TalkBack read [spoken] where [written] is on screen. */
private fun Modifier.spokenAs(
    spoken: String,
    written: String,
) = if (spoken == written) this else clearAndSetSemantics { text = AnnotatedString(spoken) }
