package io.github.tbltgr.lowcalc.core.domain.importing

import io.github.tbltgr.lowcalc.core.domain.food.FoodDraft
import io.github.tbltgr.lowcalc.core.domain.food.FoodProblem
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient

/** A larger file is not read. Reading one byte more than this is enough for it to be refused. */
const val MAX_CSV_BYTES = 5 * 1024 * 1024

/** The most lines of food that a file holds, ignored lines not counted. */
const val MAX_CSV_FOODS = 5_000

/** What a file holds, or why none of it can be read. */
sealed interface CsvResult {
    /**
     * [rows] are all the lines below the column names, in the order of the file, without the [ignoredLines]: those
     * that are empty or hold separators only, wherever they are.
     */
    data class Rows(
        val rows: List<CsvRow>,
        val ignoredLines: Int,
    ) : CsvResult

    sealed interface Refused : CsvResult

    data object NotUtf8 : Refused

    /** [name] is cut when it is long. */
    data class UnknownColumn(
        val name: String,
    ) : Refused

    /** `nom` or `base` is not among the column names, or the file has none. */
    data object MissingColumns : Refused

    /** More than [MAX_CSV_BYTES] or [MAX_CSV_FOODS]. */
    data object TooBig : Refused

    /** Not text, a quote that does not close a cell, or a column given twice. */
    data object Unreadable : Refused
}

/** One line of food. [line] is its number as a text editor shows it, from 1. */
sealed interface CsvRow {
    val line: Int

    /** A line that can be imported. [draft] has its name as it will be stored, and lacks nothing but values. */
    data class Read(
        override val line: Int,
        val draft: FoodDraft,
    ) : CsvRow

    data class Rejected(
        override val line: Int,
        val reason: RejectionReason,
    ) : CsvRow
}

/** Why a line is not imported. */
sealed interface RejectionReason {
    /** Fewer cells than there are columns, or a value outside of them. */
    data object CellCount : RejectionReason

    data object UnknownBase : RejectionReason

    /** Not a number, or a negative one. */
    data class UnreadableNumber(
        val nutrient: Nutrient,
    ) : RejectionReason

    /** The barcode was written as a number, such as "3,01E+12": digits are lost. */
    data object BarcodeRounded : RejectionReason

    /** A rule of the food form. Never [FoodProblem.Missing]: a food with unknown values is imported. */
    data class Problem(
        val problem: FoodProblem,
    ) : RejectionReason

    /** The food [name] of the app, which may be archived, has the barcode. */
    data class BarcodeOfFood(
        val name: String,
    ) : RejectionReason

    /** An earlier line of the file has the barcode. */
    data class BarcodeOfLine(
        val line: Int,
    ) : RejectionReason
}
