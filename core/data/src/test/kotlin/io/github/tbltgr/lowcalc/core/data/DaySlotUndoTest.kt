package io.github.tbltgr.lowcalc.core.data

import io.github.tbltgr.lowcalc.core.domain.day.DayView
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Slots that an undo puts back or takes away. */
@RunWith(RobolectricTestRunner::class)
class DaySlotUndoTest {
    @get:Rule
    internal val days = DayFixture()

    private val repository get() = days.repository

    @Test
    fun aSlotThatAChangeCreatedGoesAwayWithIt() =
        runTest {
            days.setUp()
            repository.openToday()
            val opened = days.tables()
            val change = days.place("Goûter", days.soup, DAY_TODAY, DAY_TOMORROW)
            assertEquals("Goûter" to "Soupe", days.meals(DAY_TOMORROW).last())

            repository.undo(change)

            assertEquals(opened, days.tables())
            assertTrue(days.view(DAY_TOMORROW) is DayView.Preview)
        }

    @Test
    fun aRemovedSlotComesBackAtItsPlaceBeforeThoseAddedSince() =
        runTest {
            days.setUp()
            listOf("B", "C").forEach { repository.addSlot(DAY_TODAY, it) }
            val b = days.cleared(DAY_TODAY, "B")
            val c = days.cleared(DAY_TODAY, "C")
            listOf("D", "E").forEach { repository.addSlot(DAY_TODAY, it) }

            repository.undo(c)
            assertEquals(listOf("C", "D", "E"), added())
            repository.undo(b)
            assertEquals(listOf("B", "C", "D", "E"), added())
        }

    @Test
    fun theLastSlotRemovedComesBackBeforeTheOneAddedAfterIt() =
        runTest {
            days.setUp()
            repository.addSlot(DAY_TODAY, "B")
            val removed = days.cleared(DAY_TODAY, "B")
            repository.addSlot(DAY_TODAY, "C")

            repository.undo(removed)

            assertEquals(listOf("B", "C"), added())
        }

    @Test
    fun aRemovedSlotComesBackAfterAPlacingAddedASlot() =
        runTest {
            days.setUp()
            repository.addSlot(DAY_TODAY, "B")
            val removed = days.cleared(DAY_TODAY, "B")
            days.place("C", days.soup, DAY_TODAY)

            repository.undo(removed)

            assertEquals(listOf("B", "C"), added())
        }

    @Test
    fun aRemovedSlotStaysAwayOnceOneOfItsNameWasAdded() =
        runTest {
            days.setUp()
            repository.addSlot(DAY_TODAY, "Goûter")
            val removed = days.cleared(DAY_TODAY, "Goûter")
            repository.addSlot(DAY_TODAY, "gouter")
            val again = days.cleared(DAY_TODAY, "gouter")
            repository.undo(again)

            repository.undo(removed)

            assertEquals(listOf("gouter"), added())
        }

    private suspend fun added() =
        days
            .stored(DAY_TODAY)
            .slots
            .filter { it.added }
            .map { it.name }
}
