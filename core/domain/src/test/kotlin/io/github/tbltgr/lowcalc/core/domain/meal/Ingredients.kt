package io.github.tbltgr.lowcalc.core.domain.meal

import io.github.tbltgr.lowcalc.core.domain.food.COMPLETE
import io.github.tbltgr.lowcalc.core.domain.food.Food
import io.github.tbltgr.lowcalc.core.domain.food.FoodOrigin
import io.github.tbltgr.lowcalc.core.domain.nutrition.FoodBase
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrients
import java.time.Instant

/** Fictional food, complete unless [values] leaves out a required value. */
internal fun food(
    base: FoodBase = FoodBase.G100,
    values: Map<Nutrient, Double> = COMPLETE,
    archivedAt: Instant? = null,
) = Food(
    id = 1,
    name = "Invented muesli",
    base = base,
    barcode = null,
    nutrients = Nutrients(values),
    origin = FoodOrigin.MANUAL,
    createdAt = Instant.EPOCH,
    updatedAt = Instant.EPOCH,
    archivedAt = archivedAt,
)
