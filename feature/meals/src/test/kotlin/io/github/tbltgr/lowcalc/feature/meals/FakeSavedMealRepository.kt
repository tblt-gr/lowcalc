package io.github.tbltgr.lowcalc.feature.meals

import io.github.tbltgr.lowcalc.core.domain.food.Food
import io.github.tbltgr.lowcalc.core.domain.food.FoodOrigin
import io.github.tbltgr.lowcalc.core.domain.meal.MealIngredient
import io.github.tbltgr.lowcalc.core.domain.meal.SavedMeal
import io.github.tbltgr.lowcalc.core.domain.meal.SavedMealDraft
import io.github.tbltgr.lowcalc.core.domain.meal.SavedMealRepository
import io.github.tbltgr.lowcalc.core.domain.nutrition.FoodBase
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrients
import io.github.tbltgr.lowcalc.core.domain.text.normalizeName
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import java.time.Instant

/** By default 100 g, so that the values of its food are those of the meal. A null is unknown. */
internal fun ingredient(
    energy: Double? = 100.0,
    protein: Double? = 10.0,
    carbs: Double? = 20.0,
    fat: Double? = 5.0,
    quantity: Double = 100.0,
    base: FoodBase = FoodBase.G100,
): MealIngredient {
    val values =
        mapOf(Nutrient.ENERGY to energy, Nutrient.PROTEIN to protein, Nutrient.CARBS to carbs, Nutrient.FAT to fat)
    return MealIngredient(
        Food(
            id = 1,
            name = "Flocons",
            base = base,
            barcode = null,
            nutrients = Nutrients(values.mapNotNull { (key, value) -> value?.let { key to it } }.toMap()),
            origin = FoodOrigin.MANUAL,
            createdAt = Instant.EPOCH,
            updatedAt = Instant.EPOCH,
            archivedAt = null,
        ),
        quantity,
    )
}

internal fun meal(
    id: Long,
    name: String,
    vararg ingredients: MealIngredient = arrayOf(ingredient()),
) = SavedMeal(id, name, ingredients.toList(), archivedAt = null)

/** Meals in memory, searched and ordered as the stored ones are. */
internal class FakeSavedMealRepository(
    vararg meals: SavedMeal,
) : SavedMealRepository {
    private val stored = MutableStateFlow(meals.toList())
    private val archived = MutableStateFlow(emptySet<Long>())

    var readFailure: RuntimeException? = null
    private val broken = MutableStateFlow<RuntimeException?>(null)
    var writeFailure: RuntimeException? = null

    /** A save held here ends once the gate is completed. */
    var saveGate: CompletableDeferred<Unit>? = null

    /** Each draft saved, with the id it was saved over. */
    val saved = mutableListOf<Pair<Long?, SavedMealDraft>>()

    /** Each write that reached the repository, in order. */
    val writes = mutableListOf<String>()

    val archivedIds: Set<Long> get() = archived.value

    /** The reads under way fail, as do the next ones. */
    fun breakReads(cause: RuntimeException) {
        readFailure = cause
        broken.value = cause
    }

    override fun meals(query: String): Flow<List<SavedMeal>> =
        flow {
            readFailure?.let { throw it }
            combine(stored, archived, broken) { meals, gone, cause -> Triple(meals, gone, cause) }
                .collect { (meals, gone, cause) ->
                    cause?.let { throw it }
                    emit(
                        meals
                            .filter { it.id !in gone && normalizeName(query) in normalizeName(it.name) }
                            .sortedBy { normalizeName(it.name) },
                    )
                }
        }

    override fun archivedMeals(): Flow<List<SavedMeal>> =
        stored.combine(archived) { meals, ids -> meals.filter { it.id in ids } }

    /** As a restore of a backup does. */
    fun delete(id: Long) {
        stored.value = stored.value.filter { it.id != id }
    }

    override suspend fun meal(id: Long): SavedMeal? {
        readFailure?.let { throw it }
        return stored.value.find { it.id == id }
    }

    override suspend fun save(
        id: Long?,
        draft: SavedMealDraft,
    ): Long {
        saveGate?.await()
        writeFailure?.let { throw it }
        require(id == null || stored.value.any { it.id == id }) { "No meal has the id $id" }
        saved += id to draft
        val kept = id ?: (stored.value.maxOfOrNull { it.id } ?: 0) + 1
        stored.value = stored.value.filter { it.id != kept } + SavedMeal(kept, draft.name, draft.ingredients, null)
        writes += "save $kept"
        return kept
    }

    override suspend fun archive(id: Long) {
        writeFailure?.let { throw it }
        writes += "archive $id"
        archived.value += id
    }

    override suspend fun restore(id: Long) {
        writeFailure?.let { throw it }
        writes += "restore $id"
        archived.value -= id
    }
}
