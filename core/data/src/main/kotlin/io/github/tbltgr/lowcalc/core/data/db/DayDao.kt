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
}
