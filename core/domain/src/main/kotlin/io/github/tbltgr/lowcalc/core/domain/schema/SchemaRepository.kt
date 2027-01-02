package io.github.tbltgr.lowcalc.core.domain.schema

import kotlinx.coroutines.flow.Flow

/**
 * The meal schema: the slots that a day starts with. One call is one transaction. No call changes a stored day: a
 * new schema is that of the days not stored yet.
 *
 * A call with an id throws, and writes nothing, when no slot has it.
 */
interface SchemaRepository {
    /** The slots in their order, each default meal with its foods as they are now. */
    fun slots(): Flow<List<SchemaSlot>>

    /**
     * Puts a slot without default meal last, its name stored as `storedName` keeps it, and returns null. When [name]
     * has a [SlotNameProblem], returns it and writes nothing.
     */
    suspend fun add(name: String): SlotNameProblem?

    /**
     * Renames the slot and returns null. When [name] has a [SlotNameProblem] among the other slots, returns it and
     * writes nothing.
     */
    suspend fun rename(
        id: Long,
        name: String,
    ): SlotNameProblem?

    /**
     * Without a [mealId], the meal is to be chosen on the day. Throws, and writes nothing, for a meal that is
     * archived or unknown.
     */
    suspend fun setDefault(
        id: Long,
        mealId: Long?,
    )

    /**
     * Puts the slot at [position], counted from 0. The others keep their order. Throws, and writes nothing, for a
     * position outside the list.
     */
    suspend fun move(
        id: Long,
        position: Int,
    )

    /** The schema may be left without any slot. */
    suspend fun remove(id: Long)
}
