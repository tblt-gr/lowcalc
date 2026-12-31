package io.github.tbltgr.lowcalc.core.domain.food

import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrients
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

private const val CLOSE = 1e-6

class EnergyMismatchTest {
    private fun food(
        energy: Double,
        protein: Double = 0.0,
        carbs: Double = 0.0,
        fat: Double = 0.0,
        fiber: Double? = null,
    ): Nutrients {
        val values =
            mapOf(
                Nutrient.ENERGY to energy,
                Nutrient.PROTEIN to protein,
                Nutrient.CARBS to carbs,
                Nutrient.FAT to fat,
            )
        return Nutrients(if (fiber == null) values else values + (Nutrient.FIBER to fiber))
    }

    @Test
    fun `the energy of the macros is 4, 4, 9 and 2 kcal per gram`() {
        val nutrients = food(energy = 1000.0, protein = 10.0, carbs = 20.0, fat = 30.0, fiber = 5.0)

        assertEquals(400.0, energyMismatch(nutrients)!!, CLOSE)
    }

    @Test
    fun `an unknown fibre leaves its term out`() {
        assertEquals(390.0, energyMismatch(food(energy = 1000.0, protein = 10.0, carbs = 20.0, fat = 30.0))!!, CLOSE)
    }

    @Test
    fun `no result at exactly 40 kcal, even above 20 percent`() {
        val cases =
            listOf(
                food(energy = 100.0, carbs = 35.0),
                food(energy = 100.0, carbs = 15.0),
                // Each gap is 40 kcal in decimal and a little more in binary.
                food(energy = 81.1, protein = 14.1, carbs = 11.0, fat = 2.3, fiber = 0.0),
                food(energy = 121.0, protein = 1.1, carbs = 1.0, fat = 14.8, fiber = 9.7),
                food(energy = 198.7, protein = 28.8, carbs = 17.6, fat = 5.9),
            )

        for (nutrients in cases) {
            assertNull("$nutrients", energyMismatch(nutrients))
        }
    }

    @Test
    fun `no result at exactly 20 percent, even above 40 kcal`() {
        val cases =
            listOf(
                food(energy = 300.0, carbs = 90.0),
                food(energy = 300.0, carbs = 60.0),
                // Each gap is 20 % in decimal and a little more in binary.
                food(energy = 363.0, protein = 28.1, carbs = 25.9, fat = 24.4),
                food(energy = 499.5, protein = 33.8, carbs = 36.4, fat = 13.2),
                food(energy = 445.5, protein = 34.9, carbs = 45.7, fat = 22.0, fiber = 7.1),
            )

        for (nutrients in cases) {
            assertNull("$nutrients", energyMismatch(nutrients))
        }
    }

    @Test
    fun `a gap just above 40 kcal and above 20 percent is reported, in both directions`() {
        assertEquals(140.04, energyMismatch(food(energy = 100.0, carbs = 35.01))!!, CLOSE)
        assertEquals(59.96, energyMismatch(food(energy = 100.0, carbs = 14.99))!!, CLOSE)
    }

    @Test
    fun `a gap just above 20 percent and above 40 kcal is reported, in both directions`() {
        assertEquals(360.04, energyMismatch(food(energy = 300.0, carbs = 90.01))!!, CLOSE)
        assertEquals(239.96, energyMismatch(food(energy = 300.0, carbs = 59.99))!!, CLOSE)
    }

    @Test
    fun `a gap above only one of the two thresholds is not reported`() {
        // 30 kcal is 60 % of 50, and 60 kcal is 10 % of 600.
        assertNull(energyMismatch(food(energy = 50.0, carbs = 20.0)))
        assertNull(energyMismatch(food(energy = 600.0, carbs = 165.0)))
    }

    @Test
    fun `no result when the energy or a macro is unknown`() {
        val mismatched = food(energy = 1000.0, protein = 1.0, carbs = 1.0, fat = 1.0, fiber = 1.0)

        for (nutrient in listOf(Nutrient.ENERGY, Nutrient.PROTEIN, Nutrient.CARBS, Nutrient.FAT)) {
            assertNull("$nutrient", energyMismatch(Nutrients(mismatched.values - nutrient)))
        }
    }
}
