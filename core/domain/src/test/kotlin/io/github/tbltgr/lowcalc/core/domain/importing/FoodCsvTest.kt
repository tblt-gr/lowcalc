package io.github.tbltgr.lowcalc.core.domain.importing

import io.github.tbltgr.lowcalc.core.domain.nutrition.FoodBase
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient.CARBS
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient.ENERGY
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient.FAT
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient.FIBER
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient.FREE_SUGAR
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient.PROTEIN
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient.SALT
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient.SUGAR
import org.junit.Assert.assertEquals
import org.junit.Test

private val FRENCH =
    listOf(
        imported(
            "Compote de poire inventée",
            barcode = "0000012345670",
            values =
                arrayOf(
                    ENERGY to 68.0,
                    PROTEIN to 0.4,
                    CARBS to 15.5,
                    FAT to 0.2,
                    FIBER to 1.8,
                    SALT to 0.0,
                    SUGAR to 12.0,
                    FREE_SUGAR to 0.0,
                ),
        ),
        imported(
            "Boisson \"maison\"; citron",
            FoodBase.ML100,
            values =
                arrayOf(
                    ENERGY to 19.0,
                    PROTEIN to 0.0,
                    CARBS to 4.6,
                    FAT to 0.0,
                    SUGAR to 4.5,
                    FREE_SUGAR to 4.5,
                ),
        ),
        imported(
            "Crêpe imaginaire",
            FoodBase.PIECE,
            values = arrayOf(ENERGY to 1234.5, PROTEIN to 6.0, CARBS to 18.0, FAT to 5.0),
        ),
    )

/** How a file is read: encoding, separators, quotes, line ends and column names. */
class FoodCsvTest {
    private fun assertFrench(content: ByteArray) {
        val result = rows(content)
        assertEquals(FRENCH, result.rows.map { (it as CsvRow.Read).draft })
        result.assertLines(2, 5, 6)
        assertEquals(2, result.ignoredLines)
    }

    @Test
    fun aFrenchSpreadsheetFileWithABomIsRead() = assertFrench(resource("french.csv"))

    @Test
    fun linesMayEndWithCrlfOrWithALoneCr() {
        val text = resource("french.csv").decodeToString()

        assertFrench(text.replace("\n", "\r\n").encodeToByteArray())
        assertFrench(text.replace("\n", "\r").encodeToByteArray())
        // The last line may have no end.
        assertFrench(text.removeSuffix("\n").encodeToByteArray())
    }

    @Test
    fun aCommaSeparatedFileTakesQuotedCommasAndPoints() {
        val drafts = rows(resource("comma.csv")).rows.map { (it as CsvRow.Read).draft }

        assertEquals(
            listOf(
                imported(
                    "Soup, invented",
                    barcode = "12345678",
                    values = arrayOf(ENERGY to 45.5, PROTEIN to 2.1, FAT to 0.5),
                ),
                imported("Plain bar", FoodBase.PIECE, values = arrayOf(ENERGY to 90.0, FAT to 3.0)),
            ),
            drafts,
        )
    }

    @Test
    fun anEmptyCellOrAnAbsentColumnIsUnknownAndAZeroIsZero() {
        val drafts = drafts("nom;base;energie_kcal;sel_g;sucre_g\nEau inventée;100ml;0;;0,0\n")

        assertEquals(
            listOf(imported("Eau inventée", FoodBase.ML100, values = arrayOf(ENERGY to 0.0, SUGAR to 0.0))),
            drafts,
        )
    }

    @Test
    fun columnsComeInAnyOrder() {
        val drafts = drafts("code_barres;lipides_g;base;nom\n12345678;2;100g;Pain inventé\n")

        assertEquals(listOf(imported("Pain inventé", barcode = "12345678", values = arrayOf(FAT to 2.0))), drafts)
    }

    @Test
    fun cellsAreTrimmedAndTheBaseIgnoresCase() {
        val bases = listOf(" 100G ", "100Ml", "PIECE", "Pièce", "PIÈCE", "pie\u0300ce")

        val drafts = drafts("nom;base\n" + bases.joinToString("") { "  Pain \u00A0;$it\n" })

        assertEquals(List(bases.size) { "Pain" }, drafts.map { it.name })
        assertEquals(
            listOf(FoodBase.G100, FoodBase.ML100) + List(4) { FoodBase.PIECE },
            drafts.map { it.base },
        )
    }

