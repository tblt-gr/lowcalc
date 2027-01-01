package io.github.tbltgr.lowcalc.feature.foods

import io.github.tbltgr.lowcalc.core.domain.food.Food
import io.github.tbltgr.lowcalc.core.domain.food.FoodDraft
import io.github.tbltgr.lowcalc.core.domain.food.FoodOrigin
import io.github.tbltgr.lowcalc.core.domain.food.FoodProblem
import io.github.tbltgr.lowcalc.core.domain.food.FoodRepository
import io.github.tbltgr.lowcalc.core.domain.food.SaveFoodResult
import io.github.tbltgr.lowcalc.core.domain.food.problems
import io.github.tbltgr.lowcalc.core.domain.nutrition.FoodBase
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrients
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import java.time.Instant

private val Written = Instant.ofEpochMilli(1_000)

/** A stored food with these values and no other. */
internal fun stored(
    id: Long = 1,
    name: String = "Riz",
    base: FoodBase = FoodBase.G100,
    barcode: String? = null,
    origin: FoodOrigin = FoodOrigin.MANUAL,
    archivedAt: Instant? = null,
    vararg values: Pair<Nutrient, Double> =
        arrayOf(
            Nutrient.ENERGY to 362.0,
            Nutrient.PROTEIN to 13.0,
            Nutrient.CARBS to 60.0,
            Nutrient.FAT to 7.0,
        ),
) = Food(id, name, base, barcode, Nutrients(values.toMap()), origin, Instant.EPOCH, Instant.EPOCH, archivedAt)

/** Keeps the promises of [FoodRepository] over foods held in memory. */
internal class FakeFormRepository(
    vararg foods: Food,
) : FoodRepository {
    val rows = foods.associateBy { it.id }.toMutableMap()

    /** The foods that a saved meal uses. */
    val used = mutableSetOf<Long>()
    val writes = mutableListOf<String>()
    var readGate: CompletableDeferred<Unit>? = null

    /** Holds the next answers about the lock. */
    var lockGate: CompletableDeferred<Unit>? = null
    var writeGate: CompletableDeferred<Unit>? = null
    var readFailure: Throwable? = null
    var writeFailure: Throwable? = null

    override suspend fun food(id: Long): Food? {
        readGate?.await()
        readFailure?.let { throw it }
        return rows[id]
    }

    /** The codes looked for among the foods. */
    val codesRead = mutableListOf<String>()
    var barcodeFailure: Throwable? = null

    override suspend fun foodByBarcode(barcode: String): Food? {
        codesRead += barcode
        barcodeFailure?.let { throw it }
        return rows.values.find { it.barcode == barcode }
    }

    override suspend fun isBaseLocked(id: Long): Boolean {
        lockGate?.await()
        return id in used
    }

    override suspend fun save(
        id: Long?,
        draft: FoodDraft,
    ): SaveFoodResult {
        writes += "save $id"
        writeGate?.await()
        writeFailure?.let { throw it }
        val (missing, refused) = draft.problems().partition { it is FoodProblem.Missing }
        require(refused.isEmpty()) { "The draft cannot be saved: $refused" }
        val previous = id?.let { requireNotNull(rows[it]) { "No food has the id $it" } }
        require(id !in used || missing.isEmpty())
        if (previous != null && id in used && draft.base != previous.base) return SaveFoodResult.BaseLocked
        val holder = draft.barcode?.let { foodByBarcode(it) }
        if (holder != null && holder.id != id) return SaveFoodResult.BarcodeTaken(holder)
        val key = id ?: ((rows.keys.maxOrNull() ?: 0) + 1)
        rows[key] =
            Food(
                id = key,
                name = draft.name.trim(),
                base = draft.base,
                barcode = draft.barcode,
                nutrients = draft.nutrients,
                origin = draft.origin,
                createdAt = previous?.createdAt ?: Written,
                updatedAt = Written,
                archivedAt = previous?.archivedAt,
            )
        return SaveFoodResult.Saved(key)
    }

    override suspend fun archive(id: Long) = setArchived("archive", id, Written)

    override suspend fun restore(id: Long) = setArchived("restore", id, null)

    private suspend fun setArchived(
        verb: String,
        id: Long,
        at: Instant?,
    ) {
        writes += "$verb $id"
        writeGate?.await()
        writeFailure?.let { throw it }
        rows[id] = requireNotNull(rows[id]) { "No food has the id $id" }.copy(archivedAt = at)
    }

    override fun foods(query: String): Flow<List<Food>> = error("Not used by the form")

    override fun archivedFoods(): Flow<List<Food>> = error("Not used by the form")
}
