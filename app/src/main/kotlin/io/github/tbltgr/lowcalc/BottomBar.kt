package io.github.tbltgr.lowcalc

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme
import kotlin.math.roundToInt
import io.github.tbltgr.lowcalc.core.designsystem.R as DesignR

/**
 * The tabs in equal columns, four in a row. When a label does not fit in a quarter of the width,
 * as with very large text, they take two rows of two rather than be cut or made smaller.
 *
 * [position] is that of the pager, in pages. It is read while drawing only, so that the line
 * follows the pager without recomposing the bar.
 */
@Composable
internal fun BottomBar(
    selected: Tab,
    position: () -> Float,
    onSelect: (Tab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = LowCalcTheme.colors.accent
    val inset = LowCalcTheme.spacing.lg
    val thickness = LowCalcTheme.sizes.indicator
    Column(modifier.background(LowCalcTheme.colors.surface)) {
        HorizontalDivider(thickness = LowCalcTheme.sizes.hairline, color = LowCalcTheme.colors.hairline)
        val insets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)
        BoxWithConstraints(Modifier.windowInsetsPadding(insets)) {
            val columns = columnsFor(constraints.maxWidth)
            Column(
                Modifier.selectableGroup().drawWithContent {
                    drawContent()
                    val line =
                        indicatorRect(
                            position = position(),
                            columns = columns,
                            size = size,
                            inset = inset.toPx(),
                            thickness = thickness.toPx(),
                            rtl = layoutDirection == LayoutDirection.Rtl,
                        )
                    drawRect(accent, line.topLeft, line.size)
                },
            ) {
                Tab.entries.chunked(columns).forEach { row ->
                    Row(Modifier.height(IntrinsicSize.Min)) {
                        row.forEach { tab ->
                            TabItem(
                                tab = tab,
                                selected = tab == selected,
                                onClick = { onSelect(tab) },
                                modifier = Modifier.weight(1f).fillMaxHeight(),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun columnsFor(width: Int): Int {
    val measurer = rememberTextMeasurer()
    val style = LowCalcTheme.typography.label
    val labels = Tab.entries.map { stringResource(it.label) }
    val padding = LowCalcTheme.spacing.xxs
    val room = width / Tab.entries.size - with(LocalDensity.current) { (padding * 2).roundToPx() }
    val fits = labels.all { measurer.measure(it, style, softWrap = false).size.width <= room }
    return if (fits) Tab.entries.size else Tab.entries.size / 2
}

@Composable
private fun TabItem(
    tab: Tab,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val color = if (selected) LowCalcTheme.colors.accent else LowCalcTheme.colors.textMuted
    Column(
        modifier =
            modifier
                .selectable(selected = selected, role = Role.Tab, onClick = onClick)
                .heightIn(min = LowCalcTheme.sizes.navHeight)
                .padding(vertical = LowCalcTheme.spacing.xs, horizontal = LowCalcTheme.spacing.xxs),
        verticalArrangement = Arrangement.spacedBy(LowCalcTheme.spacing.xxs, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            painter = painterResource(tab.icon),
            // The label beside it says the same.
            contentDescription = null,
            modifier = Modifier.size(LowCalcTheme.sizes.icon),
            tint = color,
        )
        Text(
            text = stringResource(tab.label),
            color = color,
            textAlign = TextAlign.Center,
            style = LowCalcTheme.typography.label,
        )
    }
}

private val Tab.label: Int
    get() =
        when (this) {
            Tab.DAY -> R.string.tab_day
            Tab.MEALS -> R.string.tab_meals
            Tab.FOODS -> R.string.tab_foods
            Tab.SETTINGS -> R.string.tab_settings
        }

private val Tab.icon: Int
    get() =
        when (this) {
            Tab.DAY -> DesignR.drawable.ic_calendar_days
            Tab.MEALS -> DesignR.drawable.ic_utensils
            Tab.FOODS -> DesignR.drawable.ic_apple
            Tab.SETTINGS -> DesignR.drawable.ic_sliders_horizontal
        }

/** Where the line is drawn in the tabs, between the two tabs that [position] lies between. */
internal fun indicatorRect(
    position: Float,
    columns: Int,
    size: Size,
    inset: Float,
    thickness: Float,
    rtl: Boolean,
): Rect {
    val last = Tab.entries.lastIndex
    val width = size.width / columns
    val rowHeight = size.height / (Tab.entries.size / columns)

    fun cell(index: Int) = Offset(index % columns * width, (index / columns + 1) * rowHeight - thickness)

    val clamped = position.coerceIn(0f, last.toFloat())
    val from = clamped.toInt()
    val near = cell(from)
    val far = cell((from + 1).coerceAtMost(last))
    val fraction = clamped - from
    // Across two rows a slide would cross the labels: the line jumps to the nearer tab instead.
    val start = lerp(near, far, if (near.y == far.y) fraction else fraction.roundToInt().toFloat())
    val left = if (rtl) size.width - start.x - width else start.x
    return Rect(left + inset, start.y, left + width - inset, start.y + thickness)
}
