package io.github.tbltgr.lowcalc.core.data

import app.cash.turbine.test
import io.github.tbltgr.lowcalc.core.data.db.GoalEntity
import io.github.tbltgr.lowcalc.core.data.db.TargetColumns
import io.github.tbltgr.lowcalc.core.data.db.followedTargets
import io.github.tbltgr.lowcalc.core.data.db.followedTargetsChanges
import io.github.tbltgr.lowcalc.core.data.di.DataModule
import io.github.tbltgr.lowcalc.core.domain.goal.BodyProfile
import io.github.tbltgr.lowcalc.core.domain.goal.EnergyRule
import io.github.tbltgr.lowcalc.core.domain.settings.ThemeMode
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

// The reference data set of docs/calculations.md.
private val BODY = BodyProfile(weightKg = 80.0, bodyFat = 0.2, targetBodyFat = 0.15, activity = 1.4)

private val CUT = TargetColumns("Sèche", EnergyRule.MAXIMUM, 2075, 130, 245, 65, 29, 5, 50)
private val KEEP = TargetColumns("Maintien", EnergyRule.RANGE, 2450, 130, 340, 65, 34, 5, 50)
private val BULK = TargetColumns("Prise", EnergyRule.MINIMUM, 2700, 130, 405, 65, 38, 5, 50)

private fun goal(
    name: String,
    adjustment: Double,
) = GoalEntity(0, name, 0, adjustment, proteinPerKg = 2.0, fatPerKg = 1.0, archivedAt = null)

/** What a day copies from the goal followed now. */
@RunWith(RobolectricTestRunner::class)
class FollowedTargetsTest {
    private val database = DataModule.database(RuntimeEnvironment.getApplication())
    private val profile = DataModule.profileRepository(database, DataModule.today())
    private val goals = database.goalDao()

    @After
    fun close() = database.close()

    @Test
    fun theyAreThoseOfTheReferenceDataSet() =
        runTest {
            profile.setBody(BODY)
            val ids =
                listOf(goal("Sèche", -0.15), goal("Maintien", 0.0), goal("Prise", 0.10)).map { goals.insert(it) }

            val targets =
                ids.map {
                    follow(it)
                    goals.followedTargets()
                }

            assertEquals(listOf(CUT, KEEP, BULK), targets)
        }

    @Test
    fun thereAreNoneWithoutAFollowedGoalOrUsableBodyData() =
        runTest {
            assertNull("no profile", goals.followedTargets())
            val id = goals.insert(goal("Sèche", -0.15))
            profile.setThemeMode(ThemeMode.DARK)
            follow(id)
            assertNull("no body data", goals.followedTargets())
            profile.setBody(BODY)
            database.write("UPDATE profile SET weight_kg = 20.0")
            assertNull("body data out of bounds", goals.followedTargets())
            profile.setBody(BODY)
            database.write("UPDATE profile SET followed_goal_id = NULL")
            assertNull("no followed goal", goals.followedTargets())
            follow(id)
            database.write("DELETE FROM goal")
            assertNull("followed goal deleted", goals.followedTargets())
        }

    // DAT-005 keeps such a goal followed: its days get a carbs target of 0.
    @Test
    fun aGoalThatCannotBeMetHasACarbsTargetOfZero() =
        runTest {
            profile.setBody(BodyProfile(weightKg = 250.0, bodyFat = 0.05, targetBodyFat = 0.05, activity = 1.15))
            follow(goals.insert(GoalEntity(0, "Sèche", 0, -0.25, 2.3, 1.5, null)))

            assertEquals(0, goals.followedTargets()?.carbs)
        }

    @Test
    fun theFlowEmitsWhenTheBodyDataTheGoalOrTheFollowedGoalChanges() =
        runTest {
            val cut = goals.insert(goal("Sèche", -0.15))
            val keep = goals.insert(goal("Maintien", 0.0))

            goals.followedTargetsChanges().test {
                assertNull(awaitItem())
                follow(cut)
                profile.setBody(BODY)
                assertEquals(CUT, awaitItem())
                database.write("UPDATE goal SET name = 'Coupe' WHERE id = $cut")
                assertEquals(CUT.copy(goalName = "Coupe"), awaitItem())
                follow(keep)
                assertEquals(KEEP, awaitItem())
                profile.setBody(BODY.copy(activity = 1.6))
                assertEquals(2800, awaitItem()?.energy)
                // A write that changes nothing of them is not emitted.
                profile.setThemeMode(ThemeMode.DARK)
                expectNoEvents()
                database.write("DELETE FROM goal WHERE id = $keep")
                assertNull(awaitItem())
            }
        }

    private suspend fun follow(id: Long) {
        database.write("INSERT OR IGNORE INTO profile (id) VALUES (1)")
        database.write("UPDATE profile SET followed_goal_id = $id")
    }
}
