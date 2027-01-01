package io.github.tbltgr.lowcalc.feature.foods

import io.github.tbltgr.lowcalc.core.domain.food.Food
import io.github.tbltgr.lowcalc.core.domain.food.FoodDraft
import io.github.tbltgr.lowcalc.core.domain.food.FoodOrigin
import io.github.tbltgr.lowcalc.core.domain.food.FoodRepository
import io.github.tbltgr.lowcalc.core.domain.food.SaveFoodResult
import io.github.tbltgr.lowcalc.core.domain.nutrition.FoodBase
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrients
import io.github.tbltgr.lowcalc.core.domain.text.normalizeName
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import java.time.Instant

internal fun food(
    id: Long,
    name: String,
    energy: Double? = 362.0,
    protein: Double? = 13.0,
    carbs: Double? = 60.0,
    fat: Double? = 7.0,
    base: FoodBase = FoodBase.G100,
): Food =
    Food(
        id = id,
        name = name,
        base = base,
        barcode = null,
        nutrients =
            Nutrients(
                listOf(
                    Nutrient.ENERGY to energy,
                    Nutrient.PROTEIN to protein,
                    Nutrient.CARBS to carbs,
                    Nutrient.FAT to fat,
                ).mapNotNull { (nutrient, value) -> value?.let { nutrient to it } }.toMap(),
            ),
        origin = FoodOrigin.MANUAL,
        createdAt = Instant.EPOCH,
        updatedAt = Instant.EPOCH,
        archivedAt = null,
    )

/** Holds its foods in memory, in the order given. Every write is noted in [writes]. */
internal class FakeFoodRepository(
    vararg foods: Food,
) : FoodRepository {
    private val stored = MutableStateFlow(foods.toList())
    val writes = mutableListOf<String>()

    /** The read of a query held here answers once its gate is completed. */
    val gates = mutableMapOf<String, CompletableDeferred<Unit>>()
    var readFailure: Throwable? = null
    var writeFailure: Throwable? = null

    /** A restore held here writes, or fails, once the gate is completed. */
    var restoreGate: CompletableDeferred<Unit>? = null

    /** As by another screen: the list changes without anything asked here. */
    fun add(food: Food) = stored.update { listOf(food) + it }

    /** As archived by another screen, which is no write of the list. */
    fun setArchived(id: Long) =
        stored.update { foods -> foods.map { if (it.id == id) it.copy(archivedAt = Instant.EPOCH) else it } }

    fun unarchive(id: Long) =
        stored.update { foods -> foods.map { if (it.id == id) it.copy(archivedAt = null) else it } }

    val archived: List<Long>
        get() = stored.value.filter { it.archivedAt != null }.map { it.id }

    override fun foods(query: String): Flow<List<Food>> =
        flow {
            gates[query]?.await()
            readFailure?.let { throw it }
            emitAll(
                stored.map { foods ->
                    foods.filter { it.archivedAt == null && normalizeName(query) in normalizeName(it.name) }
                },
            )
        }

    override suspend fun archive(id: Long) = write("archive $id", id, Instant.EPOCH)

    override suspend fun restore(id: Long) {
        restoreGate?.await()
        write("restore $id", id, null)
    }

    private fun write(
        name: String,
        id: Long,
        archivedAt: Instant?,
    ) {
        writes += name
        writeFailure?.let { throw it }
        stored.update { foods -> foods.map { if (it.id == id) it.copy(archivedAt = archivedAt) else it } }
    }

    override fun archivedFoods(): Flow<List<Food>> = error("Not used by the list")

    override suspend fun food(id: Long): Food? = error("Not used by the list")

    override suspend fun foodByBarcode(barcode: String): Food? = error("Not used by the list")

    override suspend fun isBaseLocked(id: Long): Boolean = error("Not used by the list")

    override suspend fun save(
        id: Long?,
        draft: FoodDraft,
    ): SaveFoodResult = error("Not used by the list")
}
