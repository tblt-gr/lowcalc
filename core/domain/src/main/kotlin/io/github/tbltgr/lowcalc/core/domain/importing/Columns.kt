package io.github.tbltgr.lowcalc.core.domain.importing

import io.github.tbltgr.lowcalc.core.domain.food.FoodDraft
import io.github.tbltgr.lowcalc.core.domain.food.FoodOrigin
import io.github.tbltgr.lowcalc.core.domain.food.FoodProblem
import io.github.tbltgr.lowcalc.core.domain.food.problems
import io.github.tbltgr.lowcalc.core.domain.nutrition.FoodBase
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrients
import io.github.tbltgr.lowcalc.core.domain.text.DecimalInput
import io.github.tbltgr.lowcalc.core.domain.text.parseDecimal
import io.github.tbltgr.lowcalc.core.domain.text.storedName
import java.util.EnumMap

/**
 * A number with a space between thousands, as a spreadsheet formats it: "1 234,5". No value a food can have
 * needs more than two groups. None starts with a zero: "0 012" is not 12.
 */
private val GROUPED = Regex("[1-9][0-9]{0,2}(?:[ \u00A0\u202F][0-9]{3}){1,2}(?:[.,][0-9]*)?")
private val GROUP_SPACE = Regex("[ \u00A0\u202F]")

/** What a spreadsheet makes of a long number, such as "3,01E+12": the last digits are lost. */
private val SCIENTIFIC = Regex("[0-9]+(?:[.,][0-9]+)?[eE]\\+?[0-9]+")

/** Where each column of the file is. */
internal class Columns(
    private val positions: Map<Column, Int>,
    /** The most cells that a line can have. */
    private val widest: Int,
) {
    private val named = positions.values.toSet()
    private val lastNamed = named.max()

    fun row(record: CsvRecord): CsvRow {
        if (!holds(record)) return CsvRow.Rejected(record.line, RejectionReason.CellCount)
        val base = base(record.cell(Column.BASE))
        // In the order of the nutrients, so that a line with several faults always gives the same reason.
        val values = EnumMap<Nutrient, Double>(Nutrient::class.java)
        var unreadable: Nutrient? = null
        for (column in Column.entries) {
            val nutrient = column.nutrient ?: continue
            when (val input = number(record.cell(column))) {
                DecimalInput.Empty -> Unit
                DecimalInput.Invalid -> unreadable = unreadable ?: nutrient
                is DecimalInput.Number -> values[nutrient] = input.value
            }
        }
        val barcode = record.cell(Column.BARCODE).ifEmpty { null }
        return when {
            base == null -> {
                CsvRow.Rejected(record.line, RejectionReason.UnknownBase)
            }

            unreadable != null -> {
                CsvRow.Rejected(record.line, RejectionReason.UnreadableNumber(unreadable))
            }

            barcode != null && SCIENTIFIC.matches(barcode) -> {
                CsvRow.Rejected(record.line, RejectionReason.BarcodeRounded)
            }

            else -> {
                val name = storedName(record.cell(Column.NAME))
                judged(record.line, FoodDraft(name, base, barcode, Nutrients(values), FoodOrigin.IMPORT))
            }
        }
    }

    /** One cell for each column, no value outside of them and no more than [widest] cells. */
    private fun holds(record: CsvRecord): Boolean =
        record.width > lastNamed &&
            record.width <= widest &&
            !record.overflows &&
            record.cells.indices.all { record.cells[it].isEmpty() || it in named }

    private fun CsvRecord.cell(column: Column): String = positions[column]?.let { cells.getOrNull(it) }.orEmpty()
}

private fun judged(
    line: Int,
    draft: FoodDraft,
): CsvRow {
    // A missing value is no reason: the food is imported, to be completed.
    val problem = draft.problems().firstOrNull { it !is FoodProblem.Missing }
    return if (problem == null) {
        CsvRow.Read(line, draft)
    } else {
        CsvRow.Rejected(line, RejectionReason.Problem(problem))
    }
}

private fun base(cell: String): FoodBase? =
    when (cell.lowercase()) {
        "100g" -> FoodBase.G100

        "100ml" -> FoodBase.ML100

        // The accent may be written as a character of its own.
        "piece", "pièce", "pie\u0300ce" -> FoodBase.PIECE

        else -> null
    }

private fun number(cell: String): DecimalInput =
    parseDecimal(if (GROUPED.matches(cell)) cell.replace(GROUP_SPACE, "") else cell)
