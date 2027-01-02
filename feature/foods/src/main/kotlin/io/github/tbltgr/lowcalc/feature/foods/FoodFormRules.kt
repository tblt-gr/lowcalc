package io.github.tbltgr.lowcalc.feature.foods

import io.github.tbltgr.lowcalc.core.domain.food.Food
import io.github.tbltgr.lowcalc.core.domain.food.FoodDraft
import io.github.tbltgr.lowcalc.core.domain.food.FoodProblem
import io.github.tbltgr.lowcalc.core.domain.food.FreeSugar
import io.github.tbltgr.lowcalc.core.domain.food.energyMismatch
import io.github.tbltgr.lowcalc.core.domain.food.freeSugarChoice
import io.github.tbltgr.lowcalc.core.domain.food.problems
import io.github.tbltgr.lowcalc.core.domain.nutrition.FoodBase
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrients
import io.github.tbltgr.lowcalc.core.domain.nutrition.rounded
import io.github.tbltgr.lowcalc.core.domain.text.DecimalInput
import io.github.tbltgr.lowcalc.core.domain.text.MAX_NAME_LENGTH
import io.github.tbltgr.lowcalc.core.domain.text.editableDecimal
import io.github.tbltgr.lowcalc.core.domain.text.parseDecimal
import io.github.tbltgr.lowcalc.core.domain.text.storedName
import java.text.BreakIterator

/** Why a field keeps the food from being saved. */
internal sealed interface FormError {
    data object Required : FormError

    data object NameTooLong : FormError

    data object NotANumber : FormError

    data class AboveLimit(
        val nutrient: Nutrient,
        val limit: Double,
        val base: FoodBase,
    ) : FormError

    data object FreeSugarAboveSugar : FormError

    data object AllNeedsSugar : FormError
}

/** The form of the stored [food], with its values as they are, never rounded. */
internal fun formOf(
    food: Food,
    locked: Boolean,
): FoodFormState {
    val choice = food.nutrients.freeSugarChoice()
    val numbers =
        Nutrient.entries
            .filter { it != Nutrient.FREE_SUGAR || choice is FreeSugar.Value }
            .mapNotNull { nutrient -> food.nutrients[nutrient]?.let { nutrient to editableDecimal(it) } }
            .toMap()
    val kind = choice?.kind
    val freeSugar = food.nutrients[Nutrient.FREE_SUGAR]
    val input = FoodInput(food.name, food.base, numbers, kind)
    return FoodFormState(
        status = FormStatus.READY,
        id = food.id,
        input = input,
        opened = input,
        barcode = food.barcode,
        openedBarcode = food.barcode,
        origin = food.origin,
        storedName = food.name,
        storedBase = food.base,
        archivable = food.archivedAt == null,
        keptFreeSugar =
            if (kind == FreeSugarKind.ALL && freeSugar != null) {
                KeptFreeSugar(numbers[Nutrient.SUGAR].orEmpty(), freeSugar)
            } else {
                null
            },
        locked = locked,
    )
}

private val FreeSugar.kind: FreeSugarKind
    get() =
        when (this) {
            FreeSugar.None -> FreeSugarKind.NONE
            FreeSugar.All -> FreeSugarKind.ALL
            is FreeSugar.Value -> FreeSugarKind.VALUE
        }

private fun number(text: String): Double? = (parseDecimal(text) as? DecimalInput.Number)?.value

/** The values of what is typed. An empty or invalid field is unknown, never 0. */
private fun FoodFormState.nutrients(): Nutrients {
    val typed =
        Nutrient.entries
            .filter { it != Nutrient.FREE_SUGAR }
            .mapNotNull { nutrient -> number(input.number(nutrient))?.let { nutrient to it } }
            .toMap()
    val freeSugar =
        when (input.freeSugar) {
            null -> null
            FreeSugarKind.NONE -> 0.0
            FreeSugarKind.VALUE -> number(input.number(Nutrient.FREE_SUGAR))
            FreeSugarKind.ALL -> allFreeSugar(typed[Nutrient.SUGAR])
        }
    return Nutrients(if (freeSugar == null) typed else typed + (Nutrient.FREE_SUGAR to freeSugar))
}

