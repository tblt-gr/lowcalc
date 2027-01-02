package io.github.tbltgr.lowcalc.core.domain.goal

import io.github.tbltgr.lowcalc.core.domain.goal.GoalSetting.ADJUSTMENT
import io.github.tbltgr.lowcalc.core.domain.goal.GoalSetting.FAT
import io.github.tbltgr.lowcalc.core.domain.goal.GoalSetting.PROTEIN
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GoalStepsTest {
    private val goal = GoalSettings(adjustment = 0.0, proteinPerKg = 2.0, fatPerKg = 1.0)
    private val reference = BodyProfile(80.0, 0.20, 0.15, 1.40).metrics()

    private fun GoalSettings.valueOf(setting: GoalSetting) =
        when (setting) {
            ADJUSTMENT -> adjustment
            PROTEIN -> proteinPerKg
            FAT -> fatPerKg
        }

    private fun downFrom(
        start: GoalSettings,
        setting: GoalSetting,
    ) = generateSequence(start) { it.decreased(setting) }.map { it.valueOf(setting) }.toList()

    private fun upFrom(
        start: GoalSettings,
        setting: GoalSetting,
    ) = generateSequence(start) { it.increased(setting) }.map { it.valueOf(setting) }.toList()

    @Test
    fun `the public bounds are the documented ones`() {
        assertEquals(-0.25..0.15, ADJUSTMENT.bounds)
        assertEquals(1.5..2.3, PROTEIN.bounds)
        assertEquals(0.7..1.5, FAT.bounds)
    }

    @Test
    fun `fifteen steps down from 0 percent give exactly minus 15 percent and its targets`() {
        val lowered = (1..15).fold(goal) { settings, _ -> checkNotNull(settings.decreased(ADJUSTMENT)) }

        assertEquals(goal.copy(adjustment = -0.15), lowered)
        assertEquals(
            Targets(2075, proteinG = 130, carbsG = 245, fatG = 65, fiberG = 29, 5, 50, isFeasible = true),
            lowered.targetsFor(reference),
        )
    }

    @Test
    fun `the adjustment moves by 1 percent without drift and stops at its bounds`() {
        val start = goal.copy(adjustment = -0.25)

        assertEquals((-25..15).map { it / 100.0 }, upFrom(start, ADJUSTMENT))
        assertEquals((-25..15).map { it / 100.0 }.reversed(), downFrom(goal.copy(adjustment = 0.15), ADJUSTMENT))
        assertNull(start.decreased(ADJUSTMENT))
        assertNull(goal.copy(adjustment = 0.15).increased(ADJUSTMENT))
    }

    @Test
    fun `protein and fat move by 0,1 g without drift and stop at their bounds`() {
        val lowest = goal.copy(proteinPerKg = 1.5, fatPerKg = 0.7)
        val highest = goal.copy(proteinPerKg = 2.3, fatPerKg = 1.5)

        assertEquals((15..23).map { it / 10.0 }, upFrom(lowest, PROTEIN))
        assertEquals((15..23).map { it / 10.0 }.reversed(), downFrom(highest, PROTEIN))
        assertEquals((7..15).map { it / 10.0 }, upFrom(lowest, FAT))
        assertEquals((7..15).map { it / 10.0 }.reversed(), downFrom(highest, FAT))
        for (setting in listOf(PROTEIN, FAT)) {
            assertNull("$setting", lowest.decreased(setting))
            assertNull("$setting", highest.increased(setting))
        }
    }

    @Test
    fun `a step changes its own setting only`() {
        assertEquals(goal.copy(adjustment = 0.01), goal.increased(ADJUSTMENT))
        assertEquals(goal.copy(proteinPerKg = 2.1), goal.increased(PROTEIN))
        assertEquals(goal.copy(fatPerKg = 0.9), goal.decreased(FAT))
    }

    @Test
    fun `a value off the steps never passes a bound`() {
        val near = GoalSettings(adjustment = -0.245, proteinPerKg = 2.25, fatPerKg = 0.75)

        assertNull(near.decreased(ADJUSTMENT))
        assertNull(near.increased(PROTEIN))
        assertNull(near.decreased(FAT))
        assertEquals(-0.235, near.increased(ADJUSTMENT)?.adjustment)
    }

    @Test
    fun `the starter goals are minus 13, 0 and plus 10 percent with 2 g of protein and 1 g of fat`() {
        assertEquals(
            listOf(goal.copy(adjustment = -0.13), goal, goal.copy(adjustment = 0.10)),
            STARTER_GOALS,
        )
    }

    @Test
    fun `the starter goals are feasible at every corner of the body data bounds`() {
        fun corners(field: BodyField) = listOf(field.bounds.start, field.bounds.endInclusive)

        var checked = 0
        for (weight in corners(BodyField.WEIGHT)) {
            for (bodyFat in corners(BodyField.BODY_FAT)) {
                for (targetBodyFat in corners(BodyField.TARGET_BODY_FAT)) {
                    for (activity in corners(BodyField.ACTIVITY)) {
                        val body = BodyProfile(weight, bodyFat, targetBodyFat, activity)
                        for (starter in STARTER_GOALS) {
                            assertTrue("$starter with $body", starter.targetsFor(body.metrics()).isFeasible)
                            checked++
                        }
                    }
                }
            }
        }
        assertEquals(48, checked)
    }
}
