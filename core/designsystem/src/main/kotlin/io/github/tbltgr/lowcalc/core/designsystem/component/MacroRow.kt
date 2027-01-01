package io.github.tbltgr.lowcalc.core.designsystem.component

import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import io.github.tbltgr.lowcalc.core.designsystem.R
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme

/** The energy and the macros of a row of a list, rounded for display already; null when unknown. */
data class Macros(
    val energy: Double?,
    val protein: Double?,
    val carbs: Double?,
    val fat: Double?,
)

/** One of the figures of [Macros]. Their order here is the one of a row. */
enum class RowFigure { ENERGY, PROTEIN, CARBS, FAT }

/**
 * How a screen writes and says one figure: [written] and [spoken] take the figure, and [unknown] is said in
 * place of one that is not known.
 */
data class FigureTexts(
    @StringRes val written: Int,
    @PluralsRes val spoken: Int,
    @StringRes val unknown: Int,
)

/** The texts of the four figures of [Macros]. */
data class MacroTexts(
    val energy: FigureTexts,
    val protein: FigureTexts,
    val carbs: FigureTexts,
    val fat: FigureTexts,
)

/**
 * [macros] in a row, in [order], each macro after its icon. TalkBack is told by the row of the list, with
 * [spokenMacros].
 */
@Composable
fun MacroRow(
    macros: Macros,
    texts: MacroTexts,
    modifier: Modifier = Modifier,
    order: List<RowFigure> = RowFigure.entries,
) {
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(LowCalcTheme.spacing.sm),
        verticalArrangement = Arrangement.spacedBy(LowCalcTheme.spacing.xxs),
    ) {
        order.forEach { figure ->
            Figure(written(macros.of(figure), texts.of(figure)), icon = figure.icon)
        }
    }
}

/** What TalkBack reads for each figure of [macros], in [order], as they are shown. */
@Composable
fun spokenMacros(
    macros: Macros,
    texts: MacroTexts,
    order: List<RowFigure> = RowFigure.entries,
): List<String> = order.map { figure -> spoken(macros.of(figure), texts.of(figure)) }

private fun Macros.of(figure: RowFigure): Double? =
    when (figure) {
        RowFigure.ENERGY -> energy
        RowFigure.PROTEIN -> protein
        RowFigure.CARBS -> carbs
        RowFigure.FAT -> fat
    }

private fun MacroTexts.of(figure: RowFigure): FigureTexts =
    when (figure) {
        RowFigure.ENERGY -> energy
        RowFigure.PROTEIN -> protein
        RowFigure.CARBS -> carbs
        RowFigure.FAT -> fat
    }

private val RowFigure.icon: Int?
    get() =
        when (this) {
            RowFigure.ENERGY -> null
            RowFigure.PROTEIN -> R.drawable.ic_drumstick
            RowFigure.CARBS -> R.drawable.ic_wheat
            RowFigure.FAT -> R.drawable.ic_droplet
        }

@Composable
private fun written(
    value: Double?,
    texts: FigureTexts,
): String = stringResource(texts.written, formatFigure(value))

@Composable
private fun spoken(
    value: Double?,
    texts: FigureTexts,
): String {
    if (value == null) return stringResource(texts.unknown)
    // Already a whole number: the count only picks the singular or the plural.
    return pluralStringResource(texts.spoken, value.toInt(), formatFigure(value))
}
