package io.github.tbltgr.lowcalc.core.domain.day

import io.github.tbltgr.lowcalc.core.domain.goal.EnergyStatus
import io.github.tbltgr.lowcalc.core.domain.goal.energyStatus
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient
import io.github.tbltgr.lowcalc.core.domain.nutrition.NutrientTotal
import io.github.tbltgr.lowcalc.core.domain.nutrition.total
import io.github.tbltgr.lowcalc.core.domain.text.normalizeName

fun DayMeal.total(nutrient: Nutrient): NutrientTotal = items.total(nutrient)

/** The total of every meal of the day. Nothing is rounded before the sum. */
fun Day.total(nutrient: Nutrient): NutrientTotal = slots.flatMap { it.items }.total(nutrient)

/** Where the day stands against its energy target. Only the energy that is known counts. */
fun Day.energyStatus(): EnergyStatus = statusOf(slots.flatMap { it.items })

/** [energyStatus] with [meal] in place of what [slot] holds, or added when the day has no such slot. */
fun Day.energyStatusWith(
    slot: String,
    meal: DayMeal,
): EnergyStatus {
    val replaced = normalizeName(slot)
    val others = slots.filter { normalizeName(it.name) != replaced }
    return statusOf(others.flatMap { it.items } + meal.items)
}

/** What the slot holds, nothing when it is empty. */
internal val DaySlot.items: List<DayItem>
    get() = meal?.items.orEmpty()

private fun List<DayItem>.total(nutrient: Nutrient): NutrientTotal = map { it.eaten }.total(nutrient)

private fun Day.statusOf(items: List<DayItem>): EnergyStatus {
    val known = items.mapNotNull { it.eaten[Nutrient.ENERGY] }.sum()
    return energyStatus(targets.energyRule, targets.energyKcal, known)
}
