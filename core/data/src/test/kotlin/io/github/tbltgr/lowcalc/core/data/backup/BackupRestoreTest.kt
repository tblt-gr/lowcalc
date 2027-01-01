package io.github.tbltgr.lowcalc.core.data.backup

import androidx.room3.withWriteTransaction
import app.cash.turbine.test
import io.github.tbltgr.lowcalc.core.data.FoodStore
import io.github.tbltgr.lowcalc.core.data.HookedDriver
import io.github.tbltgr.lowcalc.core.data.draft
import io.github.tbltgr.lowcalc.core.domain.backup.Backup
import io.github.tbltgr.lowcalc.core.domain.backup.BackupSummary
import io.github.tbltgr.lowcalc.core.domain.food.SaveFoodResult
import io.github.tbltgr.lowcalc.core.domain.goal.BodyProfile
import io.github.tbltgr.lowcalc.core.domain.nutrition.FoodBase
import io.github.tbltgr.lowcalc.core.domain.settings.ThemeMode
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.io.File

private const val FILE = "restore.db"

/** Replaces other data by the frozen full file, and fails on the way. */
@RunWith(RobolectricTestRunner::class)
class BackupRestoreTest {
    private val driver = HookedDriver()

    @get:Rule
    internal val store = FoodStore(driver, FILE)

    /** Data whose ids are those of the file. */
    private suspend fun otherData() {
        store.profile.setThemeMode(ThemeMode.LIGHT)
        store.profile.setBody(BodyProfile(60.0, 0.3, 0.25, 1.6))
        val foods = (1..12).map { store.create(draft("Autre $it", "9" + "$it".padStart(11, '0'))) }
        store.createMeal("Autre repas", foods.first(), foods.last())
    }

    private suspend fun full(): Backup = store.backups.valid(resource("v0.2.0-full.json"))

    @Test
    fun aRestoreLeavesNothingOfTheDataBefore() =
        runTest {
            otherData()

            store.backups.restore(full())

            assertEquals(ThemeMode.DARK, store.profile.themeMode.first())
            assertEquals(10, store.rows("id").size)
            assertEquals(0, store.rows("id").count { it.single() == "4" || it.single() == "7" })
            assertEquals(listOf("1", "4"), store.rows("id", "saved_meal").map { it.single() })
            assertEquals(7, store.rows("id", "saved_meal_item").size)

            store.backups.restore(store.backups.valid(resource("v0.2.0-empty.json")))

            assertEquals(null, store.profile.body.first())
            assertEquals(emptyList<Any>(), store.rows())
            assertEquals(emptyList<Any>() to emptyList<Any>(), store.mealRows())
        }

    @Test
    fun anOpenScreenSeesTheRestoredData() =
        runTest {
            otherData()
            val backup = full()

            store.repository.foods("flocons").test {
                assertEquals(emptyList<Any>(), awaitItem())
                store.backups.restore(backup)
                assertEquals(listOf(1L), awaitItem().map { it.id })
            }
            store.profile.themeMode.test { assertEquals(ThemeMode.DARK, awaitItem()) }
        }

    @Test
    fun aRestoreThatFailsHalfWayLeavesEveryRow() =
        runTest {
            otherData()
            val backup = full()
            val before = store.everything()
            // Each table in turn: what was deleted and inserted before it must come back.
            listOf("food", "saved_meal", "saved_meal_item", "profile").forEach { table ->
                store.execute(
                    "CREATE TRIGGER refuse BEFORE INSERT ON $table BEGIN SELECT RAISE(ABORT, 'refused'); END",
                )

                val failure = runCatching { store.backups.restore(backup) }.exceptionOrNull()

                assertTrue("$table $failure", failure?.message.orEmpty().contains("refused"))
                assertEquals(table, before, store.everything())
                store.execute("DROP TRIGGER refuse")
            }
        }

    @Test
    fun aRestoreCancelledBeforeItStartsLeavesEveryRow() =
        runTest {
            otherData()
            val backup = full()
            val before = store.everything()

            val restore =
                launch {
                    coroutineContext.cancel()
                    store.backups.restore(backup)
                }
            restore.join()

            assertTrue(restore.isCancelled)
            assertEquals(before, store.everything())
        }

