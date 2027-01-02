package io.github.tbltgr.lowcalc.core.data

import androidx.sqlite.SQLiteException
import app.cash.turbine.test
import io.github.tbltgr.lowcalc.core.data.backup.RoomBackupRepository
import io.github.tbltgr.lowcalc.core.data.backup.resource
import io.github.tbltgr.lowcalc.core.data.backup.valid
import io.github.tbltgr.lowcalc.core.data.db.GoalEntity
import io.github.tbltgr.lowcalc.core.data.db.SchemaSlotEntity
import io.github.tbltgr.lowcalc.core.data.db.TargetColumns
import io.github.tbltgr.lowcalc.core.data.db.followedTargets
import io.github.tbltgr.lowcalc.core.domain.goal.EnergyRule
import io.github.tbltgr.lowcalc.core.domain.settings.ThemeMode
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

private const val SLOTS = "SELECT name, normalized_name, position, default_meal_id FROM schema_slot ORDER BY position"

/** The first setup. */
@RunWith(RobolectricTestRunner::class)
class RoomSetupRepositoryTest {
    @get:Rule
    internal val store = GoalStore()
    private val setup get() = store.setup

    @Test
    fun eachStarterGoalFollowedGivesItsTargets() =
        runTest {
            val targets =
                SETUP_GOALS.indices.map { followed ->
                    // Without a profile no goal is followed, and the setup can run again.
                    store.database.write("DELETE FROM profile")
                    setup.setUp(SETUP_BODY, SETUP_GOALS, followed, SETUP_SLOTS)
                    store.database.goalDao().followedTargets()
                }

            assertEquals(
                listOf(
                    TargetColumns("Sèche", EnergyRule.MAXIMUM, 2125, 130, 260, 65, 30, 5, 50),
                    TargetColumns("Maintien", EnergyRule.RANGE, 2450, 130, 340, 65, 34, 5, 50),
                    TargetColumns("Prise", EnergyRule.MINIMUM, 2700, 130, 405, 65, 38, 5, 50),
                ),
                targets,
            )
        }

    @Test
    fun theSetupStoresTheBodyDataTheGoalsAndTheSlotsInTheirOrder() =
        runTest {
            store.profile.setThemeMode(ThemeMode.DARK)
            val goals = listOf(setupGoal(" Maintien ", 0.0), setupGoal("Sèche", -0.13))

            setup.isDone.test {
                assertEquals(false, awaitItem())
                setup.setUp(SETUP_BODY, goals, 1, listOf(" Dîner ", "\uFEFFEn-cas"))
                assertEquals(true, awaitItem())
            }

            assertEquals(SETUP_BODY, store.profile.body.first())
            assertEquals(ThemeMode.DARK, store.profile.themeMode.first())
            assertEquals(
                listOf("Maintien", "Sèche"),
                store.goals
                    .goals()
                    .first()
                    .map { it.name },
            )
            assertEquals(store.ids()[1], store.goals.followedId.first())
            assertEquals(
                listOf(listOf("Dîner", "diner", "0", null), listOf("En-cas", "en-cas", "1", null)),
                store.database.rows(SLOTS),
            )
        }

    @Test
    fun whatIsNotValidIsRefusedAndNothingIsWritten() =
        runTest {
            val unnamed = SETUP_GOALS + setupGoal("\uFEFF ", 0.0)
            val tooLong = SETUP_GOALS + setupGoal("x".repeat(41), 0.0)
            val hard = listOf(setupGoal("Dure", -0.25, proteinPerKg = 2.3, fatPerKg = 1.5))

            store.assertRefused { setup.setUp(SETUP_BODY, unnamed, 0, SETUP_SLOTS) }
            store.assertRefused { setup.setUp(SETUP_BODY, tooLong, 0, SETUP_SLOTS) }
            store.assertRefused { setup.setUp(SETUP_BODY, SETUP_GOALS, -1, SETUP_SLOTS) }
            store.assertRefused { setup.setUp(SETUP_BODY, SETUP_GOALS, 3, SETUP_SLOTS) }
            store.assertRefused { setup.setUp(SETUP_BODY, emptyList(), 0, SETUP_SLOTS) }
            store.assertRefused { setup.setUp(SETUP_HEAVY_BODY, hard, 0, SETUP_SLOTS) }
            listOf(" ", "x".repeat(41), "  DINER").forEach { name ->
                store.assertRefused { setup.setUp(SETUP_BODY, SETUP_GOALS, 0, SETUP_SLOTS + name) }
            }
        }

