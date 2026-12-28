package io.github.tbltgr.lowcalc.core.designsystem.component

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme

data class IconOption<T>(
    val value: T,
    @DrawableRes val icon: Int,
    val label: String,
)

/**
 * A choice of how things are displayed, among a few options side by side. The chosen one is
 * marked by its colour alone, with no line, fill or border.
 */
@Composable
fun <T> IconChoice(
    options: List<IconOption<T>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        // Every option takes the height of the tallest, so that their tap areas stay alike.
        modifier = modifier.fillMaxWidth().height(IntrinsicSize.Min).selectableGroup(),
    ) {
        options.forEach { option ->
            val chosen = option.value == selected
            val color = if (chosen) LowCalcTheme.colors.accent else LowCalcTheme.colors.textSecondary
            Column(
                modifier =
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        // Keeps the press indication within the corners of a control.
                        .clip(LowCalcTheme.shapes.control)
                        .selectable(selected = chosen, role = Role.RadioButton) { onSelect(option.value) }
                        .heightIn(min = LowCalcTheme.sizes.touchTarget)
                        .padding(vertical = LowCalcTheme.spacing.lg, horizontal = LowCalcTheme.spacing.xxs),
                verticalArrangement = Arrangement.spacedBy(LowCalcTheme.spacing.xxs, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(
                    painter = painterResource(option.icon),
                    // The label beside it says the same.
                    contentDescription = null,
                    modifier = Modifier.size(LowCalcTheme.sizes.icon),
                    tint = color,
                )
                Text(
                    text = option.label,
                    color = color,
                    textAlign = TextAlign.Center,
                    style = LowCalcTheme.typography.label,
                )
            }
        }
    }
}
