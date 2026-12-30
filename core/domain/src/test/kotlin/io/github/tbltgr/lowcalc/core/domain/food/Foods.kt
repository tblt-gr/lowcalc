package io.github.tbltgr.lowcalc.core.domain.food

import io.github.tbltgr.lowcalc.core.domain.nutrition.FoodBase
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrients

/** Fictional food: enough of each required value for [FoodDraft.problems] to find nothing. */
internal val COMPLETE =
    mapOf(
        Nutrient.ENERGY to 100.0,
        Nutrient.PROTEIN to 5.0,
        Nutrient.CARBS to 10.0,
        Nutrient.FAT to 4.0,
    )

internal fun draft(
    vararg values: Pair<Nutrient, Double>,
    name: String = "Invented biscuit",
    base: FoodBase = FoodBase.G100,
    barcode: String? = null,
) = FoodDraft(name, base, barcode, Nutrients(COMPLETE + values), FoodOrigin.MANUAL)
