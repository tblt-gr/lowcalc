package io.github.tbltgr.lowcalc.core.data

import androidx.room3.withWriteTransaction
import io.github.tbltgr.lowcalc.core.data.backup.MAX_ID
import io.github.tbltgr.lowcalc.core.data.db.LowCalcDatabase
import io.github.tbltgr.lowcalc.core.data.db.SavedMealEntity
import io.github.tbltgr.lowcalc.core.data.db.SavedMealItemEntity
import io.github.tbltgr.lowcalc.core.data.db.SavedMealWithItems
import io.github.tbltgr.lowcalc.core.data.db.idSequence
import io.github.tbltgr.lowcalc.core.domain.meal.MealIngredient
import io.github.tbltgr.lowcalc.core.domain.meal.SavedMeal
import io.github.tbltgr.lowcalc.core.domain.meal.SavedMealDraft
import io.github.tbltgr.lowcalc.core.domain.meal.SavedMealRepository
import io.github.tbltgr.lowcalc.core.domain.meal.problems
import io.github.tbltgr.lowcalc.core.domain.text.normalizeName
import io.github.tbltgr.lowcalc.core.domain.text.storedName
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.time.Instant

/** A write to an id that no meal has, one that a restored backup removed for instance, throws. */
internal class RoomSavedMealRepository(
    private val database: LowCalcDatabase,
    private val clock: Clock,
) : SavedMealRepository {
    private val dao = database.savedMealDao()
    private val foods = database.foodDao()

    override fun meals(query: String): Flow<List<SavedMeal>> =
        dao.meals(normalizeName(query)).map { meals -> meals.map { it.toSavedMeal() } }

    override fun archivedMeals(): Flow<List<SavedMeal>> =
        dao.archivedMeals().map { meals -> meals.map { it.toSavedMeal() } }

    override suspend fun meal(id: Long): SavedMeal? = dao.meal(id)?.toSavedMeal()

    override suspend fun save(
        id: Long?,
        draft: SavedMealDraft,
    ): Long =
        // One transaction, so that no food changes between its check and the write.
        database.withWriteTransaction {
            val previous = id?.let { requireNotNull(dao.meal(it)) { "No meal has the id $it" }.meal }
            val stored = draft.withStoredFoods()
            val problems = stored.problems()
            require(problems.isEmpty()) { "The draft cannot be saved: $problems" }
            write(stored, previous)
        }

    override suspend fun archive(id: Long) = requireFound(id, dao.archive(id, clock.millis()))

    override suspend fun restore(id: Long) = requireFound(id, dao.restore(id))

    /** A quantity is in the base of its food: once that changed, 30 g would be saved as 30 pieces. */
    private suspend fun SavedMealDraft.withStoredFoods(): SavedMealDraft =
        copy(
            ingredients =
                ingredients.map {
                    val food = requireNotNull(foods.food(it.food.id)) { "No food has the id ${it.food.id}" }
                    require(
                        food.base == it.food.base,
                    ) { "The base of the food ${food.id} is no longer ${it.food.base}" }
                    it.copy(food = food.toFood())
                },
        )

    private suspend fun write(
        draft: SavedMealDraft,
        previous: SavedMealEntity?,
    ): Long {
        val now = clock.millis()
        val name = storedName(draft.name)
        val row =
            SavedMealEntity(
                id =
                    previous?.id ?: requireNotNull(dao.nextId(database.idSequence("saved_meal"), MAX_ID)) {
                        "No id is available"
                    },
                name = name,
                normalizedName = normalizeName(name),
                createdAt = previous?.createdAt ?: now,
                updatedAt = now,
                archivedAt = previous?.archivedAt,
            )
        val mealId = if (previous == null) dao.insert(row) else row.id.also { dao.update(row) }
        dao.deleteItems(mealId)
        dao.insertItems(
            draft.ingredients.mapIndexed { position, ingredient ->
                SavedMealItemEntity(
                    id = 0,
                    mealId = mealId,
                    foodId = ingredient.food.id,
                    quantity = ingredient.quantity,
                    position = position,
                )
            },
        )
        return mealId
    }
}

private fun requireFound(
    id: Long,
    found: Int,
) = require(found == 1) { "No meal has the id $id" }

private fun SavedMealWithItems.toSavedMeal() =
    SavedMeal(
        id = meal.id,
        name = meal.name,
        ingredients = items.sortedBy { it.item.position }.map { MealIngredient(it.food.toFood(), it.item.quantity) },
        archivedAt = meal.archivedAt?.let(Instant::ofEpochMilli),
    )
