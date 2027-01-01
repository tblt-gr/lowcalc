package io.github.tbltgr.lowcalc.core.data.importing

import androidx.room3.withWriteTransaction
import io.github.tbltgr.lowcalc.core.data.FoodStore
import io.github.tbltgr.lowcalc.core.data.HookedDriver
import io.github.tbltgr.lowcalc.core.data.draft
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

// A file with one connection, as in the app.
private const val FILE = "import.db"

private val DRAFTS = listOf(draft("Pain"), draft("Riz"), draft("Sel"))

/** As a restore does: all of the file or none of it, and never an error once it is added. */
@RunWith(RobolectricTestRunner::class)
class FoodImportCancellationTest {
    private val driver = HookedDriver()

    @get:Rule
    internal val store = FoodStore(driver, FILE)
    private val importer by lazy { RoomFoodImporter(store.database, store.clock) }

    @Test
    fun anImportCancelledBeforeItStartsAddsNothing() =
        runTest {
            val import =
                launch {
                    coroutineContext.cancel()
                    importer.import(DRAFTS)
                }
            import.join()

            assertTrue(import.isCancelled)
            assertEquals(emptyList<Any>(), store.rows())
        }

    @Test
    fun anImportCancelledWhileItWaitsForAnotherWriteAddsNothing() =
        runTest {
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
            val import =
                launch(start = CoroutineStart.UNDISPATCHED) {
                    importer.import(DRAFTS)
                    returned = true
                }
            import.cancel()
            release.complete(Unit)
            import.join()
            write.join()

            assertFalse(returned)
            assertEquals(emptyList<Any>(), store.rows())
        }

    @Test
    fun anImportThatHasStartedRunsToItsEndWhenCancelled() =
        runTest {
            // From the first write of the transaction to its commit.
            listOf("INTO `food`", "END TRANSACTION").forEach { at ->
                store.execute("DELETE FROM food")
                var import: Job? = null
                var started = false
                var reached = false
                var returned = false
                driver.onStep = { sql ->
                    // Room ends a transaction of its own after the delete above: not that one.
                    started = started || "INTO `food`" in sql
                    if (started && !reached && at in sql) {
                        reached = true
                        import?.cancel()
                    }
                }
                import =
                    launch(Dispatchers.IO) {
                        importer.import(DRAFTS)
                        returned = true
                    }
                import.join()
                driver.onStep = {}

                assertTrue(at, reached)
                assertTrue("$at: it threw", returned)
                assertEquals(at, DRAFTS.size, store.rows().size)
            }
        }
}
