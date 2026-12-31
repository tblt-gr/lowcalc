package io.github.tbltgr.lowcalc.core.domain.scan

import io.github.tbltgr.lowcalc.core.domain.food.limitFor
import io.github.tbltgr.lowcalc.core.domain.isAbove
import io.github.tbltgr.lowcalc.core.domain.nutrition.FoodBase
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrients

/** The [values] that a food given per this base can have. Any other is unknown, each judged alone. */
fun FoodBase.scannedNutrients(values: Map<Nutrient, Double>): Nutrients =
    Nutrients(
        values.filter { (nutrient, value) ->
            value.isFinite() && value >= 0 && !value.isAbove(limitFor(nutrient))
        },
    )
