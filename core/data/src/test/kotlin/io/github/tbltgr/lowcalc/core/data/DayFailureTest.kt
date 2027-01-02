package io.github.tbltgr.lowcalc.core.data

import io.github.tbltgr.lowcalc.core.domain.day.DayView
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Changes that fail, that meet, and rows written behind the back of the history. */
@RunWith(RobolectricTestRunner::class)
class DayFailureTest {
    private val driver = HookedDriver()

    @get:Rule
    internal val days = DayFixture(driver)

    private val repository get() = days.repository

    @Test
    fun aDayThatCannotBeStoredWholeIsNotStored() =
        runTest {
            days.setUp()
            // The day and two of its slots are written when the last one fails.
            failOn("INSERT ON day_slot WHEN NEW.name = '$DINNER'")

            val failures =
                listOf(
                    runCatching { repository.openToday() },
                    runCatching { repository.fill(DAY_YESTERDAY) },
                    runCatching { repository.addSlot(DAY_TOMORROW, "Goûter") },
                    runCatching { repository.clear(DAY_TOMORROW, BREAKFAST) },
                )

            failures.forEach { assertTrue("$it", it.isFailure) }
            assertEquals(listOf(emptyList<Any>(), emptyList<Any>(), emptyList<Any>()), days.tables())
            assertNull(repository.lastChange.value)
        }

    @Test
    fun aChangeThatFailsHalfWayLeavesTheDayAndTheChangeAsTheyWere() =
        runTest {
            days.setUp()
            repository.openToday()
            val change = days.cleared(DAY_TODAY, LUNCH)
            val rows = days.tables()
            // The slot is taken out when it cannot be written again.
            failOn("INSERT ON day_slot")

            assertTrue(runCatching { repository.clear(DAY_TODAY, BREAKFAST) }.isFailure)

            assertEquals(rows, days.tables())
            assertEquals(change, repository.lastChange.value)
        }

    @Test
    fun anUndoThatFailsHalfWayWritesNothingAndCanBeAskedAgain() =
        runTest {
            days.setUp()
            val change = days.cleared(DAY_TOMORROW, BREAKFAST)
            val rows = days.tables()
            listOf("INSERT ON day_item", "DELETE ON day").forEach { write ->
                failOn(write)

                assertTrue(write, runCatching { repository.undo(change) }.isFailure)

                assertEquals(write, rows, days.tables())
                assertEquals(write, change, repository.lastChange.value)
                days.database.write("DROP TRIGGER fail")
            }

            repository.undo(change)

            assertTrue(days.view(DAY_TOMORROW) is DayView.Preview)
            assertNull(repository.lastChange.value)
        }

    @Test
    fun aChangeCancelledAsItIsCommittedIsStillOffered() =
        runTest {
            days.setUp()
            repository.openToday()

            val job =
                launch(Dispatchers.Default, CoroutineStart.LAZY) {
                    val job = coroutineContext.job
                    driver.onStep = { sql -> if (sql.startsWith("END TRANSACTION")) job.cancel() }
                    repository.clear(DAY_TODAY, BREAKFAST)
                }
            job.join()
            driver.onStep = {}

            assertTrue(job.isCancelled)
            assertNull(days.meals(DAY_TODAY)[0].second)
            repository.undo(days.lastChange())
            assertEquals("Porridge", days.meals(DAY_TODAY)[0].second)
        }

    @Test
    fun changesMadeTogetherAreAllKnown() =
        runTest {
            days.setUp()

            listOf(BREAKFAST, LUNCH)
                .map { async(Dispatchers.Default) { days.cleared(DAY_TOMORROW, it) } }
                .awaitAll()
            assertEquals(listOf(null, null, null), days.stored(DAY_TOMORROW).slots.map { it.meal })
            val last = days.lastChange()
            listOf(last, last).map { async(Dispatchers.Default) { repository.undo(it) } }.awaitAll()

            assertEquals(1, days.stored(DAY_TOMORROW).slots.count { it.meal != null })
        }

    @Test
    fun anUndoOfADayThatIsGoneDoesNothing() =
        runTest {
            days.setUp()
            days.cleared(DAY_TOMORROW, BREAKFAST)
            repository.addSlot(DAY_TODAY, "Goûter")
            val removed = days.cleared(DAY_TODAY, "Goûter")
            days.database.write("DELETE FROM day")

            repository.undo(removed)

            assertEquals(listOf(emptyList<Any>(), emptyList<Any>(), emptyList<Any>()), days.tables())
            assertNull(repository.lastChange.value)
        }

    @Test
    fun anUndoLeavesASlotThatWasReplacedBehindIt() =
        runTest {
            days.setUp()
            val change = days.cleared(DAY_TOMORROW, BREAKFAST)
            days.database.write("UPDATE day_slot SET meal_name = 'Autre' WHERE name = '$BREAKFAST'")
            val rows = days.tables()

            repository.undo(change)

            assertEquals(rows, days.tables())
            assertNull(repository.lastChange.value)
        }

    @Test
    fun anUndoKeepsADayThatHoldsMoreThanWhatWasStoredForIt() =
        runTest {
            days.setUp()
            val change = days.cleared(DAY_TOMORROW, BREAKFAST)
            days.database.write("UPDATE day_slot SET meal_name = 'Autre' WHERE name = '$LUNCH'")

            repository.undo(change)

            assertEquals(listOf("Porridge", "Autre", null), days.meals(DAY_TOMORROW).map { it.second })
            assertTrue(days.view(DAY_TOMORROW) is DayView.Stored)
        }

    @Test
    fun anOldChangeDoesNotReachADayStoredAgain() =
        runTest {
            days.setUp()
            val change = days.cleared(DAY_YESTERDAY.plusDays(2), BREAKFAST)
            days.database.write("DELETE FROM day")
            days.today = DAY_TOMORROW.plusDays(1)
            repository.fill(DAY_TOMORROW)
            val rows = days.tables()

            repository.undo(change)

            assertEquals(rows, days.tables())
        }

    @Test
    fun aMealPutBackAfterItsFoodsAndItsSavedMealAreGoneHasNoLink() =
        runTest {
            days.setUp()
            repository.openToday()
            val change = days.cleared(DAY_TODAY, BREAKFAST)
            replaceTheFoodsAndMeals()

            repository.undo(change)

            val meal = days.stored(DAY_TODAY).slots[0].meal!!
            assertEquals("Porridge", meal.name)
            assertEquals(listOf("Flocons", "Lait"), meal.items.map { it.name })
            assertEquals(listOf(null, null), meal.items.map { it.foodId })
            assertNull(meal.savedMealId)
        }

    /** As a restored backup may do: other foods and meals take the ids, or none does. */
    private suspend fun replaceTheFoodsAndMeals() {
        days.database.write("DELETE FROM saved_meal")
        days.database.write("DELETE FROM food WHERE id = ${days.milk}")
        days.database.write("UPDATE food SET name = 'Son', created_at = created_at + 1")
        days.database.write(
            "INSERT INTO saved_meal (id, name, normalized_name, created_at, updated_at) " +
                "VALUES (${days.porridge}, 'Autre', 'autre', 1, 1)",
        )
    }

    private suspend fun failOn(write: String) =
        days.database.write("CREATE TRIGGER fail BEFORE $write BEGIN SELECT RAISE(ABORT, 'no'); END")
}
