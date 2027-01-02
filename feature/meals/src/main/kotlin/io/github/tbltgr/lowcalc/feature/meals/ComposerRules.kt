package io.github.tbltgr.lowcalc.feature.meals

import android.util.Log
import io.github.tbltgr.lowcalc.core.domain.food.Food
import io.github.tbltgr.lowcalc.core.domain.meal.MAX_QUANTITY
import io.github.tbltgr.lowcalc.core.domain.meal.MealIngredient
import io.github.tbltgr.lowcalc.core.domain.meal.MealProblem
import io.github.tbltgr.lowcalc.core.domain.meal.SavedMealDraft
import io.github.tbltgr.lowcalc.core.domain.meal.decreasedBy
import io.github.tbltgr.lowcalc.core.domain.meal.increasedBy
import io.github.tbltgr.lowcalc.core.domain.meal.problems
import io.github.tbltgr.lowcalc.core.domain.meal.quantitySteps
import io.github.tbltgr.lowcalc.core.domain.meal.total
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient
import io.github.tbltgr.lowcalc.core.domain.nutrition.rounded
import io.github.tbltgr.lowcalc.core.domain.text.DecimalInput
import io.github.tbltgr.lowcalc.core.domain.text.parseDecimal
import io.github.tbltgr.lowcalc.core.domain.text.storedName

/** The nutrients the composer shows, in the order of a French nutrition label. */
internal val COMPOSER_NUTRIENTS =
    listOf(
        Nutrient.ENERGY,
        Nutrient.FAT,
        Nutrient.CARBS,
        Nutrient.FREE_SUGAR,
        Nutrient.FIBER,
        Nutrient.PROTEIN,
        Nutrient.SALT,
    )

/** Rounded for display; a nutrient with no known value is null. */
internal typealias Figures = Map<Nutrient, Double?>

internal enum class LineError { NOT_ABOVE_ZERO, ABOVE_MAXIMUM, INCOMPLETE_FOOD }

internal enum class NameError { BLANK, TOO_LONG }

/** A line with its food as it is stored now. [figures] is null while the quantity is empty or invalid. */
internal data class LineContent(
    val line: ComposerLine,
    val food: Food,
    val figures: Figures?,
    val error: LineError?,
    /** The steps its food can be moved by, smallest first. */
    val steps: List<Step>,
)

/** A step of a line, each way only while it keeps a valid quantity. */
internal data class Step(
    val amount: Double,
    val canDecrease: Boolean,
    val canIncrease: Boolean,
)

/** What the composer shows of its state. A line whose food is not read yet is not among [lines]. */
internal data class ComposerContent(
    val lines: List<LineContent>,
    /** All unknown while a quantity is empty or invalid. */
    val totals: Figures,
    val nameError: NameError?,
    val hasNoIngredient: Boolean,
) {
    /** The first place that keeps the meal from being saved. */
    val firstProblem: ComposerTarget?
        get() =
            when {
                nameError != null -> ComposerTarget.Name
                hasNoIngredient -> ComposerTarget.Add
                else -> lines.find { it.error != null }?.let { ComposerTarget.Quantity(it.line.key) }
            }
}

/** What a save would write, the lines whose food is read. */
internal val ComposerState.draft: SavedMealDraft
    get() = SavedMealDraft(name, present.map { it.second })

internal val ComposerState.content: ComposerContent
    get() {
        val present = present
        val ingredients = present.map { it.second }
        val problems = draft.problems()
        val invalid = problems.filterIsInstance<MealProblem.InvalidQuantity>().map { it.index }.toSet()
        val incomplete = problems.filterIsInstance<MealProblem.IncompleteFood>().map { it.index }.toSet()
        val contents =
            present.mapIndexed { index, (line, ingredient) ->
                val quantity = ingredient.quantity
                val base = ingredient.food.base
                LineContent(
                    line = line,
                    food = ingredient.food,
                    figures = if (index in invalid) null else listOf(ingredient).figures(),
                    error =
                        when {
                            index in invalid && quantity > MAX_QUANTITY -> LineError.ABOVE_MAXIMUM
                            index in invalid -> LineError.NOT_ABOVE_ZERO
                            index in incomplete -> LineError.INCOMPLETE_FOOD
                            else -> null
                        },
                    steps =
                        base.quantitySteps.map {
                            Step(it, quantity.decreasedBy(it) != null, quantity.increasedBy(it) != null)
                        },
                )
            }
        val known = invalid.isEmpty() && present.size == lines.size
        return ComposerContent(
            lines = contents,
            totals = if (known) ingredients.figures() else unknownFigures,
            nameError =
                when {
                    MealProblem.BlankName in problems -> NameError.BLANK
                    MealProblem.NameTooLong in problems -> NameError.TOO_LONG
                    else -> null
                },
            hasNoIngredient = lines.isEmpty(),
        )
    }

/** What is typed, as [ComposerState.opened] holds what was there at first. */
internal val ComposerState.typed: MealContent
    get() = MealContent(name, lines.map { it.foodId to it.quantity })

/** What a save would take of what is typed: two contents that give the same leave nothing to lose. */
private fun MealContent.saved(): Pair<String, List<Pair<Long, Any>>> =
    storedName(name) to items.map { (food, text) -> food to (text.toQuantity().takeUnless { it.isNaN() } ?: text) }

/** Whether leaving would lose something. */
internal val ComposerState.changed: Boolean
    get() = typed.saved() != opened.saved()

/** The status to show: lines restored wait for their foods to be read. */
internal val ComposerState.shownStatus: ComposerStatus
    get() =
        when {
            gone -> ComposerStatus.GONE
            status == ComposerStatus.READY && foods == null && lines.isNotEmpty() -> ComposerStatus.LOADING
            else -> status
        }

/** Ready for a write: read, with none under way, and not over. */
internal val ComposerState.isIdle: Boolean
    get() = shownStatus == ComposerStatus.READY && !busy && done == null

private val ComposerState.present: List<Pair<ComposerLine, MealIngredient>>
    get() =
        lines.mapNotNull { line ->
            foods?.get(line.foodId)?.let { line to MealIngredient(it, line.quantity.toQuantity()) }
        }

/** Not a number, which the domain refuses, when what is typed is none. */
internal fun String.toQuantity(): Double = (parseDecimal(this) as? DecimalInput.Number)?.value ?: Double.NaN

private val unknownFigures: Figures = COMPOSER_NUTRIENTS.associateWith { null }

/** Values so large that their sum is no number are refused by the domain, and leave the figures unknown. */
private fun List<MealIngredient>.figures(): Figures =
    try {
        COMPOSER_NUTRIENTS.associateWith { nutrient -> total(nutrient).value?.let(nutrient::rounded) }
    } catch (cause: IllegalArgumentException) {
        Log.e("ComposerViewModel", "A meal cannot be totalled", cause)
        unknownFigures
    }
