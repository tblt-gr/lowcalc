package io.github.tbltgr.lowcalc.core.designsystem.component

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme

data class IconOption<T>(
    val value: T,
    @DrawableRes val icon: Int,
    val label: String,
)

/**
 * A choice of how things are displayed, among a few options side by side. The chosen one is
 * marked by its colour alone, with no line, fill or border. None is while [selected] is null.
 */
@Composable
fun <T> IconChoice(
    options: List<IconOption<T>>,
    selected: T?,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    EvenRowOrStack(modifier.fillMaxWidth().selectableGroup()) {
        options.forEach { option ->
            val chosen = option.value == selected
            val color = if (chosen) LowCalcTheme.colors.accent else LowCalcTheme.colors.textSecondary
            Column(
                modifier =
                    Modifier
                        // Keeps the press indication within the corners of a control.
                        .clip(LowCalcTheme.shapes.control)
                        .selectable(selected = chosen, role = Role.RadioButton) { onSelect(option.value) }
                        .heightIn(min = LowCalcTheme.sizes.touchTarget)
                        .padding(vertical = LowCalcTheme.spacing.lg, horizontal = LowCalcTheme.spacing.xxs),
                // From the top, so that the icons stay level when a label wraps.
                verticalArrangement = Arrangement.spacedBy(LowCalcTheme.spacing.xxs, Alignment.Top),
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

/** Equal shares of the width, all as tall as the tallest, or a stack if a word would break. */
@Composable
private fun EvenRowOrStack(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Layout(content, modifier) { measurables, constraints ->
        val width = constraints.maxWidth
        val count = measurables.size.coerceAtLeast(1)
        // The least width a text accepts is that of its longest word.
        val stacked = measurables.any { it.minIntrinsicWidth(Constraints.Infinity) > width / count }
        val height = if (stacked) 0 else measurables.maxOfOrNull { it.minIntrinsicHeight(width / count) } ?: 0
        val placeables =
            measurables.mapIndexed { index, measurable ->
                // Cumulated bounds, so that the shares add up to the whole width.
                val share = if (stacked) width else width * (index + 1) / count - width * index / count
                measurable.measure(Constraints(share, share, height, Constraints.Infinity))
            }
        layout(width, if (stacked) placeables.sumOf { it.height } else height) {
            var x = 0
            var y = 0
            placeables.forEach {
                it.placeRelative(x, y)
                if (stacked) y += it.height else x += it.width
            }
        }
    }
}
