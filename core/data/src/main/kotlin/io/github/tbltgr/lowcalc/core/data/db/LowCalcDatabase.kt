package io.github.tbltgr.lowcalc.core.data.db

import androidx.room3.Database
import androidx.room3.RoomDatabase

@Database(
    entities = [
        ProfileEntity::class,
        FoodEntity::class,
        SavedMealEntity::class,
        SavedMealItemEntity::class,
        GoalEntity::class,
        SchemaSlotEntity::class,
        DayEntity::class,
        DaySlotEntity::class,
        DayItemEntity::class,
    ],
    version = 4,
)
internal abstract class LowCalcDatabase : RoomDatabase() {
    abstract fun profileDao(): ProfileDao

    abstract fun foodDao(): FoodDao

    abstract fun savedMealDao(): SavedMealDao

    abstract fun backupDao(): BackupDao

    abstract fun goalDao(): GoalDao

    abstract fun schemaDao(): SchemaDao

    abstract fun dayDao(): DayDao
}
