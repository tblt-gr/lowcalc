package io.github.tbltgr.lowcalc.core.data

import androidx.room3.testing.MigrationTestHelper
import androidx.room3.useReaderConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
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
import java.security.MessageDigest

/**
 * SHA-256 of the exported schema of each database version. A new version adds its entry and its
 * migration. A released one never changes, even though the build rewrites its file.
 */
private val SCHEMAS =
    mapOf(
        1 to "2d09cfe0848682e7bfdcc8fd0567a9e769a1978f9b619b09b8470413b4d331fe",
    )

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
            val repository = DataModule.profileRepository(database)

            assertEquals(ThemeMode.DARK, repository.themeMode.first())
            database.close()
        }

    private fun sha256(file: File): String =
        MessageDigest
            .getInstance("SHA-256")
            .digest(file.readBytes())
            .joinToString("") { "%02x".format(it) }
}
