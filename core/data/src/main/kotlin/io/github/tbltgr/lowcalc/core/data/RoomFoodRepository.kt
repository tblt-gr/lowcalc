package io.github.tbltgr.lowcalc.core.data

import androidx.room3.withWriteTransaction
import io.github.tbltgr.lowcalc.core.data.backup.MAX_ID
import io.github.tbltgr.lowcalc.core.data.db.FoodEntity
import io.github.tbltgr.lowcalc.core.data.db.LowCalcDatabase
import io.github.tbltgr.lowcalc.core.data.db.idSequence
import io.github.tbltgr.lowcalc.core.domain.food.Food
import io.github.tbltgr.lowcalc.core.domain.food.FoodDraft
import io.github.tbltgr.lowcalc.core.domain.food.FoodProblem
import io.github.tbltgr.lowcalc.core.domain.food.FoodRepository
import io.github.tbltgr.lowcalc.core.domain.food.SaveFoodResult
import io.github.tbltgr.lowcalc.core.domain.food.problems
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrients
import io.github.tbltgr.lowcalc.core.domain.text.normalizeName
import io.github.tbltgr.lowcalc.core.domain.text.storedName
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.time.Instant

/** A write to an id that no food has, one that a restored backup removed for instance, throws. */
internal class RoomFoodRepository(
    private val database: LowCalcDatabase,
    private val clock: Clock,
) : FoodRepository {
    private val dao = database.foodDao()
    private val mealDao = database.savedMealDao()

    override fun foods(query: String): Flow<List<Food>> = dao.foods(normalizeName(query)).map { it.toFoods() }

    override fun archivedFoods(): Flow<List<Food>> = dao.archivedFoods().map { it.toFoods() }

    override suspend fun food(id: Long): Food? = dao.food(id)?.toFood()

    override suspend fun foodByBarcode(barcode: String): Food? = dao.foodByBarcode(barcode)?.toFood()

    override suspend fun isBaseLocked(id: Long): Boolean = mealDao.usesFood(id)

    override suspend fun save(
        id: Long?,
        draft: FoodDraft,
    ): SaveFoodResult {
        // An imported food may lack values: it is stored as incomplete.
        val (missing, refused) = draft.problems().partition { it is FoodProblem.Missing }
        require(refused.isEmpty()) { "The draft cannot be saved: $refused" }
        // One transaction, so that no other write comes between the checks and this one.
        return database.withWriteTransaction {
            val previous = id?.let { requireNotNull(dao.food(it)) { "No food has the id $it" } }
            val used = previous != null && mealDao.usesFood(previous.id)
            require(!used || missing.isEmpty()) { "A saved meal uses the food, which would be incomplete: $missing" }
            val holder = draft.barcode?.let { dao.foodByBarcode(it) }
            when {
                // Before the barcode: another barcode would not let this save through.
                used && draft.base != previous.base -> SaveFoodResult.BaseLocked

                holder != null && holder.id != id -> SaveFoodResult.BarcodeTaken(holder.toFood())

                else -> SaveFoodResult.Saved(write(draft, previous))
            }
        }
    }

    override suspend fun archive(id: Long) = requireFound(id, dao.archive(id, clock.millis()))

    override suspend fun restore(id: Long) = requireFound(id, dao.restore(id))

    private suspend fun write(
        draft: FoodDraft,
        previous: FoodEntity?,
    ): Long {
        val now = clock.millis()
        val name = storedName(draft.name)
        val row =
            FoodEntity(
                id =
                    previous?.id ?: requireNotNull(dao.nextId(database.idSequence("food"), MAX_ID)) {
                        "No id is available"
                    },
                name = name,
                normalizedName = normalizeName(name),
                base = draft.base,
                barcode = draft.barcode,
                energy = draft.nutrients[Nutrient.ENERGY],
                protein = draft.nutrients[Nutrient.PROTEIN],
                carbs = draft.nutrients[Nutrient.CARBS],
                fat = draft.nutrients[Nutrient.FAT],
                fiber = draft.nutrients[Nutrient.FIBER],
                salt = draft.nutrients[Nutrient.SALT],
                sugar = draft.nutrients[Nutrient.SUGAR],
                freeSugar = draft.nutrients[Nutrient.FREE_SUGAR],
                origin = draft.origin,
                createdAt = previous?.createdAt ?: now,
                updatedAt = now,
                archivedAt = previous?.archivedAt,
            )
        if (previous == null) return dao.insert(row)
        dao.update(row)
        return row.id
    }
}

private fun requireFound(
    id: Long,
    found: Int,
) = require(found == 1) { "No food has the id $id" }

private fun List<FoodEntity>.toFoods() = map { it.toFood() }

internal fun FoodEntity.toFood() =
    Food(
        id = id,
        name = name,
        base = base,
        barcode = barcode,
        // An unknown value has no entry.
        nutrients =
            Nutrients(
                buildMap { Nutrient.entries.forEach { nutrient -> value(nutrient)?.let { put(nutrient, it) } } },
            ),
        origin = origin,
        createdAt = Instant.ofEpochMilli(createdAt),
        updatedAt = Instant.ofEpochMilli(updatedAt),
        archivedAt = archivedAt?.let(Instant::ofEpochMilli),
    )

private fun FoodEntity.value(nutrient: Nutrient): Double? =
    when (nutrient) {
        Nutrient.ENERGY -> energy
        Nutrient.PROTEIN -> protein
        Nutrient.CARBS -> carbs
        Nutrient.FAT -> fat
        Nutrient.FIBER -> fiber
        Nutrient.SALT -> salt
        Nutrient.SUGAR -> sugar
        Nutrient.FREE_SUGAR -> freeSugar
    }
