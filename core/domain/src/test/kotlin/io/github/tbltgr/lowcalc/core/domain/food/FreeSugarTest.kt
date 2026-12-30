package io.github.tbltgr.lowcalc.core.domain.food

import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrients
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FreeSugarTest {
    private fun choice(
        free: Double?,
        sugar: Double?,
    ): FreeSugar? {
        val values = listOf(Nutrient.FREE_SUGAR to free, Nutrient.SUGAR to sugar)
        return Nutrients(values.mapNotNull { (nutrient, value) -> value?.let { nutrient to it } }.toMap())
            .freeSugarChoice()
    }

    @Test
    fun `zero reads back as none, whatever the total sugar`() {
        for (sugar in listOf(null, 0.0, 12.0)) {
            assertEquals("$sugar", FreeSugar.None, choice(free = 0.0, sugar = sugar))
        }
        assertEquals(FreeSugar.None, choice(free = -0.0, sugar = 12.0))
    }

    @Test
    fun `a value equal to a known total sugar reads back as all`() {
        assertEquals(FreeSugar.All, choice(free = 12.0, sugar = 12.0))
        assertEquals(FreeSugar.All, choice(free = 0.1 + 0.2, sugar = 0.3))
        assertEquals(FreeSugar.All, choice(free = 0.3, sugar = 0.1 + 0.2))
    }

    @Test
    fun `another value reads back as that value`() {
        assertEquals(FreeSugar.Value(5.0), choice(free = 5.0, sugar = 12.0))
        assertEquals(FreeSugar.Value(11.9), choice(free = 11.9, sugar = 12.0))
        assertEquals(FreeSugar.Value(12.0), choice(free = 12.0, sugar = null))
    }

    @Test
    fun `an unknown free sugar is no choice, not none`() {
        for (sugar in listOf(null, 0.0, 12.0)) {
            assertNull("$sugar", choice(free = null, sugar = sugar))
        }
    }
}
