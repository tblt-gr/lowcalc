package io.github.tbltgr.lowcalc.core.data.backup

import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import io.github.tbltgr.lowcalc.core.data.FoodStore
import io.github.tbltgr.lowcalc.core.data.HookedDriver
import io.github.tbltgr.lowcalc.core.data.draft
import io.github.tbltgr.lowcalc.core.domain.settings.ThemeMode
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.OutputStream

private const val FILE = "export.db"

@RunWith(RobolectricTestRunner::class)
class BackupExportTest {
    private val driver = HookedDriver()

    @get:Rule
    internal val store = FoodStore(driver, FILE)

    private suspend fun assertNothingWritten() {
        val output = ByteArrayOutputStream()

        val failure = runCatching { store.backups.export(output) }.exceptionOrNull()

        assertTrue("$failure", failure is IllegalStateException)
        assertEquals(0, output.size())
    }

    @Test
    fun anExportIsOneMomentEvenWhileAnotherWriteRuns() =
        runTest {
            val food = store.create(draft("Flocons"))
            store.createMeal("Porridge", food)
            var written = false
            driver.onStep = { sql ->
                if (!written && "FROM food ORDER BY id" in sql) {
                    written = true
                    writeFromAnotherConnection()
                }
            }

            val file = store.backups.bytes()
            driver.onStep = {}

            assertTrue(written)
            assertEquals(2, store.rows().size)
            val json = file.json()
            assertEquals(1, json.getValue("foods").jsonArray.size)
            assertEquals(1, json.getValue("meals").jsonArray.size)
            store.backups.valid(file)
        }

    /** A food and a meal that uses it, committed by another connection to the file. */
    private fun writeFromAnotherConnection() {
        val path = RuntimeEnvironment.getApplication().getDatabasePath(FILE).path
        BundledSQLiteDriver().open(path).use {
            it.execSQL("BEGIN IMMEDIATE")
            it.execSQL(
                "INSERT INTO food (id, name, normalized_name, base, energy, protein, carbs, fat, origin, " +
                    "created_at, updated_at) VALUES (2, 'Lait', 'lait', 'ML100', 1, 1, 1, 1, 'MANUAL', 0, 0)",
            )
            it.execSQL(
                "INSERT INTO saved_meal (id, name, normalized_name, created_at, updated_at) " +
                    "VALUES (2, 'Bol', 'bol', 0, 0)",
            )
            it.execSQL("INSERT INTO saved_meal_item (meal_id, food_id, quantity, position) VALUES (2, 2, 1, 0)")
            it.execSQL("COMMIT")
        }
    }

    @Test
    fun aStreamThatCannotTakeTheWholeFileFailsTheExport() =
        runTest {
            store.create(draft())
            val full =
                object : OutputStream() {
                    var room = 10

                    override fun write(b: Int) {
                        if (room-- == 0) throw IOException("no space left")
                    }
                }
            val unflushed =
                object : ByteArrayOutputStream() {
                    override fun flush() = throw IOException("no space left")
                }

            listOf(full, unflushed).forEach {
                val failure = runCatching { store.backups.export(it) }.exceptionOrNull()

                assertTrue("$failure", failure is IOException)
            }
        }

    @Test
    fun theStreamIsLeftOpen() =
        runTest {
            var closed = false
            val output =
                object : ByteArrayOutputStream() {
                    override fun close() {
                        closed = true
                    }
                }

            store.backups.export(output)

            assertEquals(false, closed)
        }

    @Test
    fun aFileTooLargeToBeReadIsNotWritten() =
        runTest {
            // Names that no repository saves, of 7,000,000 characters each.
            repeat(3) { store.create(draft()) }
            store.execute("UPDATE food SET name = printf('%.*c', 7000000, 'a')")

            assertNothingWritten()
        }

    @Test
    fun aFileThatCouldNotBeReadBackIsNotWritten() =
        runTest {
            store.create(draft())
            store.execute("UPDATE food SET name = ''")

            assertNothingWritten()
        }

    @Test
    fun aProfileIsExportedAsTheAppReadsIt() =
        runTest {
            store.profile.setThemeMode(ThemeMode.DARK)
            // Neither can be written by the app: it shows no body data and the theme of the phone.
            store.execute("UPDATE profile SET weight_kg = 10, body_fat = 0.2, theme_mode = 'BLUE'")

            val file = store.backups.bytes()

            val profile = file.json().getValue("profile").jsonObject
            assertEquals("null", profile.getValue("weightKg").jsonPrimitive.content)
            assertEquals("null", profile.getValue("bodyFat").jsonPrimitive.content)
            assertEquals("SYSTEM", profile.getValue("themeMode").jsonPrimitive.content)
            store.backups.valid(file)
        }

    @Test
    fun theTimeOfTheExportHasThePrecisionOfTheDatabase() =
        runTest {
            store.clock.now = store.clock.now.plusNanos(1_234_567)

            val createdAt =
                store.backups
                    .bytes()
                    .json()
                    .getValue("createdAt")

            assertEquals("2027-01-01T08:00:00.001Z", createdAt.jsonPrimitive.content)
        }
}
