package io.github.tbltgr.lowcalc.core.domain.meal

import io.github.tbltgr.lowcalc.core.domain.nutrition.FoodBase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QuantitiesTest {
    @Test
    fun `a food starts at 100 g, 100 ml or 1 piece`() {
        assertEquals(
            mapOf(FoodBase.G100 to 100.0, FoodBase.ML100 to 100.0, FoodBase.PIECE to 1.0),
            FoodBase.entries.associateWith { it.defaultQuantity },
        )
    }

    @Test
    fun `a quantity moves by 10 g, 10 ml or 1 piece`() {
        assertEquals(
            mapOf(FoodBase.G100 to 10.0, FoodBase.ML100 to 10.0, FoodBase.PIECE to 1.0),
            FoodBase.entries.associateWith { it.quantityStep },
        )
    }

    @Test
    fun `steps down stay exact decimals and stop before 0`() {
        fun FoodBase.downFrom(quantity: Double) = generateSequence(quantity) { decreased(it) }.drop(1).toList()
        val grams = listOf(90.1, 80.1, 70.1, 60.1, 50.1, 40.1, 30.1, 20.1, 10.1, 0.1)

        assertEquals(grams, FoodBase.G100.downFrom(100.1))
        assertEquals(grams, FoodBase.ML100.downFrom(100.1))
        assertEquals(listOf(3.3, 2.3, 1.3, 0.3), FoodBase.PIECE.downFrom(4.3))
    }

    @Test
    fun `a step up stays an exact decimal`() {
        assertEquals(11.12, FoodBase.G100.increased(1.12))
        assertEquals(11.12, FoodBase.ML100.increased(1.12))
        assertEquals(1.14, FoodBase.PIECE.increased(0.14))
    }

    @Test
    fun `there is no step down to 0 or below`() {
        for (base in FoodBase.entries) {
            val step = base.quantityStep

            assertNull("$base", base.decreased(step))
            assertNull("$base", base.decreased(step / 2))
            assertEquals("$base", 0.5, base.decreased(step + 0.5))
        }
    }

    @Test
    fun `there is no step up above the maximum`() {
        for (base in FoodBase.entries) {
            val step = base.quantityStep

            assertEquals("$base", MAX_QUANTITY, base.increased(MAX_QUANTITY - step))
            assertNull("$base", base.increased(MAX_QUANTITY - step + 0.5))
            assertNull("$base", base.increased(MAX_QUANTITY))
        }
    }

    @Test
    fun `a step from an invalid quantity gives a valid one or none`() {
        for (quantity in listOf(Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY, 1e307, -50.0)) {
            assertNull("$quantity", FoodBase.G100.increased(quantity))
            assertNull("$quantity", FoodBase.G100.decreased(quantity))
        }
        assertEquals(10.0, FoodBase.G100.increased(0.0))
        assertNull(FoodBase.G100.decreased(0.0))
        assertEquals(MAX_QUANTITY, FoodBase.G100.decreased(MAX_QUANTITY + 10))
    }
}
