package io.github.tbltgr.lowcalc.core.data

import androidx.room3.withWriteTransaction
import io.github.tbltgr.lowcalc.core.data.db.LowCalcDatabase
import io.github.tbltgr.lowcalc.core.domain.day.DayChange
import io.github.tbltgr.lowcalc.core.domain.day.DayUndo
import io.github.tbltgr.lowcalc.core.domain.text.normalizeName
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.LocalDate

// Not a data class: the same meal placed again is another change.
private class RecordedChange(
    override val change: DayChange,
    override val slot: String,
    override val mealName: String?,
    override val dates: Set<LocalDate>,
) : DayUndo

private class Entry(
    val change: DayUndo,
    val step: SlotStep,
)

/** [step] to undo. [dayAsStored] is set when undoing it leaves nothing that keeps the day: see [SlotStep.created]. */
internal data class DueStep(
    val step: SlotStep,
    val dayAsStored: List<SlotCopy>?,
)

private class DateHistory(
    /** The slots that the day was stored with, as long as only changes that can be undone have stored it. */
    var created: List<SlotCopy>?,
) {
    /** By normalised slot name, the changes still in force, the last one at the end. Never an empty list. */
    val slots = mutableMapOf<String, MutableList<Entry>>()
}

/**
 * The changes of the days that can be undone, held once for the app and in memory only. Every write of a day goes
 * through [write]; the other functions, [forget] apart, are for its two blocks.
 */
internal class DayHistory {
    private val mutex = Mutex()
    private val dates = mutableMapOf<LocalDate, DateHistory>()
    private val last = MutableStateFlow<DayUndo?>(null)
    val lastChange: StateFlow<DayUndo?> = last.asStateFlow()

    /**
     * Runs [block] in one write transaction, then [record] if it succeeded. One write at a time, so that the history
     * follows the database. A write cancelled once it holds the database runs to its end: cancelled at its commit,
     * it would throw with the day changed and nothing recorded.
     */
    suspend fun <T> write(
        database: LowCalcDatabase,
        record: (T) -> Unit = {},
        block: suspend () -> T,
    ): T =
        mutex.withLock {
            val caller = currentCoroutineContext()
            withContext(NonCancellable) {
                val result =
                    database.withWriteTransaction {
                        caller.ensureActive()
                        block()
                    }
                record(result)
                result
            }
        }

    /** A change that can be undone, one step for each of its dates. It becomes [lastChange]. */
    fun record(
        change: DayChange,
        slot: String,
        mealName: String?,
        steps: List<SlotStep>,
    ) {
        val recorded = RecordedChange(change, slot, mealName, steps.map { it.date }.toSet())
        steps.forEach { step ->
            // A day stored anew: what was known of its date is about a day that is gone.
            if (step.created != null) dates.remove(step.date)
            dates
                .getOrPut(step.date) { DateHistory(step.created) }
                .slots
                .getOrPut(normalizeName(step.slot)) { mutableListOf() }
                .add(Entry(recorded, step))
        }
        last.value = recorded
    }

    /**
     * Something that cannot be undone was done on [date]: no undo takes the day away any more, nor, on the slot
     * [slot], what was done before. [stored] says that this stored the day.
     */
    fun keep(
        date: LocalDate,
        slot: String? = null,
        stored: Boolean = false,
    ) {
        if (stored) dates.remove(date)
        val history = dates[date] ?: return
        history.created = null
        slot?.let { history.slots.remove(normalizeName(it)) }
        if (history.slots.isEmpty()) dates.remove(date)
    }

    /** The highest position of a slot that an undo may put back on [date]. */
    fun takenPosition(date: LocalDate): Int? =
        dates[date]
            ?.slots
            ?.values
            ?.flatten()
            ?.mapNotNull {
                it.step.before
                    ?.slot
                    ?.position
            }?.maxOrNull()

    /** What undoing [change] takes: its steps that are still the last on their slot. */
    fun due(change: DayUndo): List<DueStep> =
        change.dates.flatMap { date ->
            val history = dates[date] ?: return@flatMap emptyList()
            val inForce = history.slots.values.sumOf { it.size }
            history.slots.values
                .map { it.last() }
                .filter { it.change === change }
                .map { DueStep(it.step, history.created.takeIf { inForce == 1 }) }
        }

    /** [change] is undone where it was [due]. A day of [stale] is no longer the one known, and is forgotten. */
    fun undone(
        change: DayUndo,
        stale: Set<LocalDate>,
    ) {
        change.dates.forEach { date ->
            val history = dates[date] ?: return@forEach
            val slots = history.slots.values.iterator()
            while (slots.hasNext()) {
                val entries = slots.next()
                if (entries.last().change === change) entries.removeAt(entries.lastIndex)
                if (entries.isEmpty()) slots.remove()
            }
            if (date in stale || history.slots.isEmpty()) dates.remove(date)
        }
        forget(change)
    }

    fun forget(change: DayUndo) {
        last.compareAndSet(change, null)
    }
}
