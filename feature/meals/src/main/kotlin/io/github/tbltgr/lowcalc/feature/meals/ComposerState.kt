package io.github.tbltgr.lowcalc.feature.meals

import io.github.tbltgr.lowcalc.core.domain.food.Food
import io.github.tbltgr.lowcalc.core.domain.nutrition.FoodBase
import java.io.Serializable

/**
 * An ingredient as the composer holds it. [key] is its own: the same food may be in a meal twice. [quantity] is
 * as typed, in [base], which is null until the food is read.
 */
internal data class ComposerLine(
    val key: Long,
    val foodId: Long,
    val base: FoodBase?,
    val quantity: String,
    val expanded: Boolean = false,
)

/** What a save would write, as typed: the name, then each food and its quantity. */
internal data class MealContent(
    val name: String = "",
    val items: List<Pair<Long, String>> = emptyList(),
)

internal enum class ComposerStatus { LOADING, READY, GONE, UNREADABLE }

internal enum class ComposerFailure { SAVE, OPERATION }

/** The places of the composer that can be wrong, from top to bottom: kept through the death of the process. */
internal sealed interface ComposerTarget : Serializable {
    data object Name : ComposerTarget

    data class Quantity(
        val key: Long,
    ) : ComposerTarget

    /** The buttons that add an ingredient. */
    data object Add : ComposerTarget
}

/** What ends the composer: the screen then closes. */
internal sealed interface ComposerDone {
    data object Saved : ComposerDone

    /** Left without anything being written. */
    data object Left : ComposerDone

    data class Archived(
        val meal: ArchivedMeal,
    ) : ComposerDone
}

/** A meal archived from the composer, for the list to offer to undo. */
data class ArchivedMeal(
    val id: Long,
    val name: String,
)

internal data class ComposerState(
    val status: ComposerStatus = ComposerStatus.LOADING,
    /** Null for a meal that is not stored yet. */
    val id: Long? = null,
    val name: String = "",
    val lines: List<ComposerLine> = emptyList(),
    /** The key of the next line. */
    val nextKey: Long = 0,
    /** What the composer opened with. */
    val opened: MealContent = MealContent(),
    /** The name the meal is stored with. */
    val storedName: String = "",
    val archived: Boolean = false,
    /** The meal is no longer stored: a restored backup removed it. */
    val gone: Boolean = false,
    /** The foods as they are stored now, archived ones included; null until they are read. */
    val foods: Map<Long, Food>? = null,
    /** The picker of a food is open. */
    val picking: Boolean = false,
    /** A save has been asked: the errors show. */
    val tried: Boolean = false,
    val asksArchive: Boolean = false,
    /** The composer is being left with changes. */
    val asksLeave: Boolean = false,
    /** A write is under way. */
    val busy: Boolean = false,
    val failure: ComposerFailure? = null,
    /** Failed writes since the last one that succeeded. */
    val failures: Int = 0,
    /** To be given the focus, once. */
    val attention: ComposerTarget? = null,
    /** The line just added, to be brought into view once. */
    val reveal: Long? = null,
    val done: ComposerDone? = null,
)
