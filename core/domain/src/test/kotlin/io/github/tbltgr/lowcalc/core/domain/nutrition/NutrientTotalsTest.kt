package io.github.tbltgr.lowcalc.core.domain.nutrition

import org.junit.Assert.assertEquals
import org.junit.Test

class NutrientTotalsTest {
    private fun salt(grams: Double) = Nutrients(mapOf(Nutrient.SALT to grams))

    // Known energy, unknown salt.
    private val unknownSalt = Nutrients(mapOf(Nutrient.ENERGY to 100.0))

    @Test
    fun `a total adds the known values and counts the unknown ones`() {
        val cases =
            listOf(
                listOf(salt(1.0), unknownSalt, salt(0.5)) to NutrientTotal(1.5, 1),
                listOf(salt(1.0), salt(0.5)) to NutrientTotal(1.5, 0),
                listOf(unknownSalt, salt(0.0)) to NutrientTotal(0.0, 1),
                listOf(unknownSalt, unknownSalt) to NutrientTotal(null, 2),
                emptyList<Nutrients>() to NutrientTotal(0.0, 0),
            )

        for ((foods, expected) in cases) {
            assertEquals("$foods", expected, foods.total(Nutrient.SALT))
        }
    }

    @Test
    fun `a total can be taken from a collection that is read only once`() {
        val foods = sequenceOf(salt(1.0), unknownSalt).constrainOnce().asIterable()

        assertEquals(NutrientTotal(1.0, 1), foods.total(Nutrient.SALT))
    }
}
