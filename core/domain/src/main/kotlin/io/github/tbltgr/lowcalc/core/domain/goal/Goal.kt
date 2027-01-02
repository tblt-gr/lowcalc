package io.github.tbltgr.lowcalc.core.domain.goal

import io.github.tbltgr.lowcalc.core.domain.text.storedName
import java.time.Instant

/** The longest name of a goal, in UTF-16 units, as it is stored. */
const val MAX_GOAL_NAME_LENGTH = 40

// On Android \s matches a no-break space, on the JVM it does not: \p{Z} names every separator for both.
private val FINAL_NUMBER = Regex("[\\s\\p{Z}]+[0-9]+$")

/** [archivedAt] is null for a goal that is not archived. */
data class Goal(
    val id: Long,
    val name: String,
    val settings: GoalSettings,
    val archivedAt: Instant?,
)

/** A goal before it is stored. Its name may be invalid: see [problems]. Two goals may have the same name. */
data class GoalDraft(
    val name: String,
    val settings: GoalSettings,
)

sealed interface GoalProblem {
    data object BlankName : GoalProblem

    data object NameTooLong : GoalProblem
}

/** Everything that keeps this draft from being saved. The name is judged as [storedName] keeps it. */
fun GoalDraft.problems(): Set<GoalProblem> =
    buildSet {
        val stored = storedName(name)
        if (stored.isEmpty()) add(GoalProblem.BlankName)
        if (stored.length > MAX_GOAL_NAME_LENGTH) add(GoalProblem.NameTooLong)
    }

/**
 * The name for a copy of the goal [name]: [name] without its final number, then the first number from 2 that makes
 * a name that neither [name] nor [others] has. The base is cut so that the whole keeps within
 * [MAX_GOAL_NAME_LENGTH]. A final number is one that a space separates from the rest.
 */
fun copiedGoalName(
    name: String,
    others: Collection<String>,
): String {
    val base = name.replace(FINAL_NUMBER, "")
    val taken = others.toSet() + name
    return generateSequence(2) { it + 1 }
        .map { " $it" }
        .map { number -> base.cutTo(MAX_GOAL_NAME_LENGTH - number.length) + number }
        .first { it !in taken }
}

/** At most [length] UTF-16 units of this text, without half of a surrogate pair or a final space. */
private fun String.cutTo(length: Int): String {
    if (this.length <= length) return this
    val end = if (this[length - 1].isHighSurrogate()) length - 1 else length
    return substring(0, end).trimEnd()
}