    @Test
    fun aSecondSetupIsRefused() =
        runTest {
            store.setUp()

            store.assertRefused { setup.setUp(SETUP_BODY, SETUP_GOALS, 1, SETUP_SLOTS) }
        }

    @Test
    fun aFailureOnTheLastSlotLeavesNothing() =
        runTest {
            store.storeDay(0)
            store.refuse("INSERT ON schema_slot", "NEW.position = 2")
            val before = store.tables()

            val failure = runCatching { setup.setUp(SETUP_BODY, SETUP_GOALS, 0, SETUP_SLOTS) }.exceptionOrNull()

            assertTrue("$failure", failure is SQLiteException)
            assertEquals(before, store.tables())
        }

    @Test
    fun theGoalsAndSlotsThatARestoreLeftAreReplaced() =
        runTest {
            leaveAGoalAndSlots()

            setup.setUp(SETUP_BODY, SETUP_GOALS, 0, SETUP_SLOTS)

            assertEquals(
                listOf("Sèche", "Maintien", "Prise"),
                store.goals
                    .goals()
                    .first()
                    .map { it.name },
            )
            assertEquals(emptyList<Any>(), store.goals.archivedGoals().first())
            assertEquals(SETUP_SLOTS, store.database.rows(SLOTS).map { it[0] })
        }

    @Test
    fun theGoalsAndSlotsThatARestoreLeftStayWhenTheSetupFails() =
        runTest {
            leaveAGoalAndSlots()
            store.refuse("INSERT ON schema_slot", "NEW.position = 2")
            val before = store.tables()

            val failure = runCatching { setup.setUp(SETUP_BODY, SETUP_GOALS, 0, SETUP_SLOTS) }.exceptionOrNull()

            assertTrue("$failure", failure is SQLiteException)
            assertEquals(before, store.tables())
        }

    @Test
    fun theBodyDataOfARestoredVersionTwoFileDoNotMakeTheSetupDone() =
        runTest {
            store.setUp()
            val backups = RoomBackupRepository(store.database, TestClock(), "1.0.0")

            backups.restore(backups.valid(resource("v0.2.0-full.json")))

            assertNotNull(store.profile.body.first())
            assertEquals(false, setup.isDone.first())
        }

    // Days outlive a restore, and the goal followed from the setup on is theirs from today on.
    @Test
    fun theSetupReachesTheStoredDaysFromTodayOn() =
        runTest {
            listOf(-1L, 0L, 3L).forEach { store.storeDay(it) }
            val yesterday = store.dayRow(-1)
            val meals = store.meals()

            setup.setUp(SETUP_BODY, SETUP_GOALS, 1, SETUP_SLOTS)

            assertEquals(yesterday, store.dayRow(-1))
            assertEquals(listOf("Maintien", "Maintien"), listOf(0L, 3L).map { store.targets(it)?.goalName })
            assertEquals(meals, store.meals())
        }

    /** As after a restore: a goal and slots, one with the name of a new one, and no followed goal. */
    private suspend fun leaveAGoalAndSlots() {
        store.database.goalDao().insert(GoalEntity(0, "Ancien", 0, -0.15, 2.0, 1.0, archivedAt = 1))
        store.database.schemaDao().insert(SchemaSlotEntity(0, "dîner", "diner", 0, null))
        store.database.schemaDao().insert(SchemaSlotEntity(0, "Goûter", "gouter", 1, null))
    }
}
