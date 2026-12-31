package io.github.tbltgr.lowcalc

import io.github.tbltgr.lowcalc.core.domain.meal.SavedMeal
import io.github.tbltgr.lowcalc.core.domain.meal.SavedMealDraft
import io.github.tbltgr.lowcalc.core.domain.meal.SavedMealRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/** The meals given, in memory and not searched: the list itself is tested in its feature. */
internal class FakeSavedMealRepository(
    vararg meals: SavedMeal,
) : SavedMealRepository {
    private val stored = MutableStateFlow(meals.toList())

    override fun meals(query: String): Flow<List<SavedMeal>> = stored

    override fun archivedMeals(): Flow<List<SavedMeal>> = stored.map { emptyList() }

    override suspend fun meal(id: Long): SavedMeal? = stored.value.find { it.id == id }

    override suspend fun save(
        id: Long?,
        draft: SavedMealDraft,
    ): Long = error("Not used by the list")

    override suspend fun archive(id: Long) {
        stored.value = stored.value.filter { it.id != id }
    }

    override suspend fun restore(id: Long) = error("Restoring is tested in the feature")
}
