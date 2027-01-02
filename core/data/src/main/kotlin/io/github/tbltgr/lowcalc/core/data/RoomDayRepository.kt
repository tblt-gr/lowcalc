package io.github.tbltgr.lowcalc.core.data

import androidx.room3.withReadTransaction
import io.github.tbltgr.lowcalc.core.data.db.LowCalcDatabase
import io.github.tbltgr.lowcalc.core.domain.day.DayChange
import io.github.tbltgr.lowcalc.core.domain.day.DayRepository
import io.github.tbltgr.lowcalc.core.domain.day.DaySlot
import io.github.tbltgr.lowcalc.core.domain.day.DayUndo
import io.github.tbltgr.lowcalc.core.domain.day.DayView
import io.github.tbltgr.lowcalc.core.domain.day.Today
import io.github.tbltgr.lowcalc.core.domain.day.newDay
import io.github.tbltgr.lowcalc.core.domain.meal.SavedMealRepository
import io.github.tbltgr.lowcalc.core.domain.schema.SlotNameProblem
import io.github.tbltgr.lowcalc.core.domain.schema.slotNameProblem
import io.github.tbltgr.lowcalc.core.domain.text.normalizeName
import io.github.tbltgr.lowcalc.core.domain.text.storedName
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate

// Every table that a day or a preview of one is read from.
private val VIEW_TABLES =
    arrayOf(
        "day",
        "day_slot",
        "day_item",
        "schema_slot",
        "saved_meal",
        "saved_meal_item",
        "food",
        "profile",
        "goal",
    )

internal class RoomDayRepository(
    private val database: LowCalcDatabase,
    meals: SavedMealRepository,
    private val history: DayHistory,
    private val today: Today,
) : DayRepository {
    private val writes = DayWrites(database, meals)

    override fun day(date: LocalDate): Flow<DayView> =
        flow {
            val now = today.date()
            val changes = database.invalidationTracker.createFlow(*VIEW_TABLES)
            emitAll(changes.map { database.withReadTransaction { view(date, now) } })
        }.distinctUntilChanged()

    override suspend fun openToday() {
        history.write(
            database,
            record = { opened: Pair<LocalDate, Boolean>? ->
                opened?.let { (date, stored) -> history.keep(date, stored = stored) }
            },
        ) {
            val date = today.date()
            when {
                writes.isStored(date) -> date to false
                writes.targets() == null -> null
                else -> date to true.also { writes.create(date, date) }
            }
        }
    }

    override suspend fun fill(date: LocalDate) {
        history.write(database, record = { stored: Boolean -> if (stored) history.keep(date, stored = true) }) {
            val now = today.date()
            require(date < now) { "Only a past day is filled, and $date is not before $now" }
            val missing = !writes.isStored(date)
            if (missing) writes.create(date, now)
            missing
        }
    }

    override suspend fun addSlot(
        date: LocalDate,
        name: String,
    ): SlotNameProblem? =
        history
            .write(
                database,
                record = { (problem, stored): Pair<SlotNameProblem?, Boolean> ->
                    if (problem == null) history.keep(date, name, stored)
                },
            ) {
                val day = writes.read(date)
                val names = day?.slots?.map { it.name } ?: writes.schema().map { it.name }
                val problem = slotNameProblem(name, names)
                if (problem == null) {
                    if (day == null) writes.create(date, today.date())
                    val slot = DaySlot(storedName(name), added = true, meal = null)
                    writes.write(date, slot, writes.nextPosition(date, history.takenPosition(date)))
                }
                problem to (day == null)
            }.first

    override suspend fun clear(
        date: LocalDate,
        slot: String,
    ) {
        history.write(database, record = { step: SlotStep? -> step?.let(::recordClear) }) {
            // Read once: a day judged as today's would else be stored as a past one after midnight.
            val now = today.date()
            if (!holdsSomething(date, slot, now)) return@write null
            val created = if (writes.isStored(date)) null else writes.create(date, now)
            writes.step(date, slot, created) { before ->
                val row = checkNotNull(before).slot
                if (row.mealName == null) {
                    writes.delete(date, slot)
                } else {
                    writes.write(date, DaySlot(row.name, row.added, meal = null), row.position)
                }
            }
        }
    }

    override val lastChange: StateFlow<DayUndo?> get() = history.lastChange

    override suspend fun undo(change: DayUndo) {
        history.write(database, record = { stale: Set<LocalDate> -> history.undone(change, stale) }) {
            history
                .due(change)
                .filterNot { putBack(it) }
                .map { it.step.date }
                .toSet()
        }
    }

    override fun forget(change: DayUndo) = history.forget(change)

    private suspend fun view(
        date: LocalDate,
        now: LocalDate,
    ): DayView {
        val stored = writes.read(date)
        if (stored != null) return DayView.Stored(stored)
        if (date < now) return DayView.Untracked(date)
        val targets = writes.targets() ?: return DayView.NoGoal
        return DayView.Preview(newDay(date, now, targets.toDayTargets(), writes.schema()))
    }

    /** Whether clearing has something to take away: on a day not stored, the default meal that it would get. */
    private suspend fun holdsSomething(
        date: LocalDate,
        slot: String,
        now: LocalDate,
    ): Boolean {
        if (writes.isStored(date)) {
            val row = writes.copy(date, slot)?.slot
            return row != null && (row.mealName != null || row.added)
        }
        val key = normalizeName(slot)
        return date >= now && writes.schema().any { normalizeName(it.name) == key && it.defaultMeal != null }
    }

    private fun recordClear(step: SlotStep) {
        val before = checkNotNull(step.before).slot
        val change = if (step.after == null) DayChange.SLOT_REMOVED else DayChange.CLEARED
        history.record(change, before.name, before.mealName, listOf(step))
    }

    /** False, writing nothing, when the slot is no longer what the change left: rows written behind the history. */
    private suspend fun putBack(due: DueStep): Boolean {
        val step = due.step
        val isAsLeft =
            writes.isStored(step.date) && writes.copy(step.date, step.slot)?.content() == step.after?.content()
        if (!isAsLeft) return false
        writes.putBack(step.date, step.slot, step.before)
        val asStored = due.dayAsStored?.map { it.content() }
        if (asStored != null && asStored == writes.copies(step.date).map { it.content() }) {
            writes.delete(step.date)
        }
        return true
    }
}
