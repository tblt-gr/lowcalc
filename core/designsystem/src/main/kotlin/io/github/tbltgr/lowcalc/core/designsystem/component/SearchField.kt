package io.github.tbltgr.lowcalc.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import io.github.tbltgr.lowcalc.core.designsystem.R
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme

/** A one line search, with [placeholder] while empty and a button to clear it otherwise. */
@Composable
fun SearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    clearLabel: String,
    modifier: Modifier = Modifier,
) {
    val colors = LowCalcTheme.colors
    val shape = LowCalcTheme.shapes.control
    val focus = LocalFocusManager.current
    val input = rememberSyncedText(query)
    val report by rememberUpdatedState(onQueryChange)
    BasicTextField(
        state = input.field,
        modifier = modifier.fillMaxWidth(),
        // Sees what the user types, not what the caller sets.
        inputTransformation = InputTransformation { input.report(asCharSequence().toString(), report) },
        lineLimits = TextFieldLineLimits.SingleLine,
        textStyle = LowCalcTheme.typography.bodyRegular.copy(color = colors.textPrimary),
        cursorBrush = SolidColor(colors.accent),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        // The results follow each letter: the key only puts the keyboard away.
        onKeyboardAction = { focus.clearFocus() },
        decorator = { textField ->
            Row(
                modifier =
                    Modifier
                        .clip(shape)
                        .background(colors.surface)
                        .border(LowCalcTheme.sizes.hairline, colors.hairline, shape)
                        .heightIn(min = LowCalcTheme.sizes.touchTarget)
                        .padding(start = LowCalcTheme.spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_search),
                    contentDescription = null,
                    modifier = Modifier.size(LowCalcTheme.sizes.icon),
                    tint = colors.textSecondary,
                )
                Box(
                    Modifier
                        .weight(1f)
                        .padding(horizontal = LowCalcTheme.spacing.xs, vertical = LowCalcTheme.spacing.sm),
                ) {
                    if (input.field.text.isEmpty()) {
                        Text(
                            text = placeholder,
                            color = colors.textMuted,
                            style = LowCalcTheme.typography.bodyRegular,
                        )
                    }
                    textField()
                }
                if (input.field.text.isNotEmpty()) {
                    ClearButton(
                        label = clearLabel,
                        onClick = {
                            input.field.clearText()
                            input.report("", report)
                        },
                    )
                }
            }
        },
    )
}

@Composable
private fun ClearButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier =
            modifier
                .size(LowCalcTheme.sizes.touchTarget)
                .clip(LowCalcTheme.shapes.control)
                .clickable(role = Role.Button, onClick = onClick)
                .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_x),
            contentDescription = null,
            modifier = Modifier.size(LowCalcTheme.sizes.icon),
            tint = LowCalcTheme.colors.textSecondary,
        )
    }
}
