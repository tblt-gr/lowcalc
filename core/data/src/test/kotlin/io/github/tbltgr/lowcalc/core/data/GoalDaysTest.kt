package io.github.tbltgr.lowcalc.core.data

import androidx.sqlite.SQLiteException
import io.github.tbltgr.lowcalc.core.data.db.TargetColumns
import io.github.tbltgr.lowcalc.core.domain.goal.EnergyRule
import io.github.tbltgr.lowcalc.core.domain.goal.GoalSetting
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

private val CUT = TargetColumns("Sèche", EnergyRule.MAXIMUM, 2125, 130, 260, 65, 30, 5, 50)
private val KEEP = TargetColumns("Maintien", EnergyRule.RANGE, 2450, 130, 340, 65, 34, 5, 50)

/** Which stored days each change of the goals and of the body data reaches. */
@RunWith(RobolectricTestRunner::class)
class GoalDaysTest {
    @get:Rule
    internal val store = GoalStore()

    @Test
    fun followingReachesTodayAndTheLaterDays() = assertReachesTodayAndLater(KEEP) { ids -> store.goals.follow(ids[1]) }

    @Test
    fun renamingTheFollowedGoalReachesTodayAndTheLaterDays() =
        assertReachesTodayAndLater(CUT.copy(goalName = "Coupe")) { ids -> store.goals.rename(ids[0], " Coupe ") }

    @Test
    fun adjustingTheFollowedGoalReachesTodayAndTheLaterDays() =
        assertReachesTodayAndLater(CUT.copy(energy = 2150, carbs = 265)) { ids ->
            store.goals.adjust(ids[0], GoalSetting.ADJUSTMENT, up = true)
        }

    @Test
    fun newBodyDataReachTodayAndTheLaterDays() =
        assertReachesTodayAndLater(CUT.copy(energy = 2450, carbs = 340, fiber = 34)) {
            store.profile.setBody(SETUP_BODY.copy(activity = 1.6))
        }

    @Test
    fun renamingOrAdjustingAnotherGoalTouchesNoDay() =
        runTest {
            val ids = store.setUp()
            listOf(-1L, 0L, 3L).forEach { store.storeDay(it) }
            val before = store.database.rows("SELECT * FROM day ORDER BY date")

            store.goals.rename(ids[1], "Stable")
            store.goals.adjust(ids[1], GoalSetting.PROTEIN, up = true)

            assertEquals(before, store.database.rows("SELECT * FROM day ORDER BY date"))
            assertEquals(0, store.today.reads)
        }

    @Test
    fun anAdjustPastABoundWritesNothing() =
        runTest {
            store.setUp()
            val id = store.goals.add(setupGoal("Gras", 0.0, fatPerKg = 1.5))
            store.goals.follow(id)
            store.storeDay(0)
            store.today.reads = 0
            val before = store.tables()

            store.goals.adjust(id, GoalSetting.FAT, up = true)

            assertEquals(before, store.tables())
            assertEquals(0, store.today.reads)
        }

    @Test
    fun aFollowedGoalThatCanNoLongerBeMetStaysFollowedWithNoCarbs() =
        runTest {
            store.setUp()
            val id = store.goals.add(setupGoal("Dure", -0.25, proteinPerKg = 2.3, fatPerKg = 1.5))
            store.goals.follow(id)
            store.storeDay(0)

            store.profile.setBody(SETUP_HEAVY_BODY)

            assertEquals(id, store.goals.followedId.first())
            assertEquals(0, store.targets(0)?.carbs)
            assertEquals("Dure", store.targets(0)?.goalName)
        }

    // Midnight passes, then the phone flies west and today is the day before again.
    @Test
    fun theDaysReachedAreThoseFromTheTodayOfTheWrite() =
        runTest {
            val ids = store.setUp()
            val first = store.today.date
            listOf(-1L, 0L, 1L).forEach { store.storeDay(it) }

            store.today.date = first.plusDays(1)
            store.goals.rename(ids[0], "Après minuit")
            store.today.date = first

            assertEquals(GOAL_STALE_TARGETS, store.targets(-1))
            assertEquals(GOAL_STALE_TARGETS, store.targets(0))
            assertEquals("Après minuit", store.targets(1)?.goalName)

            store.today.date = first.minusDays(1)
            store.goals.rename(ids[0], "À l’ouest")
            store.today.date = first

            assertEquals(List(3) { "À l’ouest" }, listOf(-1L, 0L, 1L).map { store.targets(it)?.goalName })
        }

    @Test
    fun todayIsReadOncePerWriteAndUnderItsLock() =
        runTest {
            val locked = mutableListOf<Boolean>()
            store.today.onRead = { locked += store.isLocked() }

            store.setup.setUp(SETUP_BODY, SETUP_GOALS, 0, SETUP_SLOTS)
            val ids = store.ids()
            store.goals.follow(ids[1])
            store.goals.rename(ids[1], "Stable")
            store.goals.adjust(ids[1], GoalSetting.PROTEIN, up = true)
            store.profile.setBody(SETUP_BODY)

            assertEquals(List(5) { true }, locked)
        }

    @Test
    fun aFailureWhileTheDaysAreWrittenLeavesTheGoalsAndTheBodyData() =
        runTest {
            val ids = store.setUp()
            listOf(0L, 3L).forEach { store.storeDay(it) }
            // The last day, so that another one is already written.
            store.refuse("UPDATE ON day", "OLD.date = '${store.today.date.plusDays(3)}'")
            val before = store.tables()
            val changes: List<suspend () -> Unit> =
                listOf(
                    { store.goals.follow(ids[1]) },
                    { store.goals.rename(ids[0], "Coupe") },
                    { store.goals.adjust(ids[0], GoalSetting.ADJUSTMENT, up = true) },
                    { store.profile.setBody(SETUP_BODY.copy(activity = 1.6)) },
                )

            changes.forEach { change ->
                val failure = runCatching { change() }.exceptionOrNull()

                assertTrue("$failure", failure is SQLiteException)
                assertEquals(before, store.tables())
            }
        }

    private fun assertReachesTodayAndLater(
        expected: TargetColumns,
        change: suspend (ids: List<Long>) -> Unit,
    ) = runTest {
        val ids = store.setUp()
        listOf(-1L, 0L, 3L).forEach { store.storeDay(it) }
        val yesterday = store.dayRow(-1)
        val meals = store.meals()

        change(ids)

        assertEquals(yesterday, store.dayRow(-1))
        assertEquals(expected, store.targets(0))
        assertEquals(expected, store.targets(3))
        assertEquals(meals, store.meals())
        assertEquals(1, store.today.reads)
    }
}
