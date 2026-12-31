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
