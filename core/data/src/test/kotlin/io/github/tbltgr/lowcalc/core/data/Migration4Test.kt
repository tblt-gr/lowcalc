package io.github.tbltgr.lowcalc.core.data

import androidx.room3.Room
import androidx.room3.RoomDatabase
import androidx.room3.testing.MigrationTestHelper
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.SQLiteDriver
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import androidx.test.platform.app.InstrumentationRegistry
import io.github.tbltgr.lowcalc.core.data.db.LowCalcDatabase
import io.github.tbltgr.lowcalc.core.data.db.MIGRATION_1_2
import io.github.tbltgr.lowcalc.core.data.db.MIGRATION_2_3
import io.github.tbltgr.lowcalc.core.data.db.MIGRATION_3_4
import io.github.tbltgr.lowcalc.core.data.di.DataModule
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

private val NEW_TABLES = listOf("goal", "schema_slot", "day", "day_slot", "day_item")

private val OLD_TABLES =
    listOf("profile", "food", "saved_meal", "saved_meal_item", "sqlite_sequence")

/** The migration to the tables of the goals, the schema and the days, on the file of an installed app. */
@RunWith(RobolectricTestRunner::class)
class Migration4Test {
    private val context = RuntimeEnvironment.getApplication()
    private val file = context.getDatabasePath("lowcalc.db")

    @get:Rule
    val helper =
        MigrationTestHelper(
            instrumentation = InstrumentationRegistry.getInstrumentation(),
            file = file,
            driver = BundledSQLiteDriver(),
            databaseClass = LowCalcDatabase::class,
        )

    @Test
    fun aFilledVersionThreeMigratesWithEveryRowUnchanged() =
        runTest {
            val old = createFilledVersionThree()

            val database = DataModule.database(context)
            val migrated = database.rowsOf(OLD_TABLES)
            val followed = database.rows("SELECT followed_goal_id FROM profile")
            val added = database.rowsOf(NEW_TABLES)
            val broken = database.rows("PRAGMA foreign_key_check")
            database.close()

            // The profile has one column more, which is empty.
            assertEquals(old + ("profile" to listOf(old.getValue("profile").single() + null)), migrated)
            assertEquals(listOf(listOf(null)), followed)
            assertEquals(NEW_TABLES.associateWith { emptyList<List<String?>>() }, added)
            assertEquals(emptyList<List<String?>>(), broken)
        }

    @Test
    fun aVersionThreeWithoutAProfileMigrates() =
        runTest {
            helper.createDatabase(3).close()

            val database = DataModule.database(context)
            val profile = database.rows("SELECT * FROM profile")
            database.close()

            assertEquals(emptyList<List<String?>>(), profile)
        }

    // Foreign keys are off while Room migrates, and on afterwards.
    @Test
    fun theFollowedGoalOfAMigratedProfileIsAGoalOrNothing() =
        runTest {
            createFilledVersionThree()
            val database = DataModule.database(context)
            database.write("INSERT INTO goal VALUES (1, 'Sèche', 0, -0.15, 2.0, 1.0, NULL)")
            database.write("UPDATE profile SET followed_goal_id = 1")

            val refused = runCatching { database.write("UPDATE profile SET followed_goal_id = 2") }
            database.write("DELETE FROM goal")
            val profile = database.rows("SELECT weight_kg, theme_mode, followed_goal_id FROM profile")
            database.close()

            assertEquals(true, refused.isFailure)
            assertEquals(listOf(listOf("80.0", "DARK", null)), profile)
        }

    @Test
    fun versionsOneAndTwoMigrateThroughToFour() =
        runTest {
            listOf(1, 2).forEach { version ->
                helper.createDatabase(version).run {
                    execSQL("INSERT INTO profile VALUES (1, 80.0, 0.2, 0.15, 1.4, 'DARK')")
                    close()
                }

                val database = DataModule.database(context)
                val profile = database.rows("SELECT * FROM profile")
                val added = database.rowsOf(NEW_TABLES)
                val reached = database.rows("PRAGMA user_version")
                database.close()

                assertEquals(listOf(listOf("1", "80.0", "0.2", "0.15", "1.4", "DARK", null)), profile)
                assertEquals(NEW_TABLES.associateWith { emptyList<List<String?>>() }, added)
                assertEquals(listOf(listOf("4")), reached)
                context.deleteDatabase(file.name)
            }
        }

