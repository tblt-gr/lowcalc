package io.github.tbltgr.lowcalc.core.domain.day

import io.github.tbltgr.lowcalc.core.domain.goal.EnergyRule
import io.github.tbltgr.lowcalc.core.domain.meal.MAX_QUANTITY
import io.github.tbltgr.lowcalc.core.domain.meal.isValidQuantity
import io.github.tbltgr.lowcalc.core.domain.nutrition.FoodBase
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrients
import io.github.tbltgr.lowcalc.core.domain.nutrition.forQuantity
import java.time.LocalDate

/** What a day copies from the goal followed: its name, its energy rule and its targets. */
data class DayTargets(
    val goalName: String,
    val energyRule: EnergyRule,
    val energyKcal: Int,
    val proteinG: Int,
    val carbsG: Int,
    val fatG: Int,
    val fiberG: Int,
    val saltG: Int,
    val freeSugarG: Int,
)

/** The target of [nutrient], in kcal or grams. Total sugar has none. */
operator fun DayTargets.get(nutrient: Nutrient): Int? =
    when (nutrient) {
        Nutrient.ENERGY -> energyKcal
        Nutrient.FAT -> fatG
        Nutrient.CARBS -> carbsG
        Nutrient.SUGAR -> null
        Nutrient.FREE_SUGAR -> freeSugarG
        Nutrient.FIBER -> fiberG
        Nutrient.PROTEIN -> proteinG
        Nutrient.SALT -> saltG
    }

/**
 * An ingredient of a meal of a day: a copy of its food, which need not exist any more. [nutrients] are for the
 * [base], and [quantity] is in grams, millilitres or pieces. A meal being composed may hold an invalid one.
 */
data class DayItem(
    val name: String,
    val base: FoodBase,
    val quantity: Double,
    val nutrients: Nutrients,
    val foodId: Long?,
) {
    /** What the quantity holds. Only for a quantity above 0 and at most `MAX_QUANTITY`. */
    val eaten: Nutrients
        get() {
            require(quantity.isValidQuantity()) { "quantity must be above 0 and at most $MAX_QUANTITY, was $quantity" }
            return nutrients.forQuantity(base, quantity)
        }
}

/** A meal of a day. [savedMealId] is the saved meal it was copied from or saved as, if any. */
data class DayMeal(
    val name: String,
    val items: List<DayItem>,
    val savedMealId: Long?,
)

/** [added] is true for a slot that did not come from the schema. Without a [meal], the slot is empty. */
data class DaySlot(
    val name: String,
    val added: Boolean,
    val meal: DayMeal?,
)

data class Day(
    val date: LocalDate,
    val targets: DayTargets,
    val slots: List<DaySlot>,
)

/** A date as it is read. Reading writes nothing. */
sealed interface DayView {
    data class Stored(
        val day: Day,
    ) : DayView

    /** Today or a later day that is not stored, built from the schema and the goal followed now. */
    data class Preview(
        val day: Day,
    ) : DayView

    /** A past day that is not stored. */
    data class Untracked(
        val date: LocalDate,
    ) : DayView

    /** Today or a later day that is not stored, and no goal to build it with. */
    data object NoGoal : DayView
}
