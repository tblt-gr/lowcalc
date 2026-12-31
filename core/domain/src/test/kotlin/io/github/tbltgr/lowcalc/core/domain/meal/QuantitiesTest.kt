package io.github.tbltgr.lowcalc.core.domain.meal

import io.github.tbltgr.lowcalc.core.domain.nutrition.FoodBase
import org.junit.Assert.assertEquals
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
}
