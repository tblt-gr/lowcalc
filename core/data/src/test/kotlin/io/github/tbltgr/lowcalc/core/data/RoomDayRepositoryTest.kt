package io.github.tbltgr.lowcalc.core.data

import io.github.tbltgr.lowcalc.core.data.di.DayModule
import io.github.tbltgr.lowcalc.core.domain.day.Day
import io.github.tbltgr.lowcalc.core.domain.day.DaySlot
import io.github.tbltgr.lowcalc.core.domain.day.DayView
import io.github.tbltgr.lowcalc.core.domain.schema.SlotNameProblem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate

private val NOTHING_STORED = listOf(emptyList<Any>(), emptyList<Any>(), emptyList<Any>())

/** Reading the days and storing them. */
@RunWith(RobolectricTestRunner::class)
class RoomDayRepositoryTest {
    @get:Rule
    internal val days = DayFixture()

    private val repository get() = days.repository

    @Test
    fun readingADayWritesNothing() =
        runTest {
            days.setUp()

            repeat(2) {
                assertEquals(DayView.Untracked(DAY_YESTERDAY), days.view(DAY_YESTERDAY))
                listOf(DAY_TODAY, DAY_TOMORROW).forEach {
                    assertEquals(DayView.Preview(newDay(it)), days.view(it))
                }
            }

            assertEquals(NOTHING_STORED, days.tables())
        }

    @Test
    fun withoutAGoalThereIsNothingToShowAndOpeningTodayDoesNothing() =
        runTest {
            days.setUp()
            days.database.write("UPDATE profile SET followed_goal_id = NULL")

            assertEquals(DayView.NoGoal, days.view(DAY_TODAY))
            assertEquals(DayView.NoGoal, days.view(DAY_TOMORROW))
            assertEquals(DayView.Untracked(DAY_YESTERDAY), days.view(DAY_YESTERDAY))
            repository.openToday()

            assertEquals(NOTHING_STORED, days.tables())
        }

    @Test
    fun withoutAGoalNoChangeCanStoreADay() =
        runTest {
            days.setUp()
            days.database.write("UPDATE profile SET followed_goal_id = NULL")

            val refusals =
                listOf(
                    runCatching { repository.fill(DAY_YESTERDAY) },
                    runCatching { repository.addSlot(DAY_TOMORROW, "Goûter") },
                    runCatching { repository.clear(DAY_TOMORROW, BREAKFAST) },
                )
            // Nothing to take away, so nothing to store.
            repository.clear(DAY_TOMORROW, DINNER)

            refusals.forEach { assertTrue("$it", it.exceptionOrNull() is IllegalStateException) }
            assertEquals(NOTHING_STORED, days.tables())
            assertEquals(null, repository.lastChange.value)
        }

    @Test
    fun openTodayTwiceTogetherStoresOneDayWithTheSchemaAndItsMeals() =
        runTest {
            days.setUp()

            List(2) { async(Dispatchers.Default) { repository.openToday() } }.awaitAll()

            assertEquals(newDay(DAY_TODAY), days.stored(DAY_TODAY))
            assertEquals(listOf(listOf("1")), days.database.rows("SELECT COUNT(*) FROM day"))
            assertEquals(listOf(listOf("3")), days.database.rows("SELECT COUNT(*) FROM day_slot"))
        }

    @Test
    fun aStoredDayKeepsWhatIsUnknownUnknownAndInItsOrder() =
        runTest {
            days.setUp()

            repository.openToday()

            assertEquals(
                listOf(
                    listOf(BREAKFAST, "0", "Flocons", "100.0", "G100", "0.0", null, null, null),
                    listOf(BREAKFAST, "1", "Lait", "100.0", "G100", null, null, null, null),
                    listOf(LUNCH, "0", "Lait", "100.0", "G100", null, null, null, null),
                ),
                days.database.rows(
                    "SELECT s.name, i.position, i.name, quantity, base, fiber, salt, sugar, free_sugar " +
                        "FROM day_item i JOIN day_slot s ON s.id = i.slot_id ORDER BY s.position, i.position",
                ),
            )
        }

    @Test
    fun aPastDayIsFilledWithEverySlotEmptyAndTheTargetsOfTheGoalFollowedNow() =
        runTest {
            days.setUp()
            val past = LocalDate.of(2026, 12, 1)

            repository.fill(past)

            val empty = listOf(BREAKFAST, LUNCH, DINNER).map { DaySlot(it, added = false, meal = null) }
            assertEquals(Day(past, DAY_TARGETS, empty), days.stored(past))
            val filled = days.tables()
            days.database.write("UPDATE goal SET name = 'Coupe'")
            repository.fill(past)
            assertEquals("a second fill", filled, days.tables())
        }

    @Test
    fun todayAndALaterDayCannotBeFilled() =
        runTest {
            days.setUp()

            listOf(DAY_TODAY, DAY_TOMORROW).forEach { date ->
                val refused = runCatching { repository.fill(date) }.exceptionOrNull()
                assertTrue("$refused", refused is IllegalArgumentException)
            }

            assertEquals(NOTHING_STORED, days.tables())
        }

