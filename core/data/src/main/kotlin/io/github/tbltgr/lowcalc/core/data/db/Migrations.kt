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

/** Adds the saved meals. */
internal val MIGRATION_2_3 =
    object : Migration(2, 3) {
        override suspend fun migrate(connection: SQLiteConnection) {
            connection.execSQL(
                "CREATE TABLE IF NOT EXISTS `saved_meal` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`name` TEXT NOT NULL, `normalized_name` TEXT NOT NULL, `created_at` INTEGER NOT NULL, " +
                    "`updated_at` INTEGER NOT NULL, `archived_at` INTEGER)",
            )
            connection.execSQL(
                "CREATE TABLE IF NOT EXISTS `saved_meal_item` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`meal_id` INTEGER NOT NULL, `food_id` INTEGER NOT NULL, `quantity` REAL NOT NULL, " +
                    "`position` INTEGER NOT NULL, " +
                    "FOREIGN KEY(`meal_id`) REFERENCES `saved_meal`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE , " +
                    "FOREIGN KEY(`food_id`) REFERENCES `food`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT )",
            )
            connection.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_saved_meal_item_meal_id` ON `saved_meal_item` (`meal_id`)",
            )
            connection.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_saved_meal_item_food_id` ON `saved_meal_item` (`food_id`)",
            )
        }
    }

/** Adds the goals, the meal schema and the days. */
internal val MIGRATION_3_4 =
    object : Migration(3, 4) {
        override suspend fun migrate(connection: SQLiteConnection) {
            // First the goals, which the profile refers to.
            connection.createGoals()
            connection.addFollowedGoal()
            connection.createSchemaSlots()
            connection.createDays()
        }
    }

private fun SQLiteConnection.createGoals() {
    execSQL(
        "CREATE TABLE IF NOT EXISTS `goal` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
            "`name` TEXT NOT NULL, `position` INTEGER NOT NULL, `adjustment` REAL NOT NULL, " +
            "`protein_per_kg` REAL NOT NULL, `fat_per_kg` REAL NOT NULL, `archived_at` INTEGER)",
    )
}

/**
 * ALTER TABLE would leave another SQL text than that of a new database: the profile is copied aside, created
 * again and copied back. No table refers to it, so dropping it changes no other row.
 */
private fun SQLiteConnection.addFollowedGoal() {
    val columns = "`id`, `weight_kg`, `body_fat`, `target_body_fat`, `activity`, `theme_mode`"
    execSQL("CREATE TABLE `profile_copy` AS SELECT $columns FROM `profile`")
    execSQL("DROP TABLE `profile`")
    execSQL(
        "CREATE TABLE IF NOT EXISTS `profile` (`id` INTEGER NOT NULL, `weight_kg` REAL, `body_fat` REAL, " +
            "`target_body_fat` REAL, `activity` REAL, `theme_mode` TEXT NOT NULL DEFAULT 'SYSTEM', " +
            "`followed_goal_id` INTEGER, PRIMARY KEY(`id`), " +
            "FOREIGN KEY(`followed_goal_id`) REFERENCES `goal`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL )",
    )
    execSQL("CREATE INDEX IF NOT EXISTS `index_profile_followed_goal_id` ON `profile` (`followed_goal_id`)")
    execSQL("INSERT INTO `profile` ($columns) SELECT $columns FROM `profile_copy`")
    execSQL("DROP TABLE `profile_copy`")
}

private fun SQLiteConnection.createSchemaSlots() {
    execSQL(
        "CREATE TABLE IF NOT EXISTS `schema_slot` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
            "`name` TEXT NOT NULL, `normalized_name` TEXT NOT NULL, `position` INTEGER NOT NULL, " +
            "`default_meal_id` INTEGER, " +
            "FOREIGN KEY(`default_meal_id`) REFERENCES `saved_meal`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL )",
    )
    execSQL(
        "CREATE UNIQUE INDEX IF NOT EXISTS `index_schema_slot_normalized_name` " +
            "ON `schema_slot` (`normalized_name`)",
    )
    execSQL(
        "CREATE INDEX IF NOT EXISTS `index_schema_slot_default_meal_id` ON `schema_slot` (`default_meal_id`)",
    )
}

/** The days, their slots and the ingredients of their meals. */
private fun SQLiteConnection.createDays() {
    execSQL(
        "CREATE TABLE IF NOT EXISTS `day` (`date` TEXT NOT NULL, `goal_name` TEXT NOT NULL, " +
            "`energy_rule` TEXT NOT NULL, `energy` INTEGER NOT NULL, `protein` INTEGER NOT NULL, " +
            "`carbs` INTEGER NOT NULL, `fat` INTEGER NOT NULL, `fiber` INTEGER NOT NULL, " +
            "`salt` INTEGER NOT NULL, `free_sugar` INTEGER NOT NULL, PRIMARY KEY(`date`))",
    )
    execSQL(
        "CREATE TABLE IF NOT EXISTS `day_slot` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
            "`date` TEXT NOT NULL, `name` TEXT NOT NULL, `normalized_name` TEXT NOT NULL, " +
            "`position` INTEGER NOT NULL, `added` INTEGER NOT NULL, `meal_name` TEXT, `saved_meal_id` INTEGER, " +
            "FOREIGN KEY(`date`) REFERENCES `day`(`date`) ON UPDATE NO ACTION ON DELETE CASCADE , " +
            "FOREIGN KEY(`saved_meal_id`) REFERENCES `saved_meal`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL )",
    )
    execSQL(
        "CREATE UNIQUE INDEX IF NOT EXISTS `index_day_slot_date_normalized_name` " +
            "ON `day_slot` (`date`, `normalized_name`)",
    )
    execSQL("CREATE INDEX IF NOT EXISTS `index_day_slot_saved_meal_id` ON `day_slot` (`saved_meal_id`)")
    execSQL(
        "CREATE TABLE IF NOT EXISTS `day_item` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
            "`slot_id` INTEGER NOT NULL, `position` INTEGER NOT NULL, `name` TEXT NOT NULL, " +
            "`quantity` REAL NOT NULL, `base` TEXT NOT NULL, `energy` REAL, `protein` REAL, `carbs` REAL, " +
            "`fat` REAL, `fiber` REAL, `salt` REAL, `sugar` REAL, `free_sugar` REAL, `food_id` INTEGER, " +
            "FOREIGN KEY(`slot_id`) REFERENCES `day_slot`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE , " +
            "FOREIGN KEY(`food_id`) REFERENCES `food`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL )",
    )
    execSQL("CREATE INDEX IF NOT EXISTS `index_day_item_slot_id` ON `day_item` (`slot_id`)")
    execSQL("CREATE INDEX IF NOT EXISTS `index_day_item_food_id` ON `day_item` (`food_id`)")
}
