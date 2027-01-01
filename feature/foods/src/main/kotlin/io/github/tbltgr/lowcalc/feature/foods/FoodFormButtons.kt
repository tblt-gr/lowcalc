package io.github.tbltgr.lowcalc.feature.foods

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme
import io.github.tbltgr.lowcalc.core.designsystem.R as DesignR

/** [MAIN] saves, [DESTRUCTIVE] takes away, [OTHER] is any other action. */
internal enum class FormButtonKind { MAIN, OTHER, DESTRUCTIVE }

/** A button as wide as the screen, growing with its label. */
@Composable
internal fun FormButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    kind: FormButtonKind = FormButtonKind.OTHER,
    enabled: Boolean = true,
) {
    val colors = LowCalcTheme.colors
    val (fill, content) =
        when (kind) {
            FormButtonKind.MAIN -> colors.accent to colors.onAccent
            FormButtonKind.OTHER -> colors.track to colors.textPrimary
            FormButtonKind.DESTRUCTIVE -> colors.surface to colors.destructive
        }
    Button(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().heightIn(min = LowCalcTheme.sizes.touchTarget),
        enabled = enabled,
        shape = LowCalcTheme.shapes.control,
        border =
            if (kind == FormButtonKind.DESTRUCTIVE) {
                BorderStroke(LowCalcTheme.sizes.hairline, colors.hairline)
            } else {
                null
            },
        contentPadding = PaddingValues(horizontal = LowCalcTheme.spacing.sm, vertical = LowCalcTheme.spacing.xs),
        colors =
            ButtonDefaults.buttonColors(
                containerColor = fill,
                contentColor = content,
                disabledContainerColor = colors.track,
                disabledContentColor = colors.textSecondary,
            ),
    ) {
        Text(text = label, textAlign = TextAlign.Center, style = LowCalcTheme.typography.body)
    }
}

/** The cross of a screen that is closed rather than gone back from. */
@Composable
internal fun CloseButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier =
            modifier
                .size(LowCalcTheme.sizes.touchTarget)
                .clip(LowCalcTheme.shapes.control)
                .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(DesignR.drawable.ic_x),
            contentDescription = stringResource(R.string.food_form_close),
            modifier = Modifier.size(LowCalcTheme.sizes.icon),
            tint = LowCalcTheme.colors.textSecondary,
        )
    }
}