    @Test
    fun anAddedSlotGoesLastAndStoresTheDayWithItsDefaultMeals() =
        runTest {
            days.setUp()

            assertEquals(null, repository.addSlot(DAY_TOMORROW, "  Goûter "))
            assertEquals(null, repository.addSlot(DAY_YESTERDAY, "Goûter"))

            val added = DaySlot("Goûter", added = true, meal = null)
            assertEquals(newDay(DAY_TOMORROW).slots + added, days.stored(DAY_TOMORROW).slots)
            assertEquals(
                listOf(BREAKFAST to null, LUNCH to null, DINNER to null, "Goûter" to null),
                days.meals(DAY_YESTERDAY),
            )
            assertEquals(null, repository.lastChange.value)
        }

    @Test
    fun aNameThatCannotNameASlotIsRefusedAndStoresNothing() =
        runTest {
            days.setUp()
            val refused =
                mapOf(
                    "  diner " to SlotNameProblem.TAKEN,
                    "DÉJEUNER" to SlotNameProblem.TAKEN,
                    "petit-dejeuner" to SlotNameProblem.TAKEN,
                    "   " to SlotNameProblem.BLANK,
                    "a".repeat(41) to SlotNameProblem.TOO_LONG,
                )

            refused.forEach { (name, problem) ->
                assertEquals(name, problem, repository.addSlot(DAY_TOMORROW, name))
            }
            assertEquals(NOTHING_STORED, days.tables())

            repository.openToday()
            val opened = days.tables()
            refused.forEach { (name, problem) ->
                assertEquals(name, problem, repository.addSlot(DAY_TODAY, name))
            }
            assertEquals(opened, days.tables())
        }

    @Test
    fun clearTakesTheMealAwayAndKeepsTheSlot() =
        runTest {
            days.setUp()
            repository.openToday()
            repository.addSlot(DAY_TODAY, "Goûter")
            days.place("Goûter", days.soup, DAY_TODAY)

            repository.clear(DAY_TODAY, "  dejeuner ")
            repository.clear(DAY_TODAY, "Goûter")

            assertEquals(
                listOf(BREAKFAST to "Porridge", LUNCH to null, DINNER to null, "Goûter" to null),
                days.meals(DAY_TODAY),
            )
        }

    @Test
    fun clearRemovesAnAddedSlotThatIsEmpty() =
        runTest {
            days.setUp()
            repository.addSlot(DAY_TODAY, "Goûter")

            repository.clear(DAY_TODAY, "gouter")

            assertEquals(listOf(BREAKFAST, LUNCH, DINNER), days.meals(DAY_TODAY).map { it.first })
        }

    @Test
    fun clearDoesNothingWhereThereIsNothingToTakeAway() =
        runTest {
            days.setUp()

            repository.clear(DAY_TOMORROW, DINNER)
            repository.clear(DAY_TOMORROW, "Goûter")
            repository.clear(DAY_YESTERDAY, BREAKFAST)

            assertEquals(NOTHING_STORED, days.tables())
            assertEquals(null, repository.lastChange.value)

            repository.openToday()
            val change = days.cleared(DAY_TODAY, BREAKFAST)
            val cleared = days.tables()
            repository.clear(DAY_TODAY, BREAKFAST)
            repository.clear(DAY_TODAY, DINNER)
            repository.clear(DAY_TODAY, "Goûter")

            assertEquals(cleared, days.tables())
            assertEquals(change, repository.lastChange.value)
        }

    @Test
    fun aClearAcrossMidnightStillOnlyTakesTheMealAway() =
        runTest {
            days.setUp()
            // Today when the call starts, yesterday's tomorrow right after.
            var reads = 0
            val atMidnight =
                DayModule.dayRepository(days.database, days.store.meals, days.history) {
                    if (reads++ == 0) DAY_TODAY else DAY_TOMORROW
                }

            atMidnight.clear(DAY_TODAY, BREAKFAST)

            assertEquals(listOf(BREAKFAST to null, LUNCH to "Soupe", DINNER to null), days.meals(DAY_TODAY))
        }

    @Test
    fun whenTodayMovesOverTheYearAndBackEachDateIsReadByItsOwnRule() =
        runTest {
            days.setUp()
            val last = LocalDate.of(2027, 12, 31)
            val first = LocalDate.of(2028, 1, 1)
            days.today = last
            repository.openToday()
            assertEquals(DayView.Preview(newDay(first)), days.view(first))

            days.today = first
            assertEquals(newDay(last), days.stored(last))
            assertEquals(DayView.Untracked(last.minusDays(1)), days.view(last.minusDays(1)))
            repository.openToday()
            assertEquals(newDay(first), days.stored(first))
            repository.fill(last.minusDays(1))
            val rows = days.tables()

            days.today = last
            assertEquals(newDay(last), days.stored(last))
            assertEquals(newDay(first), days.stored(first))
            assertEquals(DayView.Preview(newDay(first.plusDays(1))), days.view(first.plusDays(1)))
            assertEquals(listOf(null, null, null), days.stored(last.minusDays(1)).slots.map { it.meal })
            assertTrue(runCatching { repository.fill(first.plusDays(1)) }.isFailure)
            repository.openToday()
            assertEquals(rows, days.tables())
        }

    private suspend fun newDay(date: LocalDate) =
        Day(
            date,
            DAY_TARGETS,
            listOf(
                DaySlot(BREAKFAST, added = false, meal = days.meal(days.porridge)),
                DaySlot(LUNCH, added = false, meal = days.meal(days.soup)),
                DaySlot(DINNER, added = false, meal = null),
            ),
        )
}
