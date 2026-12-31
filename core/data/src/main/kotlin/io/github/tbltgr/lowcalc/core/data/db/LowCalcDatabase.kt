package io.github.tbltgr.lowcalc.core.data.db

import androidx.room3.Database
import androidx.room3.RoomDatabase

@Database(entities = [ProfileEntity::class, FoodEntity::class], version = 2)
internal abstract class LowCalcDatabase : RoomDatabase() {
    abstract fun profileDao(): ProfileDao

    abstract fun foodDao(): FoodDao
}
