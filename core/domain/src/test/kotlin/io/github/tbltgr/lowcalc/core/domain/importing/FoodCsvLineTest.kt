package io.github.tbltgr.lowcalc.core.domain.importing

import io.github.tbltgr.lowcalc.core.domain.food.FoodProblem
import io.github.tbltgr.lowcalc.core.domain.nutrition.FoodBase
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient
import org.junit.Assert.assertEquals
import org.junit.Test

private const val HEADER = "nom;base;energie_kcal;sucre_g;sucre_libre_g;code_barres\n"

/** Why a line is rejected. A barcode already taken is for [planImport] to say. */
class FoodCsvLineTest {
    private fun rejected(line: String) = reason(HEADER + line)

    private fun problem(line: String) = (rejected(line) as RejectionReason.Problem).problem

    @Test
    fun aLineMustHaveOneCellPerColumn() {
        val lines =
            listOf(
                "Pain;100g;250;1;1",
                "Pain",
                "Pain;100g;250;1;1;;x",
                // A decimal comma split by a comma separator, in a column that has no name.
                "Pain;100g;250;1;1;12345678;5",
            )

        for (line in lines) assertEquals(line, RejectionReason.CellCount, rejected(line))
        assertEquals(RejectionReason.CellCount, reason("nom;base;;sel_g\nPain;100g;oublié;1\n"))
        assertEquals(RejectionReason.CellCount, reason("nom,base,sel_g\nPain,100g,1,5\n"))
    }

    // "12,5" without quotes is two cells: the empty one that it pushes past the columns must not hide it.
    @Test
    fun withCommasNoLineIsLongerThanTheColumnNames() {
        val shifted = "nom,base,energie_kcal,proteines_g\nPain,100g,12,5,\n"

        assertEquals(RejectionReason.CellCount, reason(shifted))
        // A file padded by a spreadsheet has its column names as wide as its other lines.
        val padded = drafts("nom,base,energie_kcal,,\nPain,100g,250,,\nRiz,100g,350\n")
        assertEquals(listOf("Pain", "Riz"), padded.map { it.name })
    }

    @Test
    fun anUnknownBaseIsNeverGuessed() {
        val bases = listOf("", "g", "100", "100 g", "100gr", "1 piece", "pièces", "portion", "100g/ml")

        for (base in bases) assertEquals(base, RejectionReason.UnknownBase, rejected("Pain;$base;;;;"))
    }

    @Test
    fun anUnreadableOrNegativeNumberNamesItsColumn() {
        val numbers =
            listOf(
                "-5",
                "-",
                "#N/A",
                "+5",
                "5 g",
                "<0,5",
                "traces",
                "1e3",
                "1.234,5",
                "1,234.5",
                "12 34",
                "1234 567",
                "1 23,5",
                // No thousand is written with a zero in front: the number meant is not this one.
                "0 012",
                "0 123",
                "001 234",
                "9".repeat(400),
            )

        for (number in numbers) {
            assertEquals(
                number,
                RejectionReason.UnreadableNumber(Nutrient.ENERGY),
                rejected("Pain;100g;$number;;;"),
            )
        }
        assertEquals(RejectionReason.UnreadableNumber(Nutrient.SUGAR), rejected("Pain;100g;1;-0;;"))
    }

    @Test
    fun theLimitsOfTheFoodFormApply() {
        assertEquals(FoodProblem.AboveLimit(Nutrient.ENERGY, 900.0), problem("Pain;100g;901;;;"))
        assertEquals(FoodProblem.AboveLimit(Nutrient.SUGAR, 100.0), problem("Lait;100ml;;100,1;;"))
        assertEquals(FoodProblem.FreeSugarAboveSugar, problem("Pain;100g;;4;4,5;"))
        // The limits themselves are accepted, and a piece has others.
        val accepted = drafts(HEADER + "Huile;100g;900;100;100;\nCôte inventée;piece;1 500;;;\n")
        assertEquals(listOf(FoodBase.G100, FoodBase.PIECE), accepted.map { it.base })
    }

    // The same file must give the same reason each time it is read.
    @Test
    fun theFirstOfSeveralValuesAboveTheirLimitIsTheOneSaid() {
        val header = "nom;base;sucre_libre_g;sucre_g;sel_g;fibres_g;lipides_g;glucides_g;proteines_g;energie_kcal\n"

        val reason = reason(header + "Pain;100g;101;101;101;101;101;101;101;901\n")

        assertEquals(RejectionReason.Problem(FoodProblem.AboveLimit(Nutrient.ENERGY, 900.0)), reason)
        // Whatever the order of the columns, the values are in the order of the nutrients.
        val nutrients = drafts(header + "Pain;100g;1;1;1;1;1;1;1;1\n").single().nutrients
        assertEquals(Nutrient.entries, nutrients.values.keys.toList())
    }

    // Excel writes a sheet in blocks of 16 rows, and drops the separators at the end of the rows of a block whose
    // last columns are all empty. A row that lacks a cell is not told apart from one where a cell was forgotten.
    @Test
    fun theRowsThatExcelCutShortAreRejectedUnlessTheLastColumnIsAlwaysFilled() {
        val cut = "nom;base;energie_kcal;sel_g\n" + "Pain;100g;250;1\n".repeat(15) + "Riz;100g;350\n".repeat(16)

        val rows = rows(cut).rows

        assertEquals((17..32).toList(), rows.filterIsInstance<CsvRow.Rejected>().map { it.line })
        assertEquals(
            List(16) { RejectionReason.CellCount },
            rows.filterIsInstance<CsvRow.Rejected>().map { it.reason },
        )

        // With `base` last, no row has an empty cell at its end.
        val whole = "nom;energie_kcal;sel_g;base\n" + "Pain;250;1;100g\n".repeat(15) + "Riz;350;;100g\n".repeat(16)
        assertEquals(31, drafts(whole).size)
    }

    @Test
    fun aNameFollowsTheRuleOfNames() {
        assertEquals(FoodProblem.BlankName, problem(";100g;250;;;"))
        assertEquals(FoodProblem.BlankName, problem("\uFEFF \uFFFE;100g;;;;"))
        assertEquals(FoodProblem.NameTooLong, problem("x".repeat(201) + ";100g;;;;"))

        val longest = "x".repeat(200)
        assertEquals(longest, drafts(HEADER + " \uFEFF$longest\uFFFF ;100g;;;;").single().name)
    }

    @Test
    fun aBarcodeHasEightToFourteenDigits() {
        // The second one lost its leading zeros: nothing is added to it.
        for (barcode in listOf("ABC", "1234567", "123456789012345", "3 017620 422003", "3017620422003,0")) {
            assertEquals(barcode, FoodProblem.InvalidBarcode, problem("Pain;100g;;;;$barcode"))
        }
    }

    @Test
    fun aBarcodeThatTheSpreadsheetTurnedIntoANumberIsNotRebuilt() {
        for (barcode in listOf("3,01E+12", "3.01762E+12", "3e12", "3,01e12")) {
            assertEquals(barcode, RejectionReason.BarcodeRounded, rejected("Pain;100g;;;;$barcode"))
        }
    }

    @Test
    fun oneRejectedLineLeavesTheOthers() {
        val result = rows("nom;base\nPain;100g\nRiz;sac\nSel;100g\n")

        result.assertLines(2, 3, 4)
        assertEquals(listOf(false, true, false), result.rows.map { it is CsvRow.Rejected })
    }
}
