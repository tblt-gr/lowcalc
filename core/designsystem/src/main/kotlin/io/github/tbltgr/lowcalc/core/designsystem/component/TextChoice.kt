package io.github.tbltgr.lowcalc.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme

data class TextOption<T>(
    val value: T,
    val label: String,
    val enabled: Boolean = true,
)

/**
 * A value chosen among a few, side by side under [label], stacked when a word would not fit its share. The
 * chosen one is in the accent colour and underlined. None is while [selected] is null. Every tap is reported,
 * also on the chosen option. Asked for the focus, by a keyboard or to show its [error], it takes it.
 *
 * Give [clearLabel] when a tap on the chosen option clears the choice: a screen reader has no tap on a selected
 * radio button, and gets an action of that name in its place.
 */
@Composable
fun <T> TextChoice(
    label: String,
    options: List<TextOption<T>>,
    selected: T?,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    error: String? = null,
    clearLabel: String? = null,
) {
    val colors = LowCalcTheme.colors
    val shape = LowCalcTheme.shapes.control
    var focused by remember { mutableStateOf(false) }
    Column(modifier.keptInView(focused, error).onFocusChanged { focused = it.hasFocus }) {
        Text(
            text = label,
            modifier = Modifier.padding(bottom = LowCalcTheme.spacing.xxs),
            color = colors.textSecondary,
            style = LowCalcTheme.typography.label,
        )
        EvenRowOrStack(
            Modifier
                .fillMaxWidth()
                .clip(shape)
                // With nothing to choose, no more than its outline: it does not look like a field.
                .background(if (options.any { it.enabled }) colors.surface else colors.background)
                .border(LowCalcTheme.sizes.hairline, if (error == null) colors.hairline else colors.destructive, shape)
                .selectableGroup(),
        ) {
            options.forEach { option ->
                val chosen = option.value == selected
                Option(
                    option = option,
                    chosen = chosen,
                    onSelect = { onSelect(option.value) },
                    clearLabel = clearLabel.takeIf { chosen && option.enabled },
                )
            }
        }
        // In touch mode no option takes the focus: the error does, for TalkBack to read it.
        FieldError(error, label, Modifier.focusable())
    }
}

@Composable
private fun <T> Option(
    option: TextOption<T>,
    chosen: Boolean,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier,
    clearLabel: String? = null,
) {
    val colors = LowCalcTheme.colors
    val color =
        when {
            !option.enabled -> colors.textMuted
            chosen -> colors.accent
            else -> colors.textSecondary
        }
    val thickness = LowCalcTheme.sizes.indicator
    Box(
        modifier =
            modifier
                .clip(LowCalcTheme.shapes.control)
                .selectable(selected = chosen, enabled = option.enabled, role = Role.RadioButton, onClick = onSelect)
                .semantics {
                    if (clearLabel == null) return@semantics
                    customActions =
                        listOf(
                            CustomAccessibilityAction(clearLabel) {
                                onSelect()
                                true
                            },
                        )
                }.heightIn(min = LowCalcTheme.sizes.touchTarget)
                .padding(horizontal = LowCalcTheme.spacing.xxs, vertical = LowCalcTheme.spacing.sm),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = option.label,
            modifier =
                Modifier
                    .drawBehind {
                        if (!chosen) return@drawBehind
                        val height = thickness.toPx()
                        drawRect(color, Offset(0f, size.height - height), Size(size.width, height))
                    }.padding(bottom = LowCalcTheme.spacing.xxs),
            color = color,
            textAlign = TextAlign.Center,
            style = LowCalcTheme.typography.body,
        )
    }
}