    @Test
    fun aThousandsSpaceIsRead() {
        val energies = listOf("1 234,5", "1\u00A0234,5", "1\u202F234.5", "\"1 234,5\"", "12 345")

        val drafts = drafts("nom;base;energie_kcal\n" + energies.joinToString("") { "Gâteau;piece;$it\n" })

        assertEquals(listOf(1234.5, 1234.5, 1234.5, 1234.5, 12_345.0), drafts.map { it.nutrients[ENERGY] })
    }

    @Test
    fun aQuoteInsideAPlainCellIsKept() {
        assertEquals("Pizza 12\" inventée", drafts("nom;base\nPizza 12\" inventée;piece\n").single().name)
    }

    @Test
    fun aLineBreakInAQuotedCellCountsInTheLineNumbers() {
        val result = rows("nom;base\r\n\"Pain\r\ncomplet\";100g\r\n\"Riz\rlong\nfin\";100g\r\nSel;100g\r\n")

        result.assertLines(2, 4, 7)
        assertEquals("Pain\r\ncomplet", (result.rows.first() as CsvRow.Read).draft.name)
    }

    @Test
    fun emptyLinesAreCountedAsIgnoredBeforeAndAfterTheColumnNames() {
        val result = rows("\n;;\nnom;base\n \n\"\";\"\"\nPain;100g\n;;;;;;\n\n")

        result.assertLines(6)
        assertEquals(6, result.ignoredLines)
    }

    @Test
    fun trailingSeparatorsChangeNothing() {
        val drafts = drafts("nom;base;energie_kcal;;\nPain;100g;250\nRiz;100g;350;;;;;\n")

        assertEquals(listOf("Pain", "Riz"), drafts.map { it.name })
    }

    // The separator is still that of the column names.
    @Test
    fun theSeparatorHintOfASpreadsheetIsSkipped() {
        for (hint in listOf("sep=;", "SEP=;", "\"sep=;\"", "sep=;;;", "\uFEFFsep=;")) {
            val result = rows("$hint\r\nnom;base\r\nPain;100g\r\n")

            result.assertLines(3)
            assertEquals(0, result.ignoredLines)
        }
    }

    @Test
    fun aFileWithOnlyColumnNamesHasNoRow() {
        assertEquals(CsvResult.Rows(emptyList(), 0), parse("nom;base"))
        assertEquals(CsvResult.Rows(emptyList(), 1), parse("\"nom\",\"base\"\r\n,\r\n"))
    }

    @Test
    fun aFileThatIsNotUtf8IsRefused() {
        val text = "nom;base\nPain;100g\n"
        val utf16 = listOf(Charsets.UTF_16, Charsets.UTF_16LE, Charsets.UTF_16BE).map { text.toByteArray(it) }

        for (content in utf16 + listOf(resource("windows-1252.csv"))) {
            assertEquals(CsvResult.NotUtf8, parseFoodCsv(content))
        }
    }

    @Test
    fun anUnknownColumnNameRefusesTheFile() {
        assertEquals(CsvResult.UnknownColumn("Énergie_kcal"), parse("nom;base; Énergie_kcal \n"))
        assertEquals(CsvResult.UnknownColumn("energie kcal"), parse("nom;base;energie kcal\n"))
        assertEquals(CsvResult.UnknownColumn("nom du produit"), parse("nom du produit;base\n"))
        assertEquals(CsvResult.UnknownColumn("base,nom"), parse("nom;base,nom\n"))
        assertEquals(CsvResult.UnknownColumn("x".repeat(200)), parse("nom;base;" + "x".repeat(1_000)))
    }

    @Test
    fun nomAndBaseAreRequired() {
        val files =
            listOf(
                "",
                "\n\n",
                "nom\nPain\n",
                "base;energie_kcal\n",
                // No column names at all.
                "Pain inventé;100g;250\n",
                "nom\tbase\n",
            )

        for (file in files) assertEquals(file, CsvResult.MissingColumns, parse(file))
    }

    @Test
    fun aFileThatCannotBeReadAsCsvIsRefused() {
        val files =
            listOf(
                "nom;base;nom\n",
                "nom;base;NOM \n",
                "nom;base\n\"Pain;100g\n",
                "nom;base\n\"Le Bon\" pain;100g\n",
                "nom;base\nPain\u0000;100g\n",
                "nom;base\n\"",
            )

        for (file in files) assertEquals(file, CsvResult.Unreadable, parse(file))
    }
}
