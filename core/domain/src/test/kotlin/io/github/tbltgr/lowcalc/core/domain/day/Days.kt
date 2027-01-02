package io.github.tbltgr.lowcalc.core.domain.day

import io.github.tbltgr.lowcalc.core.domain.goal.EnergyRule
import io.github.tbltgr.lowcalc.core.domain.nutrition.FoodBase
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrients
import java.time.LocalDate

/** A fictional date, and fictional targets that differ from each other. */
internal val DATE: LocalDate = LocalDate.of(2027, 3, 10)

internal val TARGETS =
    DayTargets(
        goalName = "Invented goal",
        energyRule = EnergyRule.MAXIMUM,
        energyKcal = 2000,
        proteinG = 130,
        carbsG = 240,
        fatG = 65,
        fiberG = 28,
        saltG = 5,
        freeSugarG = 50,
    )

/** 100 g by default, so that the values given are those eaten. */
internal fun item(
    vararg values: Pair<Nutrient, Double>,
    name: String = "Invented rice",
    foodId: Long? = null,
    quantity: Double = 100.0,
    base: FoodBase = FoodBase.G100,
) = DayItem(name, base, quantity, Nutrients(values.toMap()), foodId)

internal fun meal(vararg items: DayItem) = DayMeal("Invented meal", items.toList(), savedMealId = null)

/** A slot without item is an empty one. */
internal fun slot(
    name: String,
    vararg items: DayItem,
) = DaySlot(name, added = false, meal = if (items.isEmpty()) null else meal(*items))

internal fun day(
    vararg slots: DaySlot,
    targets: DayTargets = TARGETS,
) = Day(DATE, targets, slots.toList())
