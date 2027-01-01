package io.github.tbltgr.lowcalc.feature.meals

import androidx.lifecycle.SavedStateHandle
import io.github.tbltgr.lowcalc.core.domain.nutrition.FoodBase

// Apart from the argument of the route, "id", which the same handle holds.
private const val PREFIX = "composer."
private const val READY = PREFIX + "ready"
private const val ID = PREFIX + "id"
private const val NAME = PREFIX + "name"
private const val KEYS = PREFIX + "keys"
private const val FOODS = PREFIX + "foods"
private const val BASES = PREFIX + "bases"
private const val QUANTITIES = PREFIX + "quantities"
private const val EXPANDED = PREFIX + "expanded"
private const val NEXT_KEY = PREFIX + "nextKey"
private const val OPENED_NAME = PREFIX + "openedName"
private const val OPENED_FOODS = PREFIX + "openedFoods"
private const val OPENED_QUANTITIES = PREFIX + "openedQuantities"
private const val STORED_NAME = PREFIX + "storedName"
private const val ARCHIVED = PREFIX + "archived"
private const val PICKING = PREFIX + "picking"
private const val TRIED = PREFIX + "tried"
private const val ASKS_ARCHIVE = PREFIX + "asksArchive"
private const val ASKS_LEAVE = PREFIX + "asksLeave"

/** Keeps what the user would lose with the process. Nothing until the meal is read. */
internal fun SavedStateHandle.keep(composer: ComposerState) {
    if (composer.status != ComposerStatus.READY) return
    val lines = composer.lines
    this[ID] = composer.id
    this[NAME] = composer.name
    this[KEYS] = LongArray(lines.size) { lines[it].key }
    this[FOODS] = LongArray(lines.size) { lines[it].foodId }
    this[BASES] = ArrayList(lines.map { it.base?.name.orEmpty() })
    this[QUANTITIES] = ArrayList(lines.map { it.quantity })
    this[EXPANDED] = BooleanArray(lines.size) { lines[it].expanded }
    this[NEXT_KEY] = composer.nextKey
    this[OPENED_NAME] = composer.opened.name
    this[OPENED_FOODS] = LongArray(composer.opened.items.size) { composer.opened.items[it].first }
    this[OPENED_QUANTITIES] = ArrayList(composer.opened.items.map { it.second })
    this[STORED_NAME] = composer.storedName
    this[ARCHIVED] = composer.archived
    this[PICKING] = composer.picking
    this[TRIED] = composer.tried
    this[ASKS_ARCHIVE] = composer.asksArchive
    this[ASKS_LEAVE] = composer.asksLeave
    this[READY] = true
}

/** The composer as it was kept, its foods to be read again, or null when there is none. */
internal fun SavedStateHandle.keptComposer(): ComposerState? {
    if (get<Boolean>(READY) != true) return null
    return ComposerState(
        status = ComposerStatus.READY,
        id = get<Long>(ID),
        name = get<String>(NAME).orEmpty(),
        lines = keptLines(),
        nextKey = get<Long>(NEXT_KEY) ?: 0,
        opened = keptOpened(),
        storedName = get<String>(STORED_NAME).orEmpty(),
        archived = get<Boolean>(ARCHIVED) == true,
        picking = get<Boolean>(PICKING) == true,
        tried = get<Boolean>(TRIED) == true,
        asksArchive = get<Boolean>(ASKS_ARCHIVE) == true,
        asksLeave = get<Boolean>(ASKS_LEAVE) == true,
    )
}

private fun SavedStateHandle.keptLines(): List<ComposerLine> {
    val keys = get<LongArray>(KEYS) ?: return emptyList()
    val foods = get<LongArray>(FOODS) ?: return emptyList()
    val bases = get<ArrayList<String>>(BASES).orEmpty()
    val quantities = get<ArrayList<String>>(QUANTITIES).orEmpty()
    val expanded = get<BooleanArray>(EXPANDED) ?: return emptyList()
    return keys.indices.map { index ->
        ComposerLine(
            key = keys[index],
            foodId = foods[index],
            base = FoodBase.entries.find { it.name == bases[index] },
            quantity = quantities[index],
            expanded = expanded[index],
        )
    }
}

private fun SavedStateHandle.keptOpened(): MealContent {
    val foods = get<LongArray>(OPENED_FOODS) ?: return MealContent()
    val quantities = get<ArrayList<String>>(OPENED_QUANTITIES).orEmpty()
    return MealContent(get<String>(OPENED_NAME).orEmpty(), foods.indices.map { foods[it] to quantities[it] })
}
