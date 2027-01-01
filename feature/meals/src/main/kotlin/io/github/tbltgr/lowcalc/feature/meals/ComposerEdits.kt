package io.github.tbltgr.lowcalc.feature.meals

import io.github.tbltgr.lowcalc.core.domain.food.Food
import io.github.tbltgr.lowcalc.core.domain.meal.MealIngredient
import io.github.tbltgr.lowcalc.core.domain.meal.SavedMeal
import io.github.tbltgr.lowcalc.core.domain.meal.decreased
import io.github.tbltgr.lowcalc.core.domain.meal.defaultQuantity
import io.github.tbltgr.lowcalc.core.domain.meal.increased
import io.github.tbltgr.lowcalc.core.domain.text.editableDecimal

// What changes the state of the composer, apart from the view model that keeps it.

/** The composer of a stored [meal], as it opens. The foods already read are fresher than those of the meal. */
internal fun ComposerState.opened(meal: SavedMeal): ComposerState {
    val lines =
        meal.ingredients.mapIndexed { index, ingredient ->
            ComposerLine(index.toLong(), ingredient.food.id, ingredient.food.base, ingredient.text)
        }
    val content = MealContent(meal.name, lines.map { it.foodId to it.quantity })
    return copy(
        status = ComposerStatus.READY,
        name = meal.name,
        lines = lines,
        nextKey = lines.size.toLong(),
        opened = content,
        storedName = meal.name,
        archived = meal.archivedAt != null,
    ).follow(meal.ingredients.map { it.food }.associateBy { it.id } + foods.orEmpty())
}

/** A stored quantity that is no number has no text, and is to be typed again. */
private val MealIngredient.text: String
    get() = if (quantity.isFinite() && quantity >= 0) editableDecimal(quantity) else ""

/**
 * The composer with its foods as [read] now. A food that is in neither read keeps what was known of it. A
 * quantity typed in a base that its food no longer has starts over.
 */
internal fun ComposerState.follow(read: Map<Long, Food>): ComposerState {
    val known = foods.orEmpty() + read
    return copy(foods = known, lines = lines.map { it.inBaseOf(known[it.foodId]) })
}

private fun ComposerLine.inBaseOf(food: Food?): ComposerLine =
    if (food == null || food.base == base) {
        this
    } else {
        copy(base = food.base, quantity = editableDecimal(food.base.defaultQuantity))
    }

/** A new line, last, for the food [foodId], which gets its quantity once the food is read. */
internal fun ComposerState.adding(
    foodId: Long,
    food: Food? = null,
): ComposerState {
    val line = ComposerLine(nextKey, foodId, base = null, quantity = "")
    val added = copy(lines = lines + line, nextKey = nextKey + 1, reveal = line.key)
    // With nothing read yet, the foods stay unread.
    if (foods == null && food == null) return added
    return added.follow(listOfNotNull(food).associateBy { it.id })
}

internal fun ComposerState.line(
    key: Long,
    transform: (ComposerLine) -> ComposerLine,
): ComposerState = copy(lines = lines.map { if (it.key == key) transform(it) else it })

/** One step up or down from what is typed, when the domain has one. */
internal fun ComposerState.stepped(
    key: Long,
    up: Boolean,
): ComposerState {
    val shown = content.lines.find { it.line.key == key } ?: return this
    val quantity = shown.line.quantity.toQuantity()
    val base = shown.food.base
    val next = (if (up) base.increased(quantity) else base.decreased(quantity)) ?: return this
    return line(key) { it.copy(quantity = editableDecimal(next)) }
}
