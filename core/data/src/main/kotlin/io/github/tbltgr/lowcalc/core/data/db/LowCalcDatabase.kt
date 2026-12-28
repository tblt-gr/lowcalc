package io.github.tbltgr.lowcalc.core.data.db

import androidx.room3.Database
import androidx.room3.RoomDatabase

@Database(entities = [ProfileEntity::class], version = 1)
internal abstract class LowCalcDatabase : RoomDatabase() {
    abstract fun profileDao(): ProfileDao
}
