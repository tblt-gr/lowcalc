package io.github.tbltgr.lowcalc.core.domain.food

import io.github.tbltgr.lowcalc.core.domain.nutrition.FoodBase
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrients
import java.time.Instant

/**
 * The values without which a food cannot be saved by hand or eaten.
 * Backups of version 1 depend on them, as a meal of theirs has them all: never add one.
 */
internal val REQUIRED_NUTRIENTS = listOf(Nutrient.ENERGY, Nutrient.PROTEIN, Nutrient.CARBS, Nutrient.FAT)

enum class FoodOrigin { MANUAL, IMPORT, OFF }

data class Food(
    val id: Long,
    val name: String,
    val base: FoodBase,
    val barcode: String?,
    val nutrients: Nutrients,
    val origin: FoodOrigin,
    val createdAt: Instant,
    val updatedAt: Instant,
    val archivedAt: Instant?,
) {
    /** Energy, protein, carbs or fat unknown. */
    val isIncomplete: Boolean
        get() = REQUIRED_NUTRIENTS.any { nutrients[it] == null }
}

data class FoodDraft(
    val name: String,
    val base: FoodBase,
    val barcode: String?,
    val nutrients: Nutrients,
    val origin: FoodOrigin,
)
