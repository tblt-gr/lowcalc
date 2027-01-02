package io.github.tbltgr.lowcalc.core.domain.settings

import io.github.tbltgr.lowcalc.core.domain.goal.BodyProfile
import io.github.tbltgr.lowcalc.core.domain.goal.GoalDraft
import kotlinx.coroutines.flow.Flow

/** The first setup, after which a goal is followed. */
interface SetupRepository {
    /** Whether a goal is followed, even one whose body data cannot be read. */
    val isDone: Flow<Boolean>

    /**
     * Stores, in one transaction, [body], [goals] in this order, the one at the index [followed] as the followed
     * goal, and [slots] as the names of the meal schema, in this order and without a default meal.
     *
     * Throws, and writes nothing, when a goal is already followed, when a draft has a `GoalProblem`, when a slot name
     * is not valid, when [followed] is not the index of a goal, or when that goal is not feasible with [body].
     */
    suspend fun setUp(
        body: BodyProfile,
        goals: List<GoalDraft>,
        followed: Int,
        slots: List<String>,
    )
}
