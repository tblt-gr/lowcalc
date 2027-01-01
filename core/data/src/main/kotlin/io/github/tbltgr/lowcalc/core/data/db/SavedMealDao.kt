package io.github.tbltgr.lowcalc.core.data.db

import androidx.room3.Dao
import androidx.room3.Embedded
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.Relation
import androidx.room3.Transaction
import androidx.room3.Update
import kotlinx.coroutines.flow.Flow

/** An ingredient with its food. */
internal data class SavedMealItemWithFood(
    @Embedded val item: SavedMealItemEntity,
    @Relation(parentColumns = ["food_id"], entityColumns = ["id"]) val food: FoodEntity,
)

/** A meal with its ingredients, in no particular order. */
internal data class SavedMealWithItems(
    @Embedded val meal: SavedMealEntity,
    @Relation(entity = SavedMealItemEntity::class, parentColumns = ["id"], entityColumns = ["meal_id"])
    val items: List<SavedMealItemWithFood>,
)

/**
 * A meal is read in several statements: each read is a transaction, so that no write comes between them.
 * The flows watch the three tables, so they also emit when a food changes.
 */
@Dao
internal interface SavedMealDao {
    // The same search and order as the foods.
    @Transaction
    @Query(
        "SELECT * FROM saved_meal WHERE archived_at IS NULL AND instr(normalized_name, :query) > 0 " +
            "ORDER BY normalized_name, id",
    )
    fun meals(query: String): Flow<List<SavedMealWithItems>>

    @Transaction
    @Query("SELECT * FROM saved_meal WHERE archived_at IS NOT NULL ORDER BY normalized_name, id")
    fun archivedMeals(): Flow<List<SavedMealWithItems>>

    @Transaction
    @Query("SELECT * FROM saved_meal WHERE id = :id")
    suspend fun meal(id: Long): SavedMealWithItems?

    /** Whether a meal, archived or not, has this food. */
    @Query("SELECT EXISTS(SELECT 1 FROM saved_meal_item WHERE food_id = :foodId)")
    suspend fun usesFood(foodId: Long): Boolean

    // Called in the same write transaction as insert, including archived rows.
    @Query(
        "SELECT CASE WHEN :sequence < :limit THEN :sequence + 1 " +
            "WHEN COALESCE((SELECT MAX(id) FROM saved_meal WHERE id < :limit), 0) < :limit - 1 " +
            "THEN COALESCE((SELECT MAX(id) FROM saved_meal WHERE id < :limit), 0) + 1 " +
            "WHEN NOT EXISTS (SELECT 1 FROM saved_meal WHERE id = 1) THEN 1 " +
            "ELSE (SELECT MIN(f.id + 1) FROM saved_meal f WHERE f.id < :limit " +
            "AND NOT EXISTS (SELECT 1 FROM saved_meal next WHERE next.id = f.id + 1)) END",
    )
    suspend fun nextId(
        sequence: Long,
        limit: Long,
    ): Long?

    @Insert
    suspend fun insert(meal: SavedMealEntity): Long

    @Update
    suspend fun update(meal: SavedMealEntity)

    @Insert
    suspend fun insertItems(items: List<SavedMealItemEntity>)

    @Query("DELETE FROM saved_meal_item WHERE meal_id = :mealId")
    suspend fun deleteItems(mealId: Long)

    /** Returns the number of meals with this id. An archived meal keeps its first archive date. */
    @Query("UPDATE saved_meal SET archived_at = COALESCE(archived_at, :now) WHERE id = :id")
    suspend fun archive(
        id: Long,
        now: Long,
    ): Int

    /** Returns the number of meals with this id. */
    @Query("UPDATE saved_meal SET archived_at = NULL WHERE id = :id")
    suspend fun restore(id: Long): Int
}
