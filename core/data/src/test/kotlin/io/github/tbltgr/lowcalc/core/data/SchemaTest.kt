package io.github.tbltgr.lowcalc.core.data

import androidx.room3.testing.MigrationTestHelper
import androidx.room3.useReaderConnection
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import androidx.test.platform.app.InstrumentationRegistry
import io.github.tbltgr.lowcalc.core.data.db.LowCalcDatabase
import io.github.tbltgr.lowcalc.core.data.db.MIGRATION_1_2
import io.github.tbltgr.lowcalc.core.data.db.MIGRATION_2_3
import io.github.tbltgr.lowcalc.core.data.di.DataModule
import io.github.tbltgr.lowcalc.core.domain.settings.ThemeMode
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.io.File
import java.security.MessageDigest

/**
 * SHA-256 of the exported schema of each database version. A new version adds its entry and its
 * migration. A released one never changes, even though the build rewrites its file.
 */
private val SCHEMAS =
    mapOf(
        1 to "2d09cfe0848682e7bfdcc8fd0567a9e769a1978f9b619b09b8470413b4d331fe",
        2 to "b41d710bf1eb9f68a8a44cd08609d978412e95eb6d473cdd354a451ce74239f0",
        3 to "f074401fc409fca4dd955c66f2cbc28270209cd15f68bfeb6c57d7755193d127",
        4 to "66f329e35eb847fe2f28420560d0c1ff7032f4a973b269ca92eb2e3728945923",
    )

private val PROFILE = listOf("1", "80.0", "0.2", "0.15", "1.4", "DARK")

@RunWith(RobolectricTestRunner::class)
class SchemaTest {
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
    fun exportedSchemasAreTheRecordedOnes() {
        val exported = File("schemas/${LowCalcDatabase::class.java.name}").listFiles().orEmpty()

        assertEquals(
            SCHEMAS.mapKeys { "${it.key}.json" },
            exported.associate { it.name to sha256(it) },
        )
    }

    @Test
    fun theCurrentVersionIsRecorded() =
        runTest {
            val database = DataModule.database(context)
            val version =
                database.useReaderConnection { connection ->
                    connection.usePrepared("PRAGMA user_version") {
                        it.step()
                        it.getInt(0)
                    }
                }
            database.close()

            assertEquals(SCHEMAS.keys.max(), version)
        }

    @Test
    fun aDatabaseCreatedFromVersionOneOpensWithRoom() =
        runTest {
            helper.createDatabase(1).run {
                execSQL("INSERT INTO profile (id, theme_mode) VALUES (1, 'DARK')")
                close()
            }

            val database = DataModule.database(context)
            val repository = DataModule.profileRepository(database, DataModule.today())

            assertEquals(ThemeMode.DARK, repository.themeMode.first())
            database.close()
        }

    @Test
    fun aFilledVersionOneMigratesWithItsProfileAndNoFoodOrMeal() =
        runTest {
            helper.createDatabase(1).run {
                execSQL("INSERT INTO profile VALUES (1, 80.0, 0.2, 0.15, 1.4, 'DARK')")
                close()
            }

            // Checks columns and indices against the exported schema of version 3, not all of their SQL.
            val migrated = helper.runMigrationsAndValidate(3, listOf(MIGRATION_1_2, MIGRATION_2_3))

            assertEquals(listOf(PROFILE), migrated.rows("SELECT * FROM profile"))
            listOf("food", "saved_meal", "saved_meal_item").forEach {
                assertEquals(it, listOf(listOf("0")), migrated.rows("SELECT COUNT(*) FROM $it"))
            }
            migrated.close()
        }

    @Test
    fun aFilledVersionTwoMigratesWithItsProfileAndFoodsUnchanged() =
        runTest {
            val old =
                helper.createDatabase(2).run {
                    execSQL("INSERT INTO profile VALUES (1, 80.0, 0.2, 0.15, 1.4, 'DARK')")
                    execSQL(
                        "INSERT INTO food VALUES (4, 'Crème', 'creme', 'ML100', '12345678', 300.0, 2.5, 3.0, 30.0, " +
                            "0.0, 0.1, 3.0, 0.0, 'OFF', 10, 20, 30)",
                    )
                    execSQL(
                        "INSERT INTO food VALUES (9, 'Son', 'son', 'G100', NULL, NULL, NULL, NULL, NULL, NULL, NULL, " +
                            "NULL, NULL, 'IMPORT', 11, 21, NULL)",
                    )
                    val rows = rows("SELECT * FROM food ORDER BY id")
                    close()
                    rows
                }

            val migrated = helper.runMigrationsAndValidate(3, listOf(MIGRATION_2_3))

            assertEquals(2, old.size)
            assertEquals(old, migrated.rows("SELECT * FROM food ORDER BY id"))
            assertEquals(listOf(PROFILE), migrated.rows("SELECT * FROM profile"))
            assertEquals(listOf(listOf("0")), migrated.rows("SELECT COUNT(*) FROM saved_meal"))
            assertEquals(listOf(listOf("0")), migrated.rows("SELECT COUNT(*) FROM saved_meal_item"))
            migrated.close()
        }

    // Room's validation misses parts of a table, AUTOINCREMENT for one.
    @Test
    fun aMigratedDatabaseHasTheTablesAndIndicesOfANewOne() =
        runTest {
            helper.createDatabase(1).close()
            val migrated = sqlOfTheOpenedDatabase()
            assertTrue(context.deleteDatabase(file.name))

            assertEquals(sqlOfTheOpenedDatabase(), migrated)
        }

    /** The SQL of every table and index, once the app has opened the database. */
    private suspend fun sqlOfTheOpenedDatabase(): Map<String, String?> {
        val database = DataModule.database(context)
        val sql =
            database.useReaderConnection { connection ->
                connection.usePrepared("SELECT name, sql FROM sqlite_master") {
                    buildMap {
                        while (it.step()) put(it.getText(0), if (it.isNull(1)) null else it.getText(1))
                    }
                }
            }
        database.close()
        return sql
    }

    private fun SQLiteConnection.rows(sql: String): List<List<String?>> =
        prepare(sql).use { statement ->
            buildList {
                while (statement.step()) {
                    add(List(statement.getColumnCount()) { if (statement.isNull(it)) null else statement.getText(it) })
                }
            }
        }

    private fun sha256(file: File): String =
        MessageDigest
            .getInstance("SHA-256")
            .digest(file.readBytes())
            .joinToString("") { "%02x".format(it) }
}
