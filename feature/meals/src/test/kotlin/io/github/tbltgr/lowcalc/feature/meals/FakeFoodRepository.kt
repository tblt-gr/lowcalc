package io.github.tbltgr.lowcalc.feature.meals

import io.github.tbltgr.lowcalc.core.domain.food.Food
import io.github.tbltgr.lowcalc.core.domain.food.FoodDraft
import io.github.tbltgr.lowcalc.core.domain.food.FoodOrigin
import io.github.tbltgr.lowcalc.core.domain.food.FoodRepository
import io.github.tbltgr.lowcalc.core.domain.food.SaveFoodResult
import io.github.tbltgr.lowcalc.core.domain.nutrition.FoodBase
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrients
import io.github.tbltgr.lowcalc.core.domain.text.normalizeName
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import java.time.Instant

/** A made-up food, per [base]. A nutrient not given is unknown. */
internal fun food(
    id: Long,
    name: String,
    vararg values: Pair<Nutrient, Double> = macros(100.0, 10.0, 20.0, 5.0),
    base: FoodBase = FoodBase.G100,
    archived: Boolean = false,
) = Food(
    id = id,
    name = name,
    base = base,
    barcode = null,
    nutrients = Nutrients(values.toMap()),
    origin = FoodOrigin.MANUAL,
    createdAt = Instant.EPOCH,
    updatedAt = Instant.EPOCH,
    archivedAt = Instant.EPOCH.takeIf { archived },
)

internal fun macros(
    energy: Double,
    protein: Double,
    carbs: Double,
    fat: Double,
): Array<Pair<Nutrient, Double>> =
    arrayOf(
        Nutrient.ENERGY to energy,
        Nutrient.PROTEIN to protein,
        Nutrient.CARBS to carbs,
        Nutrient.FAT to fat,
    )

/** Foods in memory, searched and ordered as the stored ones are. */
internal class FakeFoodRepository(
    vararg foods: Food,
) : FoodRepository {
    private val stored = MutableStateFlow(foods.associateBy { it.id })

    var readFailure: RuntimeException? = null

    /** Stores [food], new or over the one with its id. */
    fun put(food: Food) {
        stored.value += food.id to food
    }

    fun clear() {
        stored.value = emptyMap()
    }

    override fun foods(query: String): Flow<List<Food>> =
        read { all -> all.filter { it.archivedAt == null && normalizeName(query) in normalizeName(it.name) } }

    override fun archivedFoods(): Flow<List<Food>> = read { all -> all.filter { it.archivedAt != null } }

    private fun read(kept: (List<Food>) -> List<Food>): Flow<List<Food>> =
        flow {
            readFailure?.let { throw it }
            stored.collect { all -> emit(kept(all.values.sortedBy { normalizeName(it.name) })) }
        }

    override suspend fun food(id: Long): Food? = stored.value[id]

    override suspend fun foodByBarcode(barcode: String): Food? = error("Not used by the composer")

    override suspend fun isBaseLocked(id: Long): Boolean = error("Not used by the composer")

    override suspend fun save(
        id: Long?,
        draft: FoodDraft,
    ): SaveFoodResult = error("Not used by the composer")

    override suspend fun archive(id: Long) = error("Not used by the composer")

    override suspend fun restore(id: Long) = error("Not used by the composer")
}
