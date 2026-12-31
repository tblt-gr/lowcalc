package io.github.tbltgr.lowcalc.core.data.db

import androidx.room3.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

/** Adds the foods. */
internal val MIGRATION_1_2 =
    object : Migration(1, 2) {
        override suspend fun migrate(connection: SQLiteConnection) {
            connection.execSQL(
                "CREATE TABLE IF NOT EXISTS `food` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`name` TEXT NOT NULL, `normalized_name` TEXT NOT NULL, `base` TEXT NOT NULL, " +
                    "`barcode` TEXT, `energy` REAL, `protein` REAL, `carbs` REAL, `fat` REAL, `fiber` REAL, " +
                    "`salt` REAL, `sugar` REAL, `free_sugar` REAL, `origin` TEXT NOT NULL, " +
                    "`created_at` INTEGER NOT NULL, `updated_at` INTEGER NOT NULL, `archived_at` INTEGER)",
            )
            connection.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_food_barcode` ON `food` (`barcode`)")
        }
    }
