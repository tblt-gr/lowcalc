package io.github.tbltgr.lowcalc.core.domain.scan

import io.github.tbltgr.lowcalc.core.domain.nutrition.FoodBase
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrients
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScannedValuesTest {
    private fun kept(
        base: FoodBase,
        nutrient: Nutrient,
        value: Double,
    ) = base.scannedNutrients(mapOf(nutrient to value))[nutrient]

    @Test
    fun theLimitsThemselvesAreKept() {
        for (base in listOf(FoodBase.G100, FoodBase.ML100)) {
            assertEquals(900.0, kept(base, Nutrient.ENERGY, 900.0))
            assertEquals(100.0, kept(base, Nutrient.FAT, 100.0))
            assertEquals(0.0, kept(base, Nutrient.FIBER, 0.0))
        }
    }

    @Test
    fun aValueNoFoodCanHaveIsUnknown() {
        for (value in listOf(-1.0, -0.001, 101.0, Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY)) {
            assertEquals("$value", null, kept(FoodBase.G100, Nutrient.PROTEIN, value))
        }
        assertEquals(null, kept(FoodBase.ML100, Nutrient.ENERGY, 901.0))
    }

    @Test
    fun aRejectedValueLosesNoOtherOne() {
        val values =
            mapOf(
                Nutrient.ENERGY to 901.0,
                Nutrient.CARBS to 101.0,
                Nutrient.SUGAR to 40.0,
                Nutrient.PROTEIN to 8.0,
            )

        val nutrients = FoodBase.G100.scannedNutrients(values)

        assertEquals(Nutrients(mapOf(Nutrient.SUGAR to 40.0, Nutrient.PROTEIN to 8.0)), nutrients)
    }

    @Test
    fun aBarcodeIsEightToFourteenDigits() {
        for (code in listOf("95200002", "9520000000004", "95200000000004")) assertTrue(code, isBarcode(code))
        for (code in listOf("", "9520000", "952000000000004", "9520000000a", " 95200002", "95200002/")) {
            assertFalse(code, isBarcode(code))
        }
        // Digits of another script are not the digits of a barcode.
        assertFalse(isBarcode("٩٥٢٠٠٠٠٢"))
    }
}
