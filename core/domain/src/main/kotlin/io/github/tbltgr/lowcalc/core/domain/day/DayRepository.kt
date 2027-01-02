package io.github.tbltgr.lowcalc.core.domain.day

import io.github.tbltgr.lowcalc.core.domain.schema.SlotNameProblem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import java.time.LocalDate

enum class DayChange { CLEARED, SLOT_REMOVED, PLACED }

/**
 * A change that can be undone, as the message that offers it names it: [slot] is the name of its slot, [mealName]
 * that of the meal taken away or placed, null for a removed slot, and [dates] the days it changed. What undoing
 * takes stays with the implementation.
 */
interface DayUndo {
    val change: DayChange
    val slot: String
    val mealName: String?
    val dates: Set<LocalDate>
}

/**
 * The days, under the rules of `docs/days.md`. A slot is known by its date and its name, compared with
 * `normalizeName`, so that a call means the same on a preview and on a stored day.
 *
 * One call is one transaction. A call that changes a day that is not stored first creates it, with the targets of
 * the goal followed now. Without a goal to give them, it throws and writes nothing, except [openToday], which does
 * nothing.
 */
interface DayRepository {
    /**
     * Writes nothing. It emits again when the day changes, and a [DayView.Preview] also when the schema, a default
     * meal, one of its foods or the followed goal changes. Today is read when the collection starts: a screen that
     * comes back collects again.
     */
    fun day(date: LocalDate): Flow<DayView>

    /** Stores today, with the default meals, if it is not stored. Two calls, even together, create one day. */
    suspend fun openToday()

    /**
     * Stores a past day with its slots empty. Does nothing on a day already stored, and throws, writing nothing,
     * for today or a later day.
     */
    suspend fun fill(date: LocalDate)

    /**
     * Adds an empty slot, last, and returns null. When [name] has a [SlotNameProblem] among the slots of the day,
     * returns it and writes nothing.
     */
    suspend fun addSlot(
        date: LocalDate,
        name: String,
    ): SlotNameProblem?

    /**
     * Takes the meal of [slot] away and keeps the slot. An added slot already empty is removed. Either becomes
     * [lastChange]. On an empty slot of the schema, or one that the day does not have, nothing happens.
     */
    suspend fun clear(
        date: LocalDate,
        slot: String,
    )

    /**
     * The last change that can be undone, made here or by [MealPlanner], or null. Held in memory only: it is gone
     * with the app.
     */
    val lastChange: StateFlow<DayUndo?>

    /**
     * On each date of [change], gives the slot back what it held before, only if it still holds what the change
     * wrote: a slot changed since is left as it is. A removed slot comes back at its place. A slot or a day that the
     * change created goes away if nothing else was done to it since. Targets are left as they are. An older change
     * can be undone after a newer one, without touching the newer.
     *
     * Then clears [lastChange] if it is still [change]. A failure writes nothing and leaves [lastChange].
     */
    suspend fun undo(change: DayUndo)

    /** Clears [lastChange] if it is still [change]. The days are left as they are. */
    fun forget(change: DayUndo)
}
