package io.github.tbltgr.lowcalc.core.domain.nutrition

import org.junit.Assert.assertEquals
import org.junit.Test

class NutrientOrderTest {
    @Test
    fun followsFrenchNutritionLabel() {
        assertEquals(
            listOf(
                Nutrient.ENERGY,
                Nutrient.FAT,
                Nutrient.CARBS,
                Nutrient.SUGAR,
                Nutrient.FREE_SUGAR,
                Nutrient.FIBER,
                Nutrient.PROTEIN,
                Nutrient.SALT,
            ),
            Nutrient.entries,
        )
    }
}
