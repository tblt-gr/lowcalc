package io.github.tbltgr.lowcalc.core.domain.meal

import kotlinx.coroutines.flow.Flow

/** A meal is read with its foods as they are now, archived ones included. */
interface SavedMealRepository {
    /** The meals that are not archived. */
    fun meals(query: String = ""): Flow<List<SavedMeal>>

    fun archivedMeals(): Flow<List<SavedMeal>>

    suspend fun meal(id: Long): SavedMeal?

    /** A null [id] creates the meal. Returns the id of the meal. */
    suspend fun save(
        id: Long?,
        draft: SavedMealDraft,
    ): Long

    suspend fun archive(id: Long)

    suspend fun restore(id: Long)
}
