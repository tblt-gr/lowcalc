package io.github.tbltgr.lowcalc.core.domain.food

import kotlinx.coroutines.flow.Flow

sealed interface SaveFoodResult {
    data class Saved(
        val id: Long,
    ) : SaveFoodResult

    /** [food] already has the barcode. It may be archived: a barcode is unique over all foods. */
    data class BarcodeTaken(
        val food: Food,
    ) : SaveFoodResult

    /** The base cannot change because a saved meal uses the food. */
    data object BaseLocked : SaveFoodResult
}

interface FoodRepository {
    /** The foods that are not archived. */
    fun foods(query: String = ""): Flow<List<Food>>

    fun archivedFoods(): Flow<List<Food>>

    suspend fun food(id: Long): Food?

    /** Archived foods included. */
    suspend fun foodByBarcode(barcode: String): Food?

    suspend fun isBaseLocked(id: Long): Boolean

    /** A null [id] creates the food. */
    suspend fun save(
        id: Long?,
        draft: FoodDraft,
    ): SaveFoodResult

    suspend fun archive(id: Long)

    suspend fun restore(id: Long)
}
