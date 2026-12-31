package io.github.tbltgr.lowcalc.core.designsystem.component

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Equal shares of the width, all as tall as the tallest, or a stack if one does not fit its share:
 * if a word would break, or with [wholeLabels] if a label would wrap at all.
 */
@Composable
internal fun EvenRowOrStack(
    modifier: Modifier = Modifier,
    spacing: Dp = 0.dp,
    wholeLabels: Boolean = false,
    content: @Composable () -> Unit,
) {
    Layout(content, modifier) { measurables, constraints ->
        val width = constraints.maxWidth
        val count = measurables.size.coerceAtLeast(1)
        val gap = spacing.roundToPx()
        val shared = (width - gap * (count - 1)).coerceAtLeast(0)
        val stacked =
            measurables.any {
                // The least width a text accepts is that of its longest word.
                val needed =
                    if (wholeLabels) {
                        it.maxIntrinsicWidth(Constraints.Infinity)
                    } else {
                        it.minIntrinsicWidth(Constraints.Infinity)
                    }
                needed > shared / count
            }
        val height = if (stacked) 0 else measurables.maxOfOrNull { it.minIntrinsicHeight(shared / count) } ?: 0
        val placeables =
            measurables.mapIndexed { index, measurable ->
                // Cumulated bounds, so that the shares add up to the whole width.
                val share = if (stacked) width else shared * (index + 1) / count - shared * index / count
                measurable.measure(Constraints(share, share, height, Constraints.Infinity))
            }
        val total = if (stacked) placeables.sumOf { it.height } + gap * (count - 1) else height
        layout(width, total) {
            var x = 0
            var y = 0
            placeables.forEach {
                it.placeRelative(x, y)
                if (stacked) y += it.height + gap else x += it.width + gap
            }
        }
    }
}
