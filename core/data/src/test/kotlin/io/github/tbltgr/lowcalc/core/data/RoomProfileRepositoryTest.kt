package io.github.tbltgr.lowcalc.core.data

import androidx.room3.Room
import androidx.room3.executeSQL
import androidx.room3.useWriterConnection
import androidx.sqlite.SQLiteException
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import app.cash.turbine.test
import io.github.tbltgr.lowcalc.core.data.db.LowCalcDatabase
import io.github.tbltgr.lowcalc.core.data.db.ProfileDao
import io.github.tbltgr.lowcalc.core.data.db.ProfileEntity
import io.github.tbltgr.lowcalc.core.domain.day.SystemToday
import io.github.tbltgr.lowcalc.core.domain.goal.BodyProfile
import io.github.tbltgr.lowcalc.core.domain.settings.ThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

private val BODY = BodyProfile(weightKg = 80.0, bodyFat = 0.20, targetBodyFat = 0.15, activity = 1.40)

private const val COMPLETE_ROW = "80.0, 0.2, 0.15, 1.4"

@RunWith(RobolectricTestRunner::class)
class RoomProfileRepositoryTest {
    private val database =
        Room
            .inMemoryDatabaseBuilder<LowCalcDatabase>(RuntimeEnvironment.getApplication())
            .setDriver(BundledSQLiteDriver())
            .build()
    private val repository = RoomProfileRepository(database, SystemToday)

    @After
    fun close() = database.close()

    @Test
    fun emptyDatabaseHasTheSystemThemeAndNoBody() =
        runTest {
            assertEquals(ThemeMode.SYSTEM, repository.themeMode.first())
            assertNull(repository.body.first())
        }

    @Test
    fun themeChangesAreEmitted() =
        runTest {
            repository.themeMode.test {
                assertEquals(ThemeMode.SYSTEM, awaitItem())
                repository.setThemeMode(ThemeMode.DARK)
                assertEquals(ThemeMode.DARK, awaitItem())
                repository.setThemeMode(ThemeMode.LIGHT)
                assertEquals(ThemeMode.LIGHT, awaitItem())
            }
        }

    @Test
    fun bodyChangesAreEmitted() =
        runTest {
            repository.body.test {
                assertNull(awaitItem())
                repository.setBody(BODY)
                assertEquals(BODY, awaitItem())
                repository.setBody(BODY.copy(weightKg = 78.5))
                assertEquals(BODY.copy(weightKg = 78.5), awaitItem())
            }
        }

    @Test
    fun aBodyWriteIsNotAThemeChange() =
        runTest {
            repository.themeMode.test {
                assertEquals(ThemeMode.SYSTEM, awaitItem())
                repository.setBody(BODY)
                assertEquals(BODY, repository.body.first())
                repository.setThemeMode(ThemeMode.DARK)
                assertEquals(ThemeMode.DARK, awaitItem())
            }
        }

    // Room notifies after any write of the row, and may group two of them: the rows are given here.
    @Test
    fun aThemeWriteIsNotABodyChange() =
        runTest {
            val row = ProfileEntity(1, BODY.weightKg, BODY.bodyFat, BODY.targetBodyFat, BODY.activity, "SYSTEM", null)
            val dao =
                object : ProfileDao by database.profileDao() {
                    override fun profile() = flowOf(row, row.copy(themeMode = "DARK"))
                }

            assertEquals(listOf(BODY), RoomProfileRepository(database, SystemToday, dao).body.toList())
        }

    @Test
    fun setBodyKeepsTheTheme() =
        runTest {
            repository.setThemeMode(ThemeMode.DARK)
            repository.setBody(BODY)

            assertEquals(ThemeMode.DARK, repository.themeMode.first())
            assertEquals(BODY, repository.body.first())
        }

    @Test
    fun setThemeModeKeepsTheBody() =
        runTest {
            repository.setBody(BODY)
            repository.setThemeMode(ThemeMode.LIGHT)

            assertEquals(BODY, repository.body.first())
            assertEquals(ThemeMode.LIGHT, repository.themeMode.first())
        }

    // Each writer reads back its own value: a write of the other one that carried a stale copy of it shows.
    @Test
    fun parallelWritesKeepTheLastValueOfBoth() =
        runTest {
            val themes = List(50) { ThemeMode.entries[it % ThemeMode.entries.size] }
            val bodies = List(50) { BODY.copy(weightKg = 60.0 + it) }

            withContext(Dispatchers.Default) {
                launch {
                    themes.forEach {
                        repository.setThemeMode(it)
                        assertEquals(it, repository.themeMode.first())
                    }
                }
                launch {
                    bodies.forEach {
                        repository.setBody(it)
                        assertEquals(it, repository.body.first())
                    }
                }
            }

            assertEquals(themes.last(), repository.themeMode.first())
            assertEquals(bodies.last(), repository.body.first())
        }

    @Test
    fun aFailedThemeWriteLeavesNoRow() = assertNothingWritten { repository.setThemeMode(ThemeMode.DARK) }

    @Test
    fun aFailedBodyWriteLeavesNoRow() = assertNothingWritten { repository.setBody(BODY) }

    @Test
    fun anUnknownThemeReadsAsSystem() =
        runTest {
            listOf("SEPIA", "dark", "").forEach {
                execute("INSERT OR REPLACE INTO profile (id, theme_mode) VALUES (1, '$it')")
                assertEquals(it, ThemeMode.SYSTEM, repository.themeMode.first())
            }
        }

    @Test
    fun aBodyWithAMissingValueReadsAsNull() =
        assertNoBody(
            "NULL, 0.2, 0.15, 1.4",
            "80.0, NULL, 0.15, 1.4",
            "80.0, 0.2, NULL, 1.4",
            "80.0, 0.2, 0.15, NULL",
        )

    @Test
    fun aBodyOutsideTheDomainBoundsReadsAsNull() =
        assertNoBody(
            "20.0, 0.2, 0.15, 1.4",
            "80.0, 0.9, 0.15, 1.4",
            "80.0, 0.2, 0.5, 1.4",
            "80.0, 0.2, 0.15, 2.0",
            "'heavy', 0.2, 0.15, 1.4",
        )

    @Test
    fun aCompleteRowReadsAsABody() =
        runTest {
            insertBody(COMPLETE_ROW)

            assertEquals(BODY, repository.body.first())
        }

    private fun assertNoBody(vararg rows: String) =
        runTest {
            rows.forEach {
                insertBody(it)
                assertNull(it, repository.body.first())
            }
        }

    private fun assertNothingWritten(write: suspend () -> Unit) =
        runTest {
            execute("CREATE TRIGGER refuse BEFORE UPDATE ON profile BEGIN SELECT RAISE(ABORT, 'refused'); END")

            val failure = runCatching { write() }.exceptionOrNull()

            assertTrue("$failure", failure is SQLiteException)
            assertEquals(0, countRows())
        }

    private suspend fun insertBody(values: String) =
        execute(
            "INSERT OR REPLACE INTO profile (id, weight_kg, body_fat, target_body_fat, activity) VALUES (1, $values)",
        )

    private suspend fun execute(sql: String) = database.useWriterConnection { it.executeSQL(sql) }

    private suspend fun countRows(): Long =
        database.useWriterConnection { connection ->
            connection.usePrepared("SELECT COUNT(*) FROM profile") {
                it.step()
                it.getLong(0)
            }
        }
}