    @Test
    fun aRestoreCancelledWhileItWaitsForAnotherWriteLeavesEveryRow() =
        runTest {
            otherData()
            val backup = full()
            val before = store.everything()
            val holding = CompletableDeferred<Unit>()
            val release = CompletableDeferred<Unit>()
            val write =
                launch(Dispatchers.IO) {
                    store.database.withWriteTransaction {
                        holding.complete(Unit)
                        release.await()
                    }
                }
            holding.await()
            var returned = false

            // Undispatched, so that it is waiting for the database when it is cancelled.
            val restore =
                launch(start = CoroutineStart.UNDISPATCHED) {
                    store.backups.restore(backup)
                    returned = true
                }
            restore.cancel()
            release.complete(Unit)
            restore.join()
            write.join()

            assertFalse(returned)
            assertEquals(before, store.everything())
        }

    // Thrown with the data replaced, a cancellation would say the opposite of what happened.
    @Test
    fun aRestoreThatHasStartedRunsToItsEndWhenCancelled() =
        runTest {
            val backup = full()
            store.backups.restore(backup)
            val after = store.everything()
            val empty = store.backups.valid(resource("v0.2.0-empty.json"))
            // From the first write of the transaction to its commit.
            listOf("DELETE FROM saved_meal", "DELETE FROM food", "INTO `profile`", "END TRANSACTION").forEach { at ->
                store.backups.restore(empty)
                var restore: Job? = null
                var started = false
                var reached = false
                var returned = false
                driver.onStep = { sql ->
                    // Room ends a transaction of its own after the restore before: not that one.
                    started = started || "DELETE FROM saved_meal" in sql
                    if (started && !reached && at in sql) {
                        reached = true
                        restore?.cancel()
                    }
                }
                restore =
                    launch(Dispatchers.IO) {
                        store.backups.restore(backup)
                        returned = true
                    }
                restore.join()
                driver.onStep = {}

                assertTrue(at, reached)
                assertTrue("$at: it threw", returned)
                assertEquals(at, after, store.everything())
            }
        }

    @Test
    fun aProcessKilledBeforeTheCommitLeavesEveryRow() =
        runTest {
            otherData()
            val backup = full()
            val before = store.everything()
            val path = RuntimeEnvironment.getApplication().getDatabasePath(FILE).path
            val dead = "$path.dead"
            // So that pages reach the disk before the commit, as those of a large restore do.
            store.execute("PRAGMA cache_size = 1")
            val logBefore = File("$path-wal").length()
            var logAtDeath = 0L
            driver.onStep = { sql ->
                // The last statement: what is on disk now is what a killed process leaves.
                if ("INTO `profile`" in sql) {
                    logAtDeath = File("$path-wal").length()
                    File(path).copyTo(File(dead), overwrite = true)
                    File("$path-wal").copyTo(File("$dead-wal"), overwrite = true)
                }
            }

            store.backups.restore(backup)
            driver.onStep = {}

            assertTrue("$logBefore $logAtDeath", logAtDeath > logBefore)
            val reopened = FoodStore(file = "$FILE.dead")
            reopened.open()
            assertEquals(before, reopened.everything())
            reopened.close()
        }

    @Test
    fun aFoodOfARestoredMealKeepsItsBase() =
        runTest {
            store.backups.restore(full())

            assertTrue(store.repository.isBaseLocked(1))
            val refused = store.repository.save(1, draft("Flocons", base = FoodBase.PIECE))
            assertEquals(SaveFoodResult.BaseLocked, refused)
        }

    @Test
    fun aBackupThatWasNotReadIsRefused() =
        runTest {
            otherData()
            val before = store.everything()
            val foreign =
                object : Backup {
                    override val summary = BackupSummary(store.clock.now, 0, 0)
                }

            val failure = runCatching { store.backups.restore(foreign) }.exceptionOrNull()

            assertTrue("$failure", failure is IllegalArgumentException)
            assertEquals(before, store.everything())
        }
}
