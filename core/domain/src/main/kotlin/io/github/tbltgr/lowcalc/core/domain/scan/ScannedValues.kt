package io.github.tbltgr.lowcalc.core.domain.scan

import io.github.tbltgr.lowcalc.core.domain.food.FoodDraft
import io.github.tbltgr.lowcalc.core.domain.food.FoodOrigin
import io.github.tbltgr.lowcalc.core.domain.food.FoodProblem
import io.github.tbltgr.lowcalc.core.domain.food.limitFor
import io.github.tbltgr.lowcalc.core.domain.food.problems
import io.github.tbltgr.lowcalc.core.domain.isAbove
import io.github.tbltgr.lowcalc.core.domain.nutrition.FoodBase
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrients

/** Whether [code] can be the barcode of a food, as the food form judges it. */
fun isBarcode(code: String): Boolean =
    FoodDraft("", FoodBase.G100, code, Nutrients(emptyMap()), FoodOrigin.OFF)
        .problems()
        .none { it == FoodProblem.InvalidBarcode }

/** The [values] that a food given per this base can have. Any other is unknown, each judged alone. */
fun FoodBase.scannedNutrients(values: Map<Nutrient, Double>): Nutrients =
    Nutrients(
        values.filter { (nutrient, value) ->
            value.isFinite() && value >= 0 && !value.isAbove(limitFor(nutrient))
        },
    )
