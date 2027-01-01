package io.github.tbltgr.lowcalc.feature.settings

import io.github.tbltgr.lowcalc.core.domain.food.Food
import io.github.tbltgr.lowcalc.core.domain.food.FoodDraft
import io.github.tbltgr.lowcalc.core.domain.food.FoodOrigin
import io.github.tbltgr.lowcalc.core.domain.food.FoodRepository
import io.github.tbltgr.lowcalc.core.domain.food.SaveFoodResult
import io.github.tbltgr.lowcalc.core.domain.meal.SavedMeal
import io.github.tbltgr.lowcalc.core.domain.meal.SavedMealDraft
import io.github.tbltgr.lowcalc.core.domain.meal.SavedMealRepository
import io.github.tbltgr.lowcalc.core.domain.nutrition.FoodBase
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrients
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import java.time.Instant

private fun archivedFood(
    id: Long,
    name: String,
) = Food(
    id = id,
    name = name,
    base = FoodBase.G100,
    barcode = null,
    nutrients = Nutrients(emptyMap()),
    origin = FoodOrigin.MANUAL,
    createdAt = Instant.EPOCH,
    updatedAt = Instant.EPOCH,
    archivedAt = Instant.EPOCH,
)

/** Archived foods, numbered from 1 in the order of their names here. */
internal class FakeArchivedFoods(
    vararg names: String,
) : FoodRepository {
    private val stored = MutableStateFlow(names.mapIndexed { index, name -> archivedFood(index + 1L, name) })
    val restored = mutableListOf<Long>()
    var readFailure: Throwable? = null
    var writeFailure: Throwable? = null

    /** A restore held here writes, or fails, once the gate is completed. */
    var restoreGate: CompletableDeferred<Unit>? = null

    override fun archivedFoods(): Flow<List<Food>> =
        flow {
            readFailure?.let { throw it }
            emitAll(stored.map { foods -> foods.filter { it.archivedAt != null } })
        }

    override suspend fun restore(id: Long) {
        restored += id
        restoreGate?.await()
        writeFailure?.let { throw it }
        stored.update { foods -> foods.map { if (it.id == id) it.copy(archivedAt = null) else it } }
    }

    override fun foods(query: String): Flow<List<Food>> = error("Not used by the archives")

    override suspend fun archive(id: Long) = error("Not used by the archives")

    override suspend fun food(id: Long): Food? = error("Not used by the archives")

    override suspend fun foodByBarcode(barcode: String): Food? = error("Not used by the archives")

    override suspend fun isBaseLocked(id: Long): Boolean = error("Not used by the archives")

    override suspend fun save(
        id: Long?,
        draft: FoodDraft,
    ): SaveFoodResult = error("Not used by the archives")
}

/** Archived meals, numbered from 1 as the foods are: the two share their ids. */
internal class FakeArchivedMeals(
    vararg names: String,
) : SavedMealRepository {
    private val stored =
        MutableStateFlow(
            names.mapIndexed { index, name -> SavedMeal(index + 1L, name, emptyList(), Instant.EPOCH) },
        )
    val restored = mutableListOf<Long>()
    var readFailure: Throwable? = null
    var writeFailure: Throwable? = null

    override fun archivedMeals(): Flow<List<SavedMeal>> =
        flow {
            readFailure?.let { throw it }
            emitAll(stored.map { meals -> meals.filter { it.archivedAt != null } })
        }

    override suspend fun restore(id: Long) {
        restored += id
        writeFailure?.let { throw it }
        stored.update { meals -> meals.map { if (it.id == id) it.copy(archivedAt = null) else it } }
    }

    override fun meals(query: String): Flow<List<SavedMeal>> = error("Not used by the archives")

    override suspend fun meal(id: Long): SavedMeal? = error("Not used by the archives")

    override suspend fun save(
        id: Long?,
        draft: SavedMealDraft,
    ): Long = error("Not used by the archives")

    override suspend fun archive(id: Long) = error("Not used by the archives")
}