private fun FoodFormState.allFreeSugar(sugar: Double?): Double? =
    keptFreeSugar?.takeIf { it.sugarText == input.number(Nutrient.SUGAR) }?.grams ?: sugar

internal fun FoodFormState.draft(): FoodDraft = FoodDraft(input.name, input.base, barcode, nutrients(), origin)

/**
 * What keeps the form from being saved, by place. The rules are those of the domain; the form adds what only a
 * field knows: a text that is no number, and "Tout" with no total sugar to follow.
 */
internal fun FoodFormState.errors(): Map<FormTarget, FormError> {
    val errors = mutableMapOf<FormTarget, FormError>()
    for (problem in draft().problems()) {
        when (problem) {
            FoodProblem.BlankName -> {
                errors[FormTarget.NAME] = FormError.Required
            }

            FoodProblem.NameTooLong -> {
                errors[FormTarget.NAME] = FormError.NameTooLong
            }

            is FoodProblem.Missing -> {
                errors[problem.nutrient.target] = FormError.Required
            }

            is FoodProblem.AboveLimit -> {
                // Any other free sugar follows a field that already says it.
                if (problem.nutrient != Nutrient.FREE_SUGAR || input.freeSugar == FreeSugarKind.VALUE) {
                    errors[problem.nutrient.target] =
                        FormError.AboveLimit(problem.nutrient, problem.limit, input.base)
                }
            }

            FoodProblem.FreeSugarAboveSugar -> {
                // Its limit first, when it is above both.
                if (FormTarget.FREE_SUGAR_VALUE !in errors) {
                    errors[FormTarget.FREE_SUGAR_VALUE] = FormError.FreeSugarAboveSugar
                }
            }

            // Not typed: it comes with the food, and the repository refuses it.
            FoodProblem.InvalidBarcode -> {}
        }
    }
    val shown = Nutrient.entries.filter { it != Nutrient.FREE_SUGAR || input.freeSugar == FreeSugarKind.VALUE }
    for (nutrient in shown) {
        if (parseDecimal(input.number(nutrient)) == DecimalInput.Invalid) {
            errors[nutrient.target] = FormError.NotANumber
        }
    }
    if (input.freeSugar == FreeSugarKind.ALL && input.number(Nutrient.SUGAR).isBlank()) {
        errors[FormTarget.FREE_SUGAR] = FormError.AllNeedsSugar
    }
    return errors
}

/** What a save would take of what is typed: two inputs that give the same leave nothing to lose. */
private fun FoodInput.saved(): List<Any?> =
    listOf(
        storedName(name),
        base,
        freeSugar.takeUnless {
            it == FreeSugarKind.VALUE &&
                number(Nutrient.FREE_SUGAR).isBlank()
        },
    ) +
        Nutrient.entries.map { nutrient ->
            val counts = nutrient != Nutrient.FREE_SUGAR || freeSugar == FreeSugarKind.VALUE
            number(nutrient).takeIf { counts && it.isNotBlank() }?.let { text -> number(text) ?: text }
        }

/** Whether leaving the form would lose something. */
internal val FoodFormState.changed: Boolean
    get() = status == FormStatus.READY && (opened?.saved() != input.saved() || barcode != openedBarcode)

/** The energy the macros give, as it is shown, when it disagrees with the typed one. */
internal fun FoodFormState.macroEnergy(): Double? =
    energyMismatch(nutrients())?.takeIf { it.isFinite() }?.let(Nutrient.ENERGY::rounded)

/**
 * The name of the copy of a food named [name], which [format] makes from it. The name is cut, between two
 * characters as they are read, for the whole to be no longer than a name can be.
 */
internal fun copyName(
    name: String,
    format: (String) -> String,
): String {
    val kept = storedName(name)
    val room = MAX_NAME_LENGTH - format("").length
    if (kept.length <= room) return format(kept)
    val characters = BreakIterator.getCharacterInstance().apply { setText(kept) }
    val end = if (characters.isBoundary(room)) room else characters.preceding(room)
    return format(kept.substring(0, end).trimEnd())
}

/** The errors, once a save has been asked. */
internal val FoodFormState.shownErrors: Map<FormTarget, FormError>
    get() = if (tried) errors() else emptyMap()
