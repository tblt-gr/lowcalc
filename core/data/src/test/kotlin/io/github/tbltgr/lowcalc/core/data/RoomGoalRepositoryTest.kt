package io.github.tbltgr.lowcalc.core.data

import androidx.room3.withWriteTransaction
import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import app.cash.turbine.turbineScope
import io.github.tbltgr.lowcalc.core.data.db.followedTargets
import io.github.tbltgr.lowcalc.core.domain.goal.Goal
import io.github.tbltgr.lowcalc.core.domain.goal.GoalSetting
import io.github.tbltgr.lowcalc.core.domain.settings.ThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The goals as they are stored. */
@RunWith(RobolectricTestRunner::class)
class RoomGoalRepositoryTest {
    @get:Rule
    internal val store = GoalStore()
    private val goals get() = store.goals

    @Test
    fun anAddedGoalGoesLastWithItsStoredName() =
        runTest {
            store.setUp()

            val id = goals.add(setupGoal(" \uFEFFReprise ", 0.05, proteinPerKg = 1.8, fatPerKg = 0.9))

            val added = goals.goals().first().last()
            assertEquals(Goal(id, "Reprise", setupGoal("", 0.05, 1.8, 0.9).settings, archivedAt = null), added)
            assertEquals(listOf("Sèche", "Maintien", "Prise", "Reprise"), names())
        }

    @Test
    fun aNameWithAProblemIsRefused() =
        runTest {
            val ids = store.setUp()

            listOf(" \uFEFF ", "x".repeat(41)).forEach { name ->
                store.assertRefused { goals.add(setupGoal(name, 0.0)) }
                store.assertRefused { goals.rename(ids[1], name) }
            }
        }

    @Test
    fun anUnknownGoalIsRefused() =
        runTest {
            store.setUp()
            store.storeDay(0)

            store.assertRefused { goals.rename(99, "Autre") }
            store.assertRefused { goals.adjust(99, GoalSetting.FAT, up = true) }
            store.assertRefused { goals.follow(99) }
            store.assertRefused { goals.archive(99) }
            store.assertRefused { goals.restore(99) }
        }

    @Test
    fun theFollowedGoalCannotBeArchived() =
        runTest {
            val ids = store.setUp()

            store.assertRefused { goals.archive(ids[0]) }
        }

    @Test
    fun anArchivedOrUnfeasibleGoalCannotBeFollowed() =
        runTest {
            val ids = store.setUp()
            goals.archive(ids[1])
            store.profile.setBody(SETUP_HEAVY_BODY)
            val hard = goals.add(setupGoal("Dure", -0.25, proteinPerKg = 2.3, fatPerKg = 1.5))
            store.storeDay(0)

            store.assertRefused { goals.follow(ids[1]) }
            store.assertRefused { goals.follow(hard) }
        }

    @Test
    fun noGoalCanBeFollowedWithoutBodyData() =
        runTest {
            val id = goals.add(setupGoal("Sèche", -0.13))

            store.assertRefused { goals.follow(id) }
        }

    // After a restore: no goal is followed, so no target is to be computed.
    @Test
    fun goalsChangeWithoutBodyDataWhileNoneIsFollowed() =
        runTest {
            val id = goals.add(setupGoal("Sèche", -0.13))

            goals.rename(id, "Coupe")
            goals.adjust(id, GoalSetting.ADJUSTMENT, up = false)

            val goal = goals.goals().first().single()
            assertEquals("Coupe" to -0.14, goal.name to goal.settings.adjustment)
            assertNull(goals.followedId.first())
        }

    @Test
    fun anArchivedGoalIsBackAtItsPlaceAndBothListsEmit() =
        runTest {
            val ids = store.setUp()

            turbineScope {
                val kept = goals.goals().testIn(backgroundScope)
                val archived = goals.archivedGoals().testIn(backgroundScope)
                assertEquals(listOf("Sèche", "Maintien", "Prise"), kept.names())
                assertEquals(emptyList<String>(), archived.names())

                goals.archive(ids[1])
                assertEquals(listOf("Sèche", "Prise"), kept.names())
                assertEquals(listOf("Maintien"), archived.names())

                goals.restore(ids[1])
                assertEquals(listOf("Sèche", "Maintien", "Prise"), kept.names())
                assertEquals(emptyList<String>(), archived.names())
            }
        }

    @Test
    fun anArchivedGoalKeepsItsPositionAndItsFirstArchiveTime() =
        runTest {
            val ids = store.setUp()

            goals.archive(ids[2])
            val archived = goals.archivedGoals().first().single()
            goals.archive(ids[2])
            goals.add(setupGoal("Reprise", 0.05))
            goals.restore(ids[2])

            assertEquals(FIRST_DAY, archived.archivedAt)
            assertEquals(listOf("Sèche", "Maintien", "Prise", "Reprise"), names())
        }

    @Test
    fun theFollowedTargetsReadInAWriteTransactionAreThoseItWrote() =
        runTest {
            val ids = store.setUp()

            val seen =
                store.database.withWriteTransaction {
                    goals.rename(ids[0], "Coupe")
                    store.profile.setBody(SETUP_BODY.copy(activity = 1.6))
                    store.database.goalDao().followedTargets()
                }

            assertEquals("Coupe" to 2450, seen?.goalName to seen?.energy)
        }

    @Test
    fun aThemeChangeEmitsNothingOfTheGoalsTheBodyDataOrTheSetup() =
        runTest {
            store.setUp()
            turbineScope {
                val flows =
                    listOf(
                        goals.goals(),
                        goals.archivedGoals(),
                        goals.followedId,
                        store.profile.body,
                        store.setup.isDone,
                    ).map { it.testIn(backgroundScope) }
                flows.forEach { it.awaitItem() }

                store.profile.themeMode.test {
                    assertEquals(ThemeMode.SYSTEM, awaitItem())
                    store.profile.setThemeMode(ThemeMode.DARK)
                    assertEquals(ThemeMode.DARK, awaitItem())
                }
                // In real time: each flow has read the row again by then.
                withContext(Dispatchers.Default) { delay(200) }

                flows.forEach { it.expectNoEvents() }
            }
        }

    @Test
    fun bodyDataOutOfBoundsDoNotUndoTheSetupAndOnlyNewOnesRepair() =
        runTest {
            val ids = store.setUp()
            store.storeDay(0)
            store.database.write("UPDATE profile SET weight_kg = 20.0")

            assertEquals(true, store.setup.isDone.first())
            assertEquals(GOAL_STALE_TARGETS, store.targets(0))
            store.assertRefused { goals.follow(ids[1]) }
            store.assertRefused { goals.rename(ids[0], "Coupe") }
            store.assertRefused { goals.rename(ids[1], "Stable") }
            store.assertRefused { goals.adjust(ids[0], GoalSetting.PROTEIN, up = true) }
            store.assertRefused { goals.adjust(ids[1], GoalSetting.PROTEIN, up = true) }

            store.profile.setBody(SETUP_BODY)

            assertEquals("Sèche" to 2125, store.targets(0)?.goalName to store.targets(0)?.energy)
        }

    private suspend fun names() = goals.goals().first().map { it.name }

    private suspend fun ReceiveTurbine<List<Goal>>.names() = awaitItem().map { it.name }
}
