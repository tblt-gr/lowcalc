package io.github.tbltgr.lowcalc.core.domain.food

import io.github.tbltgr.lowcalc.core.domain.isAbove
import io.github.tbltgr.lowcalc.core.domain.nutrition.FoodBase
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient
import io.github.tbltgr.lowcalc.core.domain.text.MAX_NAME_LENGTH
import io.github.tbltgr.lowcalc.core.domain.text.storedName

// Backups of version 1 depend on these three limits: never lower one.
private const val WEIGHT_LIMIT_G = 100.0
private const val ENERGY_LIMIT_KCAL = 900.0

/** Far above any real piece: it keeps a huge number from overflowing a total. */
private const val PIECE_LIMIT = 100_000.0
private val BARCODE = Regex("[0-9]{8,14}")

sealed interface FoodProblem {
    data object BlankName : FoodProblem

    data object NameTooLong : FoodProblem

    data class Missing(
        val nutrient: Nutrient,
    ) : FoodProblem

    data class AboveLimit(
        val nutrient: Nutrient,
        val limit: Double,
    ) : FoodProblem

    data object FreeSugarAboveSugar : FoodProblem

    data object InvalidBarcode : FoodProblem
}

/** The highest value [nutrient] can have for a food given per this base, in kcal or grams. */
fun FoodBase.limitFor(nutrient: Nutrient): Double =
    when (this) {
        FoodBase.G100, FoodBase.ML100 -> if (nutrient == Nutrient.ENERGY) ENERGY_LIMIT_KCAL else WEIGHT_LIMIT_G
        FoodBase.PIECE -> PIECE_LIMIT
    }

/**
 * Whether [code] can be the barcode of a food: 8 to 14 digits.
 * Backups of version 1 depend on it: never refuse a code it accepts.
 */
fun isBarcode(code: String): Boolean = BARCODE.matches(code)

/** Everything that keeps this draft from being saved as typed, all at once. */
fun FoodDraft.problems(): Set<FoodProblem> =
    buildSet {
        val stored = storedName(name)
        if (stored.isEmpty()) add(FoodProblem.BlankName)
        if (stored.length > MAX_NAME_LENGTH) add(FoodProblem.NameTooLong)
        for (nutrient in REQUIRED_NUTRIENTS) {
            if (nutrients[nutrient] == null) add(FoodProblem.Missing(nutrient))
        }
        for ((nutrient, value) in nutrients.values) {
            val limit = base.limitFor(nutrient)
            if (value.isAbove(limit)) add(FoodProblem.AboveLimit(nutrient, limit))
        }
        val sugar = nutrients[Nutrient.SUGAR]
        val freeSugar = nutrients[Nutrient.FREE_SUGAR]
        if (sugar != null && freeSugar != null && freeSugar.isAbove(sugar)) {
            add(FoodProblem.FreeSugarAboveSugar)
        }
        if (barcode != null && !isBarcode(barcode)) add(FoodProblem.InvalidBarcode)
    }
