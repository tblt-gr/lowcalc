package io.github.tbltgr.lowcalc.core.domain.goal

import io.github.tbltgr.lowcalc.core.domain.Bounds
import org.junit.Assert.assertEquals
import org.junit.Test

class BodyProfileTest {
    private val reference = BodyProfile(weightKg = 80.0, bodyFat = 0.20, targetBodyFat = 0.15, activity = 1.40)

    private val bounds =
        listOf(
            Bounds("weightKg", 35.0, 250.0) { reference.copy(weightKg = it) },
            Bounds("bodyFat", 0.05, 0.60) { reference.copy(bodyFat = it) },
            Bounds("targetBodyFat", 0.05, 0.40) { reference.copy(targetBodyFat = it) },
            Bounds("activity", 1.15, 1.80) { reference.copy(activity = it) },
        )

    @Test
    fun `reference profile gives the documented metrics`() {
        val metrics = reference.metrics()

        assertEquals(64.0, metrics.leanMassKg, 1e-9)
        assertEquals(75.29, metrics.targetWeightKg, 0.01)
        assertEquals(1752.4, metrics.basalKcal, 1e-9)
        assertEquals(2453.36, metrics.maintenanceKcal, 1e-9)
    }

    @Test
    fun `values on the bounds are accepted`() = bounds.forEach { it.assertAccepted() }

    @Test
    fun `values outside the bounds and non finite values are rejected`() = bounds.forEach { it.assertRejected() }
}
