package io.github.tbltgr.lowcalc.core.designsystem.component

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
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
    @DrawableRes icon: Int? = null,
    tight: Boolean = false,
) {
    Button(
        onClick = onClick,
        modifier = modifier.heightIn(min = LowCalcTheme.sizes.touchTarget),
        enabled = enabled,
        shape = LowCalcTheme.shapes.control,
        border = border,
        // Less than the default of Material, so that more labels fit side by side.
        contentPadding =
            PaddingValues(
                horizontal = if (tight) LowCalcTheme.spacing.xxs else LowCalcTheme.spacing.sm,
                vertical = LowCalcTheme.spacing.xs,
            ),
        colors =
            ButtonDefaults.buttonColors(
                containerColor = fill,
                contentColor = content,
                disabledContainerColor = LowCalcTheme.colors.track,
                disabledContentColor = LowCalcTheme.colors.textSecondary,
            ),
    ) {
        if (icon != null) {
            Icon(
                painter = painterResource(icon),
                // The label beside it says what the button does.
                contentDescription = null,
                modifier =
                    Modifier
                        .padding(end = LowCalcTheme.spacing.xs)
                        .size(with(LocalDensity.current) { LowCalcTheme.sizes.figureIcon.toDp() }),
            )
        }
        Text(text = label, textAlign = TextAlign.Center, style = LowCalcTheme.typography.body)
    }
}
