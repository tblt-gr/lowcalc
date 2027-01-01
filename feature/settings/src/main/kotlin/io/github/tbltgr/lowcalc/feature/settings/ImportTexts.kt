package io.github.tbltgr.lowcalc.feature.settings

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import io.github.tbltgr.lowcalc.core.designsystem.component.formatFigure
import io.github.tbltgr.lowcalc.core.domain.food.FoodProblem
import io.github.tbltgr.lowcalc.core.domain.importing.CsvResult
import io.github.tbltgr.lowcalc.core.domain.importing.CsvRow
import io.github.tbltgr.lowcalc.core.domain.importing.RejectionReason
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient
import io.github.tbltgr.lowcalc.core.domain.text.MAX_NAME_LENGTH

/** Why the whole file is refused. */
@Composable
internal fun refusalText(refusal: CsvResult.Refused): String =
    when (refusal) {
        CsvResult.NotUtf8 -> stringResource(R.string.import_not_utf8)
        is CsvResult.UnknownColumn -> stringResource(R.string.import_unknown_column, refusal.name)
        CsvResult.MissingColumns -> stringResource(R.string.import_missing_columns)
        CsvResult.TooBig -> stringResource(R.string.import_too_big)
        CsvResult.Unreadable -> stringResource(R.string.import_unreadable)
    }

/** A line of the file with its number, and its name or why it is refused. */
@Composable
internal fun lineText(row: CsvRow): String {
    val words =
        when (row) {
            is CsvRow.Read -> row.draft.name
            is CsvRow.Rejected -> reasonText(row.reason)
        }
    // No grouping: it is the number that an editor shows.
    return stringResource(R.string.import_line, row.line.toString(), words)
}

@Composable
private fun reasonText(reason: RejectionReason): String =
    when (reason) {
        RejectionReason.CellCount -> {
            stringResource(R.string.import_reason_cells)
        }

        RejectionReason.UnknownBase -> {
            stringResource(R.string.import_reason_base)
        }

        is RejectionReason.UnreadableNumber -> {
            unreadable(reason.nutrient)
        }

        RejectionReason.BarcodeRounded -> {
            stringResource(R.string.import_reason_barcode_rounded)
        }

        is RejectionReason.BarcodeOfFood -> {
            stringResource(R.string.import_reason_barcode_food, reason.name)
        }

        is RejectionReason.BarcodeOfLine -> {
            stringResource(R.string.import_reason_barcode_line, reason.line.toString())
        }

        is RejectionReason.Problem -> {
            problemText(reason.problem)
        }
    }

@Composable
private fun unreadable(nutrient: Nutrient): String =
    stringResource(R.string.import_reason_number, stringResource(nutrient.word))

@Composable
private fun problemText(problem: FoodProblem): String =
    when (problem) {
        FoodProblem.BlankName -> {
            stringResource(R.string.import_reason_blank_name)
        }

        FoodProblem.NameTooLong -> {
            pluralStringResource(R.plurals.import_reason_long_name, MAX_NAME_LENGTH, MAX_NAME_LENGTH)
        }

        is FoodProblem.AboveLimit -> {
            val sentence =
                if (problem.nutrient == Nutrient.ENERGY) {
                    R.string.import_reason_energy_above
                } else {
                    R.string.import_reason_grams_above
                }
            stringResource(sentence, stringResource(problem.nutrient.word), formatFigure(problem.limit))
        }

        FoodProblem.FreeSugarAboveSugar -> {
            stringResource(R.string.import_reason_free_sugar)
        }

        FoodProblem.InvalidBarcode -> {
            stringResource(R.string.import_reason_barcode)
        }

        // A missing value rejects no line: the food is imported, to be completed.
        is FoodProblem.Missing -> {
            unreadable(problem.nutrient)
        }
    }

private val Nutrient.word: Int
    @StringRes get() =
        when (this) {
            Nutrient.ENERGY -> R.string.import_energy
            Nutrient.PROTEIN -> R.string.import_protein
            Nutrient.CARBS -> R.string.import_carbs
            Nutrient.FAT -> R.string.import_fat
            Nutrient.FIBER -> R.string.import_fiber
            Nutrient.SALT -> R.string.import_salt
            Nutrient.SUGAR -> R.string.import_sugar
            Nutrient.FREE_SUGAR -> R.string.import_free_sugar
        }
