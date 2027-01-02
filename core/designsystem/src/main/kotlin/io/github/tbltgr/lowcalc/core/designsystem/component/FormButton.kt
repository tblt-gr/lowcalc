package io.github.tbltgr.lowcalc.core.designsystem.component

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme

/** [MAIN] saves, [DESTRUCTIVE] takes away, [OTHER] is any other action. */
enum class FormButtonKind { MAIN, OTHER, DESTRUCTIVE }

/**
 * A button of a form, as wide as the room it is given. [icon] goes before the label. With [tight], the label has
 * less room around it, for a button that holds a sign and a figure.
 */
@Composable
fun FormButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    kind: FormButtonKind = FormButtonKind.OTHER,
    enabled: Boolean = true,
    @DrawableRes icon: Int? = null,
    tight: Boolean = false,
) {
    val colors = LowCalcTheme.colors
    val (fill, content) =
        when (kind) {
            FormButtonKind.MAIN -> colors.accent to colors.onAccent
            FormButtonKind.OTHER -> colors.track to colors.textPrimary
            FormButtonKind.DESTRUCTIVE -> colors.surface to colors.destructive
        }
    ActionButton(
        label = label,
        onClick = onClick,
        fill = fill,
        content = content,
        modifier = modifier.fillMaxWidth(),
        enabled = enabled,
        icon = icon,
        tight = tight,
        border =
            if (kind == FormButtonKind.DESTRUCTIVE) {
                BorderStroke(LowCalcTheme.sizes.hairline, colors.hairline)
            } else {
                null
            },
    )
}
