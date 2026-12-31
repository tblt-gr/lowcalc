package io.github.tbltgr.lowcalc.core.domain.food

import io.github.tbltgr.lowcalc.core.domain.nutrition.FoodBase
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrients
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class FoodTest {
    private fun food(values: Map<Nutrient, Double>) =
        Food(
            id = 1,
            name = "Invented biscuit",
            base = FoodBase.G100,
            barcode = null,
            nutrients = Nutrients(values),
            origin = FoodOrigin.IMPORT,
            createdAt = Instant.EPOCH,
            updatedAt = Instant.EPOCH,
            archivedAt = null,
        )

    @Test
    fun `a food with energy and the three macros is complete, even without the other values`() {
        assertFalse(food(COMPLETE).isIncomplete)
        assertFalse(food(COMPLETE.mapValues { 0.0 }).isIncomplete)
    }

    @Test
    fun `a food without energy or a macro is incomplete`() {
        for (nutrient in COMPLETE.keys) {
            assertTrue("$nutrient", food(COMPLETE - nutrient).isIncomplete)
        }
    }
}
