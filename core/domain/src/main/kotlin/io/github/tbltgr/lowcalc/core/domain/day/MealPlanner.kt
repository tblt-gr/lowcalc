package io.github.tbltgr.lowcalc.core.domain.day

import io.github.tbltgr.lowcalc.core.domain.meal.SavedMeal
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

/**
 * Meals put into days, under the rules of `docs/days.md`. Slots are known and days are created as
 * [DayRepository] says. One call is one transaction, however many dates it has: a failure on one leaves every day,
 * and the saved meals, as they were.
 */
interface MealPlanner {
    /**
     * The saved meals that are not archived, searched as `SavedMealRepository.meals` does. First those that the most
     * slots hold a copy of over the last 30 days, today included and later days not, then the order of that list.
     */
    fun mealsByUse(query: String = ""): Flow<List<SavedMeal>>

    /**
     * On each date, gives [slot] a copy of the meal, with its foods as they are stored now, in place of what it
     * held. A day without that slot gets it, added. The whole is one change of [DayRepository.lastChange].
     *
     * Throws, and writes nothing, for no date, for an unknown meal, or for a slot name that is blank or too long.
     */
    suspend fun place(
        dates: Set<LocalDate>,
        slot: String,
        mealId: Long,
    )

    /**
     * As [place], with the items of [meal] as they are and its name stored as `storedName` keeps it. With [Keep.No]
     * the copies refer to no saved meal. Undoing it does not touch the saved meal that was written.
     *
     * Throws, and writes nothing, for no date, for a slot name that is blank or too long, for a meal with
     * [problems], for a [Keep.Update] of an unknown meal, and, unless [Keep.No], for items that fail [canBeKept]
     * with the foods as they are stored.
     */
    suspend fun compose(
        dates: Set<LocalDate>,
        slot: String,
        meal: ComposedMeal,
    )

    /**
     * Replaces the meal of [slot] on [date] only. It is not a change that can be undone: [DayRepository.lastChange]
     * stays. With [Keep.No] the meal still refers to its saved meal. With [Keep.Update] the saved meal takes the
     * same name and ingredients, its foods being those stored now, while the day keeps the values of its copy.
     *
     * Throws, and writes nothing, not even the day, when there is no such slot or it holds no meal, and for what
     * [compose] refuses.
     */
    suspend fun edit(
        date: LocalDate,
        slot: String,
        meal: ComposedMeal,
    )
}
