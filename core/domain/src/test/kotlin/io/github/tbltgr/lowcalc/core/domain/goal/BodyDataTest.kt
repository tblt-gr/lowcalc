package io.github.tbltgr.lowcalc.core.domain.goal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BodyDataTest {
    @Test
    fun `the public bounds are the documented ones`() {
        assertEquals(35.0..250.0, BodyField.WEIGHT.bounds)
        assertEquals(0.05..0.60, BodyField.BODY_FAT.bounds)
        assertEquals(0.05..0.40, BodyField.TARGET_BODY_FAT.bounds)
        assertEquals(1.15..1.80, BodyField.ACTIVITY.bounds)
    }

    @Test
    fun `there are five activity levels, and any other factor has none`() {
        assertEquals(listOf(1.15, 1.25, 1.40, 1.55, 1.70), ActivityLevel.entries.map { it.factor })
        for (level in ActivityLevel.entries) {
            assertEquals(level, activityLevelOf(level.factor))
        }
        for (factor in listOf(1.35, 1.401, 1.80, 0.0, Double.NaN)) {
            assertNull("$factor", activityLevelOf(factor))
        }
    }

    @Test
    fun `a fraction and its percentage are converted without drift`() {
        assertEquals(29.0, percentOf(0.29), 0.0)
        assertEquals(0.29, fractionOf(29.0), 0.0)
        assertEquals(-13.0, percentOf(-0.13), 0.0)
        assertEquals(-0.13, fractionOf(-13.0), 0.0)
        assertEquals(0.0, percentOf(0.0), 0.0)
    }

    @Test
    fun `every tenth of a percent from 5 to 60 comes back unchanged`() {
        for (tenths in 50..600) {
            val percent = tenths / 10.0
            assertEquals(percent, percentOf(fractionOf(percent)), 0.0)
            assertEquals("fraction of $percent", tenths / 1000.0, fractionOf(percent), 0.0)
        }
    }

    @Test
    fun `every whole adjustment comes back unchanged`() {
        for (percent in -25..15) {
            assertEquals(percent / 100.0, fractionOf(percent.toDouble()), 0.0)
            assertEquals(percent.toDouble(), percentOf(percent / 100.0), 0.0)
        }
    }

    @Test
    fun `body metrics are displayed with weights to 0,1 kg and energies to 1 kcal`() {
        val rounded = BodyProfile(80.0, 0.20, 0.15, 1.40).metrics().rounded()

        assertEquals(BodyMetrics(64.0, 75.3, 1752.0, 2453.0), rounded)
    }

    @Test
    fun `body metrics round halves up, as the rest of the domain`() {
        // 64.05 and 70.15 are held just below the half.
        val rounded = BodyMetrics(64.05, 70.15, 1752.5, 2453.49).rounded()

        assertEquals(BodyMetrics(64.1, 70.2, 1753.0, 2453.0), rounded)
        assertEquals(2454.0, BodyMetrics(64.0, 75.3, 1752.0, 2453.5).rounded().maintenanceKcal, 0.0)
    }
}
