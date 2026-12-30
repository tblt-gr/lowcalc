package io.github.tbltgr.lowcalc.core.domain.nutrition

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class NutrientsTest {
    private val food = Nutrients(mapOf(Nutrient.ENERGY to 10.0, Nutrient.PROTEIN to 20.0, Nutrient.SALT to 0.0))

    @Test
    fun `a food given per 100 g or 100 ml is scaled by hundredths of the quantity`() {
        for (base in listOf(FoodBase.G100, FoodBase.ML100)) {
            val eaten = food.forQuantity(base, 150.0)

            assertEquals("$base", 31.0, eaten[Nutrient.PROTEIN])
            assertEquals("$base", 15.0, eaten[Nutrient.ENERGY])
        }
    }

    @Test
    fun `a food given per piece is multiplied by the number of pieces`() {
        assertEquals(20.0, food.forQuantity(FoodBase.PIECE, 2.0)[Nutrient.ENERGY])
    }

    @Test
    fun `an unknown value stays unknown and a known zero stays zero`() {
        val eaten = food.forQuantity(FoodBase.G100, 150.0)

        assertNull(eaten[Nutrient.FIBER])
        assertEquals(0.0, eaten[Nutrient.SALT])
    }

    @Test
    fun `a quantity that is not a positive number is rejected`() {
        for (quantity in listOf(-1.0, 0.0, Double.NaN, Double.POSITIVE_INFINITY)) {
            for (base in FoodBase.entries) {
                val error =
                    assertThrows("$base x $quantity", IllegalArgumentException::class.java) {
                        food.forQuantity(base, quantity)
                    }
                assertTrue(error.message, "quantity" in error.message.orEmpty())
            }
        }
    }

    @Test
    fun `a negative or non finite nutrient value is rejected`() {
        for (value in listOf(-0.1, Double.NaN, Double.POSITIVE_INFINITY)) {
            val error =
                assertThrows("value $value", IllegalArgumentException::class.java) {
                    Nutrients(mapOf(Nutrient.FIBER to value))
                }
            assertTrue(error.message, "FIBER" in error.message.orEmpty())
        }
    }
}
