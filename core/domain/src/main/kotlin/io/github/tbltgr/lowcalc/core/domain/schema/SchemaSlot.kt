package io.github.tbltgr.lowcalc.core.domain.schema

import io.github.tbltgr.lowcalc.core.domain.meal.SavedMeal
import io.github.tbltgr.lowcalc.core.domain.text.normalizeName
import io.github.tbltgr.lowcalc.core.domain.text.storedName

/** The longest name of a slot, in UTF-16 units, as it is stored. */
const val MAX_SLOT_NAME_LENGTH = 40

/** A slot of the meal schema. Without a [defaultMeal], the meal is to be chosen on the day. */
data class SchemaSlot(
    val id: Long,
    val name: String,
    val defaultMeal: SavedMeal?,
)

enum class SlotNameProblem { BLANK, TOO_LONG, TAKEN }

/**
 * What keeps [name] from naming a slot, or null. It is judged as [storedName] keeps it. [others] are the names of
 * the other slots of the schema or of the day: that of a slot being renamed is left out.
 */
fun slotNameProblem(
    name: String,
    others: Collection<String>,
): SlotNameProblem? {
    val stored = storedName(name)
    return when {
        stored.isEmpty() -> SlotNameProblem.BLANK
        stored.length > MAX_SLOT_NAME_LENGTH -> SlotNameProblem.TOO_LONG
        normalizeName(stored) in others.map(::normalizeName) -> SlotNameProblem.TAKEN
        else -> null
    }
}
