package io.github.tbltgr.lowcalc.core.domain.importing

import io.github.tbltgr.lowcalc.core.domain.food.Food
import io.github.tbltgr.lowcalc.core.domain.food.FoodOrigin
import io.github.tbltgr.lowcalc.core.domain.nutrition.FoodBase
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrients
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant

private fun food(
    name: String,
    barcode: String? = null,
    archived: Boolean = false,
): Food {
    val time = Instant.parse("2027-01-01T08:00:00Z")
    val archivedAt = time.takeIf { archived }
    return Food(1, name, FoodBase.G100, barcode, Nutrients(emptyMap()), FoodOrigin.MANUAL, time, time, archivedAt)
}

private const val HEADER = "nom;base;energie_kcal;proteines_g;glucides_g;lipides_g;code_barres\n"

class ImportPlanTest {
    private fun plan(
        lines: String,
        vararg existing: Food,
    ) = planImport(rows(HEADER + lines).rows, existing.toList())

    private fun List<CsvRow>.lines() = map { it.line }

    private fun ImportPlan.reasons() = rejected.map { it.line to it.reason }

    @Test
    fun aNameOfAFoodOfTheAppArchivedOrNotIsADuplicate() {
        val plan =
            plan(
                "creme  BRULEE;100g;;;;;\nŒuf à la coque;piece;;;;;\nRiz;100g;;;;;\n",
                food("Crème brûlée"),
                food("oeuf a la coque", archived = true),
            )

        assertEquals(listOf(2, 3), plan.duplicates.lines())
        assertEquals(listOf(4), plan.newRows.lines())
    }

    @Test
    fun aNameOfAnEarlierLineIsADuplicateEvenWithOtherValues() {
        val plan = plan("Pain;100g;250;;;;\nRiz;100g;;;;;\n pain ;piece;90;;;;\nPAIN;100g;260;;;;\n")

        assertEquals(listOf(2, 3), plan.newRows.lines())
        assertEquals(listOf(4, 5), plan.duplicates.lines())
    }

    @Test
    fun duplicatesAreImportedOnlyWhenAskedAndInTheOrderOfTheFile() {
        val plan = plan("Pain;100g;;;;;\nPain;piece;;;;;\nRiz;100g;;;;;\n")

        assertEquals(listOf(2, 4), plan.imported(false).lines())
        assertEquals(listOf(2, 3, 4), plan.imported(true).lines())
        assertEquals(
            listOf("Pain" to FoodBase.G100, "Riz" to FoodBase.G100),
            plan.drafts(false).map {
                it.name to
                    it.base
            },
        )
        assertEquals(listOf(FoodBase.G100, FoodBase.PIECE, FoodBase.G100), plan.drafts(true).map { it.base })
    }

    // A rejected line is not imported, so the next one of the same name is not lost as its duplicate.
    @Test
    fun aRejectedLineMakesNoDuplicateAndTakesNoBarcode() {
        val plan = plan("Pain;100g;901;;;;12345678\nPain;100g;;;;;12345678\n")

        assertEquals(listOf(3), plan.newRows.lines())
        assertEquals(listOf(2), plan.rejected.lines())
        assertEquals(emptyList<Any>(), plan.duplicates)
    }

    @Test
    fun aBarcodeOfAFoodArchivedOrNotIsRejected() {
        val plan =
            plan(
                "Pain;100g;;;;;12345678\nRiz;100g;;;;;87654321\n",
                food("Biscotte", "12345678"),
                food("Semoule", "87654321", archived = true),
            )

        assertEquals(
            listOf(
                2 to RejectionReason.BarcodeOfFood("Biscotte"),
                3 to RejectionReason.BarcodeOfFood("Semoule"),
            ),
            plan.reasons(),
        )
        assertEquals(emptyList<Any>(), plan.imported(true))
    }

    @Test
    fun aBarcodeOfAnEarlierLineIsRejectedEvenForADuplicate() {
        val plan = plan("Pain;100g;;;;;12345678\nRiz;100g;;;;;12345678\nPain;100g;;;;;12345678\n")

        assertEquals(
            listOf(3 to RejectionReason.BarcodeOfLine(2), 4 to RejectionReason.BarcodeOfLine(2)),
            plan.reasons(),
        )
        assertEquals(listOf(2), plan.imported(true).lines())
    }

    // Whether duplicates are imported changes no rejection.
    @Test
    fun theBarcodeOfADuplicateIsTakenToo() {
        val plan = plan("Pain;100g;;;;;12345678\nRiz;100g;;;;;12345678\n", food("Pain"))

        assertEquals(listOf(2), plan.duplicates.lines())
        assertEquals(listOf(3 to RejectionReason.BarcodeOfLine(2)), plan.reasons())
    }

    @Test
    fun everyRowIsInOnePlaceInTheOrderOfTheFile() {
        val plan = plan("Riz;sac;;;;;\nPain;100g;;;;;12345678\nSel;100g;;;;;\nPain;100g;;;;;\n", food("Sel"))

        assertEquals(listOf(3), plan.newRows.lines())
        assertEquals(listOf(4, 5), plan.duplicates.lines())
        assertEquals(listOf(2), plan.rejected.lines())

        val taken = plan("Pain;100g;;;;;12345678\nRiz;sac;;;;;\n", food("Sel", "12345678"))
        assertEquals(listOf(2, 3), taken.rejected.lines())
    }

    @Test
    fun theWarningsAreThoseOfTheRowsThatWouldBeImported() {
        val plan =
            plan(
                // 4 × 10 + 4 × 50 + 9 × 10 = 330 kcal, against 100 stated.
                "Faux;100g;100;10;50;10;\n" +
                    "Juste;100g;330;10;50;10;\n" +
                    "Sans énergie;100g;;10;50;10;\n" +
                    "Sans lipides;100g;100;10;50;;\n" +
                    "Faux;100g;100;10;50;10;\n" +
                    "Juste;100g;;;;;\n",
            )

        assertEquals(listOf(2), plan.inconsistentEnergy(false).lines())
        assertEquals(listOf(2, 6), plan.inconsistentEnergy(true).lines())
        assertEquals(listOf(4, 5), plan.incomplete(false).lines())
        assertEquals(listOf(4, 5, 7), plan.incomplete(true).lines())
    }
}
