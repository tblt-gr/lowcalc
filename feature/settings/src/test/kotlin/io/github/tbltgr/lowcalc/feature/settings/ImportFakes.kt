package io.github.tbltgr.lowcalc.feature.settings

import io.github.tbltgr.lowcalc.core.domain.food.Food
import io.github.tbltgr.lowcalc.core.domain.food.FoodDraft
import io.github.tbltgr.lowcalc.core.domain.food.FoodOrigin
import io.github.tbltgr.lowcalc.core.domain.food.FoodRepository
import io.github.tbltgr.lowcalc.core.domain.food.SaveFoodResult
import io.github.tbltgr.lowcalc.core.domain.importing.FoodImporter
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

internal fun storedFood(
    name: String,
    barcode: String? = null,
    archived: Boolean = false,
) = Food(
    id = name.hashCode().toLong(),
    name = name,
    base = FoodBase.G100,
    barcode = barcode,
    nutrients = Nutrients(emptyMap()),
    origin = FoodOrigin.MANUAL,
    createdAt = Instant.EPOCH,
    updatedAt = Instant.EPOCH,
    archivedAt = Instant.EPOCH.takeIf { archived },
)

/** The foods of the app, in memory. */
internal class FakeFoodStore(
    vararg foods: Food,
) : FoodRepository {
    val stored = MutableStateFlow(foods.toList())
    var readFailure: Throwable? = null

    /** Foods that a new reading finds, and that those already under way have not been told of. */
    var unseen = emptyList<Food>()

    private fun read(archived: Boolean): Flow<List<Food>> =
        flow {
            readFailure?.let { throw it }
            emitAll(stored.map { foods -> (foods + unseen).filter { (it.archivedAt != null) == archived } })
        }

    override fun foods(query: String) = read(archived = false)

    override fun archivedFoods() = read(archived = true)

    override suspend fun food(id: Long): Food? = error("Not used by the import")

    override suspend fun foodByBarcode(barcode: String): Food? = error("Not used by the import")

    override suspend fun isBaseLocked(id: Long): Boolean = error("Not used by the import")

    override suspend fun save(
        id: Long?,
        draft: FoodDraft,
    ): SaveFoodResult = error("Not used by the import")

    override suspend fun archive(id: Long) = error("Not used by the import")

    override suspend fun restore(id: Long) = error("Not used by the import")
}

/** Adds to [foods] what it is given, once [gate] lets it. */
internal class FakeImporter(
    private val foods: FakeFoodStore,
) : FoodImporter {
    val imports = mutableListOf<List<FoodDraft>>()
    var gate: CompletableDeferred<Unit>? = null
    var failure: Throwable? = null

    override suspend fun import(drafts: List<FoodDraft>) {
        imports += drafts
        gate?.await()
        failure?.let { throw it }
        foods.stored.update { stored -> stored + drafts.map { storedFood(it.name, it.barcode) } }
    }
}
