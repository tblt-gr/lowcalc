package io.github.tbltgr.lowcalc.core.domain.goal

import kotlinx.coroutines.flow.Flow

/**
 * The goals and the one that is followed. One call is one transaction.
 *
 * A day holds the name, the energy rule and the targets of the followed goal. [follow], and [rename] or [adjust] of
 * the followed goal, also update them for today and for the later days already stored, never for a past day. The new
 * body data of `ProfileRepository.setBody` do the same.
 *
 * A call with an id throws, and writes nothing, when no goal has it.
 *
 * While a goal is followed and the body data cannot be read, no target can be computed: [follow], [rename] and
 * [adjust] throw, and write nothing, until `ProfileRepository.setBody` repairs the data. The goal stays followed.
 */
interface GoalRepository {
    /** The goals that are not archived, in their order. */
    fun goals(): Flow<List<Goal>>

    fun archivedGoals(): Flow<List<Goal>>

    /** `null` until a goal is followed. */
    val followedId: Flow<Long?>

    /**
     * Puts the goal last and returns its id. The name is stored as `storedName` keeps it. Throws, and writes
     * nothing, when [draft] has a [GoalProblem].
     */
    suspend fun add(draft: GoalDraft): Long

    /** The name is stored as `storedName` keeps it. Throws, and writes nothing, for a name with a [GoalProblem]. */
    suspend fun rename(
        id: Long,
        name: String,
    )

    /**
     * Moves [setting] one step from its stored value, so that two calls make two steps. Writes nothing when the step
     * would pass a bound. A followed goal that the step makes not feasible stays followed, with a carbs target of 0.
     */
    suspend fun adjust(
        id: Long,
        setting: GoalSetting,
        up: Boolean,
    )

    /** Throws, and writes nothing, for a goal that is archived, or not feasible with the body data. */
    suspend fun follow(id: Long)

    /** Throws, and writes nothing, for the followed goal. */
    suspend fun archive(id: Long)

    /** An archived goal is back at the place it had. */
    suspend fun restore(id: Long)
}
