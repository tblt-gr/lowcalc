package io.github.tbltgr.lowcalc.core.data.db

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query

@Dao
internal interface SchemaDao {
    @Insert
    suspend fun insert(slot: SchemaSlotEntity): Long

    @Query("SELECT * FROM schema_slot ORDER BY position, id")
    suspend fun slots(): List<SchemaSlotEntity>

    @Query("DELETE FROM schema_slot")
    suspend fun deleteSlots()
}
