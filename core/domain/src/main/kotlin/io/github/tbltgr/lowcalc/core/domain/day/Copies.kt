package io.github.tbltgr.lowcalc.core.domain.day

import io.github.tbltgr.lowcalc.core.domain.meal.MealIngredient
import io.github.tbltgr.lowcalc.core.domain.meal.SavedMeal
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrients
import io.github.tbltgr.lowcalc.core.domain.schema.SchemaSlot
import java.time.LocalDate

/** A copy of the ingredient, with the values of its food as it is. Nothing done to the food afterwards shows. */
fun MealIngredient.toDayItem(): DayItem =
    // The values are copied: whoever made the food may still hold the map they are in.
    DayItem(food.name, food.base, quantity, Nutrients(food.nutrients.values.toMap()), food.id)

/** A copy of the meal, which keeps its id. Nothing done to the meal or to its foods afterwards shows. */
fun SavedMeal.toDayMeal(): DayMeal = DayMeal(name, ingredients.map { it.toDayItem() }, id)

/**
 * The day that [date] starts with: the slots of [schema] in their order. From [today] on, each holds a copy of its
 * default meal. A past day has every slot empty: it never holds a meal that nobody chose.
 */
fun newDay(
    date: LocalDate,
    today: LocalDate,
    targets: DayTargets,
    schema: List<SchemaSlot>,
): Day {
    val isPast = date < today
    val slots =
        schema.map { slot ->
            DaySlot(slot.name, added = false, meal = if (isPast) null else slot.defaultMeal?.toDayMeal())
        }
    return Day(date, targets, slots)
}
