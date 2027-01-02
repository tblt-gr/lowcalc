package io.github.tbltgr.lowcalc.core.data.db

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query

@Dao
internal interface DayDao {
    @Insert
    suspend fun insert(day: DayEntity)

    @Insert
    suspend fun insertSlot(slot: DaySlotEntity): Long

    @Insert
    suspend fun insertItem(item: DayItemEntity): Long

    @Query("SELECT * FROM day WHERE date = :date")
    suspend fun day(date: String): DayEntity?

    @Query("SELECT * FROM day_slot WHERE date = :date ORDER BY position, id")
    suspend fun slots(date: String): List<DaySlotEntity>

    @Query("SELECT * FROM day_item WHERE slot_id = :slotId ORDER BY position, id")
    suspend fun items(slotId: Long): List<DayItemEntity>

    /** Its slots and their items go with it. */
    @Query("DELETE FROM day WHERE date = :date")
    suspend fun delete(date: String)

    /** Its items go with it. */
    @Query("DELETE FROM day_slot WHERE id = :id")
    suspend fun deleteSlot(id: Long)

    // With the next one, what tells a food or a saved meal from another that was later given its id.
    @Query("SELECT created_at FROM food WHERE id = :id")
    suspend fun foodCreatedAt(id: Long): Long?

    @Query("SELECT created_at FROM saved_meal WHERE id = :id")
    suspend fun mealCreatedAt(id: Long): Long?
}
