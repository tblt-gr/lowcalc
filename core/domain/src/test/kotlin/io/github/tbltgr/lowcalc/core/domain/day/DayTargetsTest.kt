package io.github.tbltgr.lowcalc.core.domain.day

import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient
import org.junit.Assert.assertEquals
import org.junit.Test

class DayTargetsTest {
    @Test
    fun `each nutrient but total sugar has its target`() {
        val expected =
            mapOf(
                Nutrient.ENERGY to 2000,
                Nutrient.FAT to 65,
                Nutrient.CARBS to 240,
                Nutrient.SUGAR to null,
                Nutrient.FREE_SUGAR to 50,
                Nutrient.FIBER to 28,
                Nutrient.PROTEIN to 130,
                Nutrient.SALT to 5,
            )

        assertEquals(expected, Nutrient.entries.associateWith { TARGETS[it] })
    }
}
