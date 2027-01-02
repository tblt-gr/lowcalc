package io.github.tbltgr.lowcalc.core.data

import io.github.tbltgr.lowcalc.core.domain.day.DayChange
import io.github.tbltgr.lowcalc.core.domain.day.DayUndo
import io.github.tbltgr.lowcalc.core.domain.day.DayView
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

private val SCHEMA_MEALS = listOf(BREAKFAST to "Porridge", LUNCH to "Soupe", DINNER to null)

/** What an undo puts back, and what it leaves. */
@RunWith(RobolectricTestRunner::class)
class DayUndoTest {
    @get:Rule
    internal val days = DayFixture()

    private val repository get() = days.repository

    @Test
    fun aClearedMealAndARemovedSlotAreNamedAsChanges() =
        runTest {
            days.setUp()

            val cleared = days.cleared(DAY_TOMORROW, "petit-dejeuner")
            assertChange(cleared, DayChange.CLEARED, BREAKFAST, "Porridge")

            repository.addSlot(DAY_TODAY, "Goûter")
            assertEquals("adding cannot be undone", cleared, repository.lastChange.value)
            val removed = days.cleared(DAY_TODAY, "gouter")

            assertEquals(DayChange.SLOT_REMOVED, removed.change)
            assertEquals("Goûter", removed.slot)
            assertNull(removed.mealName)
            assertEquals(setOf(DAY_TODAY), removed.dates)
        }

    @Test
    fun undoingPutsTheMealBackAsItWas() =
        runTest {
            days.setUp()
            repository.openToday()
            val opened = days.tables()
            // The copy does not follow its food, also once put back.
            days.store.repository.save(days.oats, draft("Avoine"))
            val change = days.cleared(DAY_TODAY, BREAKFAST)

            repository.undo(change)

            assertEquals(opened, days.tables())
            assertNull(repository.lastChange.value)
        }

    @Test
    fun aDayStoredByAClearGoesAwayWhenItIsUndone() =
        runTest {
            days.setUp()
            val change = days.cleared(DAY_TOMORROW, BREAKFAST)
            assertEquals(listOf(BREAKFAST to null) + SCHEMA_MEALS.drop(1), days.meals(DAY_TOMORROW))
            assertTrue(days.view(DAY_TOMORROW) is DayView.Stored)

            repository.undo(change)

            assertTrue(days.view(DAY_TOMORROW) is DayView.Preview)
            assertEquals(listOf(emptyList<Any>(), emptyList<Any>(), emptyList<Any>()), days.tables())
        }

    @Test
    fun ofTwoClearsUndoingOneLeavesTheOtherCleared() =
        runTest {
            days.setUp()
            repository.openToday()
            val first = days.cleared(DAY_TODAY, BREAKFAST)
            val second = days.cleared(DAY_TODAY, LUNCH)

            repository.undo(first)
            assertEquals(listOf(BREAKFAST to "Porridge", LUNCH to null, DINNER to null), days.meals(DAY_TODAY))
            assertEquals("an older undo leaves it", second, repository.lastChange.value)

            val third = days.cleared(DAY_TODAY, BREAKFAST)
            repository.undo(second)
            assertEquals(listOf(BREAKFAST to null, LUNCH to "Soupe", DINNER to null), days.meals(DAY_TODAY))
            repository.undo(third)
            assertEquals(SCHEMA_MEALS, days.meals(DAY_TODAY))
        }

    @Test
    fun aDayStoredByTwoClearsGoesAwayOnceBothAreUndoneInEitherOrder() =
        runTest {
            days.setUp()

            listOf(false, true).forEach { reversed ->
                val changes = listOf(days.cleared(DAY_TOMORROW, BREAKFAST), days.cleared(DAY_TOMORROW, LUNCH))
                val order = if (reversed) changes.reversed() else changes

                repository.undo(order[0])
                assertTrue("reversed: $reversed", days.view(DAY_TOMORROW) is DayView.Stored)
                repository.undo(order[1])
                assertTrue("reversed: $reversed", days.view(DAY_TOMORROW) is DayView.Preview)
            }
        }

    @Test
    fun aDayOpenedAsTodayIsKeptWhetherOpeningStoredItOrNot() =
        runTest {
            days.setUp()
            val changes = listOf(days.cleared(DAY_TOMORROW, BREAKFAST), days.cleared(DAY_TOMORROW, LUNCH))

            days.today = DAY_TOMORROW
            repository.openToday()
            days.today = DAY_TODAY
            changes.forEach { repository.undo(it) }

            assertEquals(SCHEMA_MEALS, days.meals(DAY_TOMORROW))
            assertTrue(days.view(DAY_TOMORROW) is DayView.Stored)

            repository.openToday()
            repository.undo(days.cleared(DAY_TODAY, BREAKFAST))
            assertTrue(days.view(DAY_TODAY) is DayView.Stored)
        }

    @Test
    fun aDayIsKeptOnceASlotIsAddedOrAMealEdited() =
        runTest {
            days.setUp()
            val added = days.cleared(DAY_TOMORROW, BREAKFAST)
            repository.addSlot(DAY_TOMORROW, "Goûter")
            repository.undo(added)

            val later = DAY_TOMORROW.plusDays(1)
            val edited = days.cleared(later, BREAKFAST)
            // What the planner tells of a meal edited.
            days.history.keep(later, LUNCH)
            repository.undo(edited)

            assertEquals(SCHEMA_MEALS + ("Goûter" to null), days.meals(DAY_TOMORROW))
            assertTrue(days.view(DAY_TOMORROW) is DayView.Stored)
            assertEquals(SCHEMA_MEALS, days.meals(later))
            assertTrue(days.view(later) is DayView.Stored)
        }

