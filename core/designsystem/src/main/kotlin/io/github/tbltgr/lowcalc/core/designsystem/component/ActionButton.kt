package io.github.tbltgr.lowcalc.core.designsystem.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme

/** A button with its label, filled with [fill], that grows with what it says. */
@Composable
internal fun ActionButton(
    label: String,
    onClick: () -> Unit,
    fill: Color,
    content: Color,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    border: BorderStroke? = null,
) {
    Button(
        onClick = onClick,
        modifier = modifier.heightIn(min = LowCalcTheme.sizes.touchTarget),
        enabled = enabled,
        shape = LowCalcTheme.shapes.control,
        border = border,
        // Less than the default of Material, so that more labels fit side by side.
        contentPadding = PaddingValues(horizontal = LowCalcTheme.spacing.sm, vertical = LowCalcTheme.spacing.xs),
        colors =
            ButtonDefaults.buttonColors(
                containerColor = fill,
                contentColor = content,
                disabledContainerColor = LowCalcTheme.colors.track,
                disabledContentColor = LowCalcTheme.colors.textSecondary,
            ),
    ) {
        Text(text = label, textAlign = TextAlign.Center, style = LowCalcTheme.typography.body)
    }
}
