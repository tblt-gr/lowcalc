package io.github.tbltgr.lowcalc.core.data

import androidx.room3.executeSQL
import androidx.room3.testing.MigrationTestHelper
import androidx.room3.useReaderConnection
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.sqlite.execSQL
import androidx.test.platform.app.InstrumentationRegistry
import io.github.tbltgr.lowcalc.core.data.db.LowCalcDatabase
import io.github.tbltgr.lowcalc.core.data.di.DataModule
import io.github.tbltgr.lowcalc.core.domain.settings.ThemeMode
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.io.File

/**
 * The identity Room gives to the entities of version 1. The build rewrites `1.json` when an entity
 * changes, so this is what fails then: add a version and its migration, never edit this value.
 */
private const val VERSION_1_IDENTITY = "32f3426a9b2b7bed279a96c83567526e"

@RunWith(RobolectricTestRunner::class)
class SchemaTest {
    private val context = RuntimeEnvironment.getApplication()
    private val file = context.getDatabasePath("lowcalc.db")

    @get:Rule
    val helper =
        MigrationTestHelper(
            instrumentation = InstrumentationRegistry.getInstrumentation(),
            file = file,
            driver = AndroidSQLiteDriver(),
            databaseClass = LowCalcDatabase::class,
        )

    @Test
    fun versionOneIsFrozen() {
        val schema = File("schemas/${LowCalcDatabase::class.java.name}/1.json").readText()

        assertEquals(VERSION_1_IDENTITY, Regex("\"identityHash\": \"(\\w+)\"").find(schema)?.groupValues?.get(1))
    }

    @Test
    fun aDatabaseCreatedFromVersionOneOpensWithRoom() =
        runTest {
            helper.createDatabase(1).run {
                execSQL("INSERT INTO profile (id, theme_mode) VALUES (1, 'DARK')")
                close()
            }

            val database = DataModule.database(context)
            val repository = DataModule.profileRepository(database)

            assertEquals(ThemeMode.DARK, repository.themeMode.first())
            database.close()
        }
}