    @Test
    fun aDayStoredByFillingIsKept() =
        runTest {
            days.setUp()
            repository.fill(DAY_YESTERDAY)
            val change = days.place(BREAKFAST, days.porridge, DAY_YESTERDAY)

            repository.undo(change)

            assertEquals(listOf(BREAKFAST to null, LUNCH to null, DINNER to null), days.meals(DAY_YESTERDAY))
        }

    @Test
    fun aNewerMealOnTheSlotStopsAnOlderUndoUntilItIsUndone() =
        runTest {
            days.setUp()
            repository.openToday()
            val cleared = days.cleared(DAY_TODAY, BREAKFAST)
            val placed = days.place(BREAKFAST, days.soup, DAY_TODAY)
            val rows = days.tables()

            repository.undo(cleared)
            assertEquals(rows, days.tables())
            assertEquals(placed, repository.lastChange.value)

            repository.undo(placed)
            assertEquals(null, days.meals(DAY_TODAY)[0].second)
            repository.undo(cleared)
            assertEquals(SCHEMA_MEALS, days.meals(DAY_TODAY))
        }

    @Test
    fun theSameMealPlacedAgainIsANewerChange() =
        runTest {
            days.setUp()
            repository.openToday()
            val first = days.place(DINNER, days.soup, DAY_TODAY)
            val second = days.place(DINNER, days.soup, DAY_TODAY)
            assertNotEquals(first, second)

            repository.undo(first)
            assertEquals("Soupe", days.meals(DAY_TODAY)[2].second)
            repository.undo(second)
            assertEquals("Soupe", days.meals(DAY_TODAY)[2].second)
            repository.undo(first)
            assertNull(days.meals(DAY_TODAY)[2].second)
        }

    @Test
    fun aClearStopsTheUndoOfThePlacingBeforeIt() =
        runTest {
            days.setUp()
            val placed = days.place(DINNER, days.soup, DAY_TOMORROW)
            val cleared = days.cleared(DAY_TOMORROW, DINNER)

            repository.undo(placed)
            assertNull(days.meals(DAY_TOMORROW)[2].second)
            assertTrue(days.view(DAY_TOMORROW) is DayView.Stored)
            repository.undo(cleared)
            repository.undo(placed)
            assertTrue(days.view(DAY_TOMORROW) is DayView.Preview)
        }

    @Test
    fun aChangeOnTwoDaysIsUndoneOnEachWhereItIsStillTheLast() =
        runTest {
            days.setUp()
            repository.openToday()
            val placed = days.place(BREAKFAST, days.soup, DAY_TODAY, DAY_TOMORROW)
            val cleared = days.cleared(DAY_TOMORROW, BREAKFAST)

            repository.undo(placed)
            assertEquals("Porridge", days.meals(DAY_TODAY)[0].second)
            assertNull(days.meals(DAY_TOMORROW)[0].second)

            val newer = days.place(BREAKFAST, days.soup, DAY_TODAY)
            repository.undo(cleared)
            repository.undo(placed)
            assertEquals("done on today already", "Soupe", days.meals(DAY_TODAY)[0].second)
            assertTrue(days.view(DAY_TOMORROW) is DayView.Preview)
            repository.undo(newer)
            assertEquals("Porridge", days.meals(DAY_TODAY)[0].second)
        }

    @Test
    fun undoingLeavesTheTargetsAsTheyAre() =
        runTest {
            days.setUp()
            repository.openToday()
            val today = days.cleared(DAY_TODAY, BREAKFAST)
            val tomorrow = days.cleared(DAY_TOMORROW, BREAKFAST)
            days.database.write("UPDATE day SET energy = 1900, goal_name = 'Coupe'")

            repository.undo(today)
            repository.undo(tomorrow)

            assertEquals(1900, days.stored(DAY_TODAY).targets.energyKcal)
            assertEquals("Coupe", days.stored(DAY_TODAY).targets.goalName)
            assertTrue("an update does not keep the day", days.view(DAY_TOMORROW) is DayView.Preview)
        }

    @Test
    fun undoingTwiceOrAfterForgettingDoesNoHarm() =
        runTest {
            days.setUp()
            repository.openToday()
            val change = days.cleared(DAY_TODAY, BREAKFAST)
            repository.forget(change)
            assertNull(repository.lastChange.value)
            assertNull("the day is left", days.meals(DAY_TODAY)[0].second)

            repository.undo(change)
            val back = days.tables()
            repository.undo(change)

            assertEquals(back, days.tables())
            assertEquals(SCHEMA_MEALS, days.meals(DAY_TODAY))
        }

    @Test
    fun forgettingAnOlderChangeLeavesTheLastOne() =
        runTest {
            days.setUp()
            val first = days.cleared(DAY_TOMORROW, BREAKFAST)
            val second = days.cleared(DAY_TOMORROW, LUNCH)

            repository.forget(first)

            assertEquals(second, repository.lastChange.value)
        }

    private fun assertChange(
        undo: DayUndo,
        change: DayChange,
        slot: String,
        meal: String,
    ) {
        assertEquals(change, undo.change)
        assertEquals(slot, undo.slot)
        assertEquals(meal, undo.mealName)
        assertEquals(setOf(DAY_TOMORROW), undo.dates)
    }
}