    // Every statement of the transaction in turn: those of the migration, and the checks that Room runs after it.
    @Test
    fun aMigrationThatFailsHalfWayLeavesAVersionThreeDatabaseWithAllItsRows() =
        runTest {
            createFilledVersionThree()
            val old = versionThreeContent()
            val statements = statementsOfTheMigration()
            assertTrue("DROP TABLE `profile`" in statements)

            statements.forEach { failing ->
                context.deleteDatabase(file.name)
                createFilledVersionThree()
                val driver = HookedDriver()
                var failed = false
                driver.onStep = { sql ->
                    if (sql == failing && !failed) {
                        failed = true
                        error("Interrupted")
                    }
                }
                val database = open(driver)

                val opening = runCatching { database.rows("SELECT 1") }
                database.close()

                assertTrue(failing, failed && opening.isFailure)
                assertEquals(failing, old, versionThreeContent())
            }
            // What is left is still a database that migrates.
            val database = DataModule.database(context)
            assertEquals(listOf(listOf("4")), database.rows("PRAGMA user_version"))
            database.close()
        }

    /** The database as the app opens it, but on [driver]. */
    private fun open(driver: SQLiteDriver): LowCalcDatabase =
        Room
            .databaseBuilder<LowCalcDatabase>(context, file.name)
            .setDriver(driver)
            .setJournalMode(RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING)
            .setSingleConnectionPool()
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
            .build()

    /** The SQL run between the start of the transaction and its commit. */
    private suspend fun statementsOfTheMigration(): Set<String> {
        val driver = HookedDriver()
        val statements = mutableSetOf<String>()
        var migrating = false
        driver.onStep = { sql ->
            if (sql == "END TRANSACTION") migrating = false
            if (migrating) statements.add(sql)
            if (sql == "BEGIN EXCLUSIVE TRANSACTION") migrating = true
        }
        val database = open(driver)
        database.rows("SELECT 1")
        database.close()
        return statements
    }

    /** The version, the SQL of every table and index, and every row. */
    private fun versionThreeContent(): List<List<List<String?>>> =
        BundledSQLiteDriver().open(file.path).use { connection ->
            val queries =
                listOf("PRAGMA user_version", "SELECT name, sql FROM sqlite_master ORDER BY name") +
                    (OLD_TABLES + "room_master_table").map { "SELECT * FROM $it ORDER BY rowid" }
            queries.map { connection.rows(it) }
        }

    /** Returns the rows written, table by table. */
    private suspend fun createFilledVersionThree(): Map<String, List<List<String?>>> =
        helper.createDatabase(3).run {
            fill()
            val rows = OLD_TABLES.associateWith { rows("SELECT * FROM $it ORDER BY rowid") }
            close()
            rows
        }

    /** A profile, foods (with a barcode, incomplete, archived) and meals, one of them archived. */
    private fun SQLiteConnection.fill() {
        execSQL("INSERT INTO profile VALUES (1, 80.0, 0.2, 0.15, 1.4, 'DARK')")
        execSQL(
            "INSERT INTO food VALUES (4, 'Crème', 'creme', 'ML100', '12345678', 300.0, 2.5, 3.0, 30.0, " +
                "0.0, 0.1, 3.0, 0.0, 'OFF', 10, 20, NULL)",
        )
        execSQL(
            "INSERT INTO food VALUES (9, 'Son', 'son', 'G100', NULL, NULL, NULL, NULL, NULL, NULL, NULL, " +
                "NULL, NULL, 'IMPORT', 11, 21, NULL)",
        )
        execSQL(
            "INSERT INTO food VALUES (12, 'Œuf', 'oeuf', 'PIECE', NULL, 72.0, 6.3, 0.4, 4.8, NULL, NULL, NULL, " +
                "NULL, 'MANUAL', 12, 22, 32)",
        )
        execSQL("INSERT INTO saved_meal VALUES (2, 'Porridge', 'porridge', 40, 50, NULL)")
        execSQL("INSERT INTO saved_meal VALUES (7, 'Goûter', 'gouter', 41, 51, 61)")
        execSQL("INSERT INTO saved_meal_item VALUES (3, 2, 4, 200.0, 0)")
        execSQL("INSERT INTO saved_meal_item VALUES (5, 2, 12, 1.5, 1)")
        execSQL("INSERT INTO saved_meal_item VALUES (8, 7, 12, 2.0, 0)")
    }

    private suspend fun LowCalcDatabase.rowsOf(tables: List<String>) =
        tables.associateWith { rows("SELECT * FROM $it ORDER BY rowid") }

    private fun SQLiteConnection.rows(sql: String): List<List<String?>> =
        prepare(sql).use { statement ->
            buildList {
                while (statement.step()) {
                    add(List(statement.getColumnCount()) { if (statement.isNull(it)) null else statement.getText(it) })
                }
            }
        }
}
