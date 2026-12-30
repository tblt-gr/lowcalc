package io.github.tbltgr.lowcalc.core.domain.food

import io.github.tbltgr.lowcalc.core.domain.isAbove
import io.github.tbltgr.lowcalc.core.domain.nutrition.FoodBase
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient
import io.github.tbltgr.lowcalc.core.domain.text.isAnySpace

private const val WEIGHT_LIMIT_G = 100.0
private const val ENERGY_LIMIT_KCAL = 900.0
private val BARCODE = Regex("[0-9]{8,14}")

sealed interface FoodProblem {
    data object BlankName : FoodProblem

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

/** The highest value [nutrient] can have for a food given per this base, or null for no upper limit. */
fun FoodBase.limitFor(nutrient: Nutrient): Double? =
    when (this) {
        FoodBase.G100, FoodBase.ML100 -> if (nutrient == Nutrient.ENERGY) ENERGY_LIMIT_KCAL else WEIGHT_LIMIT_G
        FoodBase.PIECE -> null
    }

/** Everything that keeps this draft from being saved as typed, all at once. */
fun FoodDraft.problems(): Set<FoodProblem> =
    buildSet {
        if (name.all { it.isAnySpace() }) add(FoodProblem.BlankName)
        for (nutrient in REQUIRED_NUTRIENTS) {
            if (nutrients[nutrient] == null) add(FoodProblem.Missing(nutrient))
        }
        for ((nutrient, value) in nutrients.values) {
            val limit = base.limitFor(nutrient)
            if (limit != null && value.isAbove(limit)) add(FoodProblem.AboveLimit(nutrient, limit))
        }
        val sugar = nutrients[Nutrient.SUGAR]
        val freeSugar = nutrients[Nutrient.FREE_SUGAR]
        if (sugar != null && freeSugar != null && freeSugar.isAbove(sugar)) {
            add(FoodProblem.FreeSugarAboveSugar)
        }
        if (barcode != null && !BARCODE.matches(barcode)) add(FoodProblem.InvalidBarcode)
    }
