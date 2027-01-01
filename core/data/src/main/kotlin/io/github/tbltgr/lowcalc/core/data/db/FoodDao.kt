package io.github.tbltgr.lowcalc.core.data.db

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.Update
import kotlinx.coroutines.flow.Flow

@Dao
internal interface FoodDao {
    // instr rather than LIKE: no character of the query is special. An empty query is in every name.
    @Query(
        "SELECT * FROM food WHERE archived_at IS NULL AND instr(normalized_name, :query) > 0 " +
            "ORDER BY normalized_name, id",
    )
    fun foods(query: String): Flow<List<FoodEntity>>

    @Query("SELECT * FROM food WHERE archived_at IS NOT NULL ORDER BY normalized_name, id")
    fun archivedFoods(): Flow<List<FoodEntity>>

    @Query("SELECT * FROM food WHERE id = :id")
    suspend fun food(id: Long): FoodEntity?

    @Query("SELECT * FROM food WHERE barcode = :barcode")
    suspend fun foodByBarcode(barcode: String): FoodEntity?

    // Called in the same write transaction as insert, including archived rows.
    @Query(
        "SELECT CASE WHEN :sequence < :limit THEN :sequence + 1 " +
            "WHEN COALESCE((SELECT MAX(id) FROM food WHERE id < :limit), 0) < :limit - 1 " +
            "THEN COALESCE((SELECT MAX(id) FROM food WHERE id < :limit), 0) + 1 " +
            "WHEN NOT EXISTS (SELECT 1 FROM food WHERE id = 1) THEN 1 " +
            "ELSE (SELECT MIN(f.id + 1) FROM food f WHERE f.id < :limit " +
            "AND NOT EXISTS (SELECT 1 FROM food next WHERE next.id = f.id + 1)) END",
    )
    suspend fun nextId(
        sequence: Long,
        limit: Long,
    ): Long?

    @Insert
    suspend fun insert(food: FoodEntity): Long

    @Update
    suspend fun update(food: FoodEntity)

    /** Returns the number of foods with this id. An archived food keeps its first archive date. */
    @Query("UPDATE food SET archived_at = COALESCE(archived_at, :now) WHERE id = :id")
    suspend fun archive(
        id: Long,
        now: Long,
    ): Int

    /** Returns the number of foods with this id. */
    @Query("UPDATE food SET archived_at = NULL WHERE id = :id")
    suspend fun restore(id: Long): Int
}
