package io.github.tbltgr.lowcalc.core.domain.importing

import io.github.tbltgr.lowcalc.core.domain.food.FoodProblem
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient
import org.junit.Assert.assertEquals
import org.junit.Test

/** Far above what the parsing of any of these files takes, and far below what a quadratic one would. */
private const val TIMEOUT_MS = 20_000L

/** The size limits, and files made to be slow or large. */
class FoodCsvLimitsTest {
    private fun ofSize(
        start: String,
        filler: Char,
        size: Int = MAX_CSV_BYTES,
    ) = start + filler.toString().repeat(size - start.length)

    @Test(timeout = TIMEOUT_MS)
    fun fiveMegabytesAreReadAndOneByteMoreIsNot() {
        val largest = ofSize("nom;base\nPain;100g\n", '\n')

        rows(largest).assertLines(2)
        assertEquals(CsvResult.TooBig, parse("$largest\n"))
    }

    @Test(timeout = TIMEOUT_MS)
    fun fiveThousandLinesOfFoodAreReadAndOneMoreIsNot() {
        // Ignored lines do not count, and rejected ones do.
        val most = "nom;base\n" + "Pain;100g\n;\n".repeat(MAX_CSV_FOODS - 1) + "Riz;sac\n"

        assertEquals(MAX_CSV_FOODS, rows(most).rows.size)
        assertEquals(CsvResult.TooBig, parse(most + "Sel;100g\n"))
    }

    @Test(timeout = TIMEOUT_MS)
    fun oneHugeCellIsRejected() {
        assertEquals(
            RejectionReason.Problem(FoodProblem.NameTooLong),
            reason(ofSize("base;nom\n100g;", 'x')),
        )
        assertEquals(
            RejectionReason.UnreadableNumber(Nutrient.SALT),
            reason(ofSize("nom;base;sel_g\nPain;100g;", '9')),
        )
        assertEquals(RejectionReason.UnknownBase, reason(ofSize("nom;base\nPain;", 'g')))
        assertEquals(
            RejectionReason.Problem(FoodProblem.InvalidBarcode),
            reason(ofSize("nom;base;code_barres\nPain;100g;", '9')),
        )
        assertEquals(CsvResult.MissingColumns, parse(ofSize("", 'x')))
        assertEquals(CsvResult.UnknownColumn("x".repeat(200)), parse(ofSize("nom;base;", 'x')))
    }

    @Test(timeout = TIMEOUT_MS)
    fun aQuoteThatIsNeverClosedRefusesTheFile() {
        assertEquals(CsvResult.Unreadable, parse(ofSize("nom;base\n\"", '\n')))
        // An odd number of quotes: one opens the cell, the others stand for quotes by pairs, and none closes it.
        assertEquals(CsvResult.Unreadable, parse(ofSize("nom;base\n", '"')))
    }

    @Test(timeout = TIMEOUT_MS)
    fun millionsOfSeparatorsAreReadQuickly() {
        rows(ofSize("nom;base\nPain;100g", ';')).assertLines(2)
        assertEquals(RejectionReason.CellCount, reason(ofSize("nom;base\nPain;100g", ';', MAX_CSV_BYTES - 1) + "x"))
        rows(ofSize("nom;base", ';', MAX_CSV_BYTES / 2) + "\nPain;100g").assertLines(2)
        // A column name so far to the right cannot be taken into account, nor dropped unsaid.
        assertEquals(CsvResult.Unreadable, parse("nom;base" + ";".repeat(1_000_000) + "sel_g\n"))
        assertEquals(
            RejectionReason.CellCount,
            reason("nom;base\nPain;100g" + ";x".repeat(1_000_000)),
        )
    }
}
