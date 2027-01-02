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
    fun `a quantity moves by 1 or 10 g or ml, and by 1 piece`() {
        assertEquals(
            mapOf(
                FoodBase.G100 to listOf(1.0, 10.0),
                FoodBase.ML100 to listOf(1.0, 10.0),
                FoodBase.PIECE to listOf(1.0),
            ),
            FoodBase.entries.associateWith { it.quantitySteps },
        )
    }

    @Test
    fun `each step of 70,1 stays an exact decimal`() {
        assertEquals(71.1, 70.1.increasedBy(1.0))
        assertEquals(69.1, 70.1.decreasedBy(1.0))
        assertEquals(80.1, 70.1.increasedBy(10.0))
        assertEquals(60.1, 70.1.decreasedBy(10.0))
    }

    @Test
    fun `a bound stops only the steps that would pass it`() {
        assertEquals(4.0, 5.0.decreasedBy(1.0))
        assertNull(5.0.decreasedBy(10.0))
        assertEquals(MAX_QUANTITY, (MAX_QUANTITY - 5).increasedBy(1.0)?.plus(4))
        assertNull((MAX_QUANTITY - 5).increasedBy(10.0))
    }

    @Test
    fun `steps down stay exact decimals and stop before 0`() {
        fun downFrom(
            quantity: Double,
            step: Double,
        ) = generateSequence(quantity) { it.decreasedBy(step) }.drop(1).toList()
        val grams = listOf(90.1, 80.1, 70.1, 60.1, 50.1, 40.1, 30.1, 20.1, 10.1, 0.1)

        assertEquals(grams, downFrom(100.1, 10.0))
        assertEquals(listOf(3.3, 2.3, 1.3, 0.3), downFrom(4.3, 1.0))
    }

    @Test
    fun `a step up stays an exact decimal`() {
        assertEquals(11.12, 1.12.increasedBy(10.0))
        assertEquals(1.14, 0.14.increasedBy(1.0))
    }

    @Test
    fun `there is no step down to 0 or below`() {
        for (step in allSteps) {
            assertNull("$step", step.decreasedBy(step))
            assertNull("$step", (step / 2).decreasedBy(step))
            assertEquals("$step", 0.5, (step + 0.5).decreasedBy(step))
        }
    }

    @Test
    fun `there is no step up above the maximum`() {
        for (step in allSteps) {
            assertEquals("$step", MAX_QUANTITY, (MAX_QUANTITY - step).increasedBy(step))
            assertNull("$step", (MAX_QUANTITY - step + 0.5).increasedBy(step))
            assertNull("$step", MAX_QUANTITY.increasedBy(step))
        }
    }

    @Test
    fun `a step from an invalid quantity gives a valid one or none`() {
        for (quantity in listOf(Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY, 1e307, -50.0)) {
            assertNull("$quantity", quantity.increasedBy(10.0))
            assertNull("$quantity", quantity.decreasedBy(10.0))
        }
        assertEquals(10.0, 0.0.increasedBy(10.0))
        assertNull(0.0.decreasedBy(10.0))
        assertEquals(MAX_QUANTITY, (MAX_QUANTITY + 10).decreasedBy(10.0))
    }

    private val allSteps = FoodBase.entries.flatMap { it.quantitySteps }.distinct()
}
