package io.github.tbltgr.lowcalc.core.domain.meal

import io.github.tbltgr.lowcalc.core.domain.nutrition.FoodBase

/** The quantity a food starts with when it is added. */
val FoodBase.defaultQuantity: Double
    get() =
        when (this) {
            FoodBase.G100, FoodBase.ML100 -> 100.0
            FoodBase.PIECE -> 1.0
        }

/** By how much one step changes a quantity. */
val FoodBase.quantityStep: Double
    get() =
        when (this) {
            FoodBase.G100, FoodBase.ML100 -> 10.0
            FoodBase.PIECE -> 1.0
        }
