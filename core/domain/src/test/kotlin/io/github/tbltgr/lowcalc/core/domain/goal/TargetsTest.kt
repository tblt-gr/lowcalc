package io.github.tbltgr.lowcalc.core.domain.goal

import org.junit.Assert.assertEquals
import org.junit.Test

class TargetsTest {
    private val reference = BodyProfile(80.0, 0.20, 0.15, 1.40).metrics()

    private fun targets(
        energy: Int,
        protein: Int,
        carbs: Int,
        fat: Int,
        fiber: Int,
        isFeasible: Boolean = true,
    ) = Targets(energy, protein, carbs, fat, fiber, saltG = 5, freeSugarG = 50, isFeasible = isFeasible)

    // Only the lean mass and the maintenance take part in the targets.
    private fun metrics(
        leanMassKg: Double,
        maintenanceKcal: Double,
    ) = BodyMetrics(leanMassKg, targetWeightKg = 70.0, basalKcal = 1700.0, maintenanceKcal = maintenanceKcal)

    @Test
    fun `reference goals give the documented targets`() {
        val rows =
            listOf(
                -0.15 to targets(2075, protein = 130, carbs = 245, fat = 65, fiber = 29),
                0.0 to targets(2450, protein = 130, carbs = 340, fat = 65, fiber = 34),
                0.10 to targets(2700, protein = 130, carbs = 405, fat = 65, fiber = 38),
            )

        for ((adjustment, expected) in rows) {
            val goal = GoalSettings(adjustment, proteinPerKg = 2.0, fatPerKg = 1.0)
            assertEquals("adjustment $adjustment", expected, goal.targetsFor(reference))
        }
    }

    @Test
    fun `a target halfway between two steps is rounded up`() {
        val goal = GoalSettings(adjustment = 0.0, proteinPerKg = 2.0, fatPerKg = 1.0)

        assertEquals("energy 2012.5", 2025, goal.targetsFor(metrics(64.0, 2012.5)).energyKcal)
        assertEquals("protein 97.5", 100, goal.targetsFor(metrics(48.75, 2450.0)).proteinG)
        assertEquals("fat 62.5", 65, goal.targetsFor(metrics(62.5, 2450.0)).fatG)
        assertEquals("carbs 357.5", 360, goal.targetsFor(metrics(60.0, 2450.0)).carbsG)
    }

    @Test
    fun `an exact half that floating point holds just below is still rounded up`() {
        fun targets(
            weightKg: Double,
            bodyFat: Double,
            proteinPerKg: Double,
            fatPerKg: Double,
        ) = GoalSettings(0.0, proteinPerKg, fatPerKg)
            .targetsFor(BodyProfile(weightKg, bodyFat, targetBodyFat = 0.15, activity = 1.40).metrics())

        // 2.0 x 116.25 kg of lean mass, computed as 232.49999999999997.
        assertEquals("protein 232.5", 235, targets(125.0, 0.07, 2.0, 1.0).proteinG)
        // 1.5 x 85 kg, computed as 127.49999999999997.
        assertEquals("fat 127.5", 130, targets(125.0, 0.32, 2.0, 1.5).fatG)
        // (1325 - 4 x 36.225 - 9 x 18.9) / 4, computed as 252.49999999999997.
        val carbs = GoalSettings(0.0, 2.3, 1.2).targetsFor(metrics(35.0 * (1 - 0.55), 1325.0)).carbsG
        assertEquals("carbs 252.5", 255, carbs)
    }

    @Test
    fun `a target just below a half is rounded down`() {
        // 2.0 x 116.24995 kg of lean mass is 232.4999 g.
        val targets = GoalSettings(0.0, 2.0, 1.0).targetsFor(metrics(116.24995, 2450.0))

        assertEquals(230, targets.proteinG)
    }

    @Test
    fun `the adjustment applies to the unrounded maintenance energy`() {
        // 2426.48 x 0.85 = 2062.508 gives 2075. From 2426 kcal it would be 2062.1, hence 2050.
        val targets = GoalSettings(-0.15, 2.0, 1.0).targetsFor(metrics(64.0, 2426.48))

        assertEquals(2075, targets.energyKcal)
    }

    @Test
    fun `fibre follows the rounded energy target and rounds halves up`() {
        val targets = GoalSettings(0.0, 2.0, 1.0).targetsFor(metrics(64.0, 2240.0))

        assertEquals(2250, targets.energyKcal)
        assertEquals("14 x 2250 / 1000 = 31.5", 32, targets.fiberG)
    }

    @Test
    fun `negative carbs give a zero target and an infeasible goal`() {
        val metrics = BodyProfile(120.0, 0.05, 0.05, 1.15).metrics()

        val targets = GoalSettings(-0.25, 2.3, 1.5).targetsFor(metrics)

        assertEquals(targets(2450, protein = 260, carbs = 0, fat = 170, fiber = 34, isFeasible = false), targets)
    }

    @Test
    fun `carbs that would round to zero are still infeasible when negative`() {
        // Carbs are -0.55 g before rounding.
        val metrics = BodyProfile(83.0, 0.07, 0.07, 1.15).metrics()

        val targets = GoalSettings(-0.25, 2.3, 1.5).targetsFor(metrics)

        assertEquals(targets(1750, protein = 180, carbs = 0, fat = 115, fiber = 25, isFeasible = false), targets)
    }

    @Test
    fun `carbs of exactly zero are feasible`() {
        // 4 x 100 + 9 x 50 = 850 kcal, the whole energy target.
        val targets = GoalSettings(0.0, 2.0, 1.0).targetsFor(metrics(50.0, 850.0))

        assertEquals(targets(850, protein = 100, carbs = 0, fat = 50, fiber = 12), targets)
    }
}
