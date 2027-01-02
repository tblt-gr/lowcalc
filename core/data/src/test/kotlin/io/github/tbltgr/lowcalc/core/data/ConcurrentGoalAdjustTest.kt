package io.github.tbltgr.lowcalc.core.data

import androidx.room3.Room
import io.github.tbltgr.lowcalc.core.data.db.LowCalcDatabase
import io.github.tbltgr.lowcalc.core.domain.goal.GoalSetting
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

private const val GOALS_FILE = "concurrent-goals.db"

/** Two steps of one setting asked for at the same moment. */
@RunWith(RobolectricTestRunner::class)
class ConcurrentGoalAdjustTest {
    private val driver = HookedDriver()
    private val database =
        Room
            .databaseBuilder<LowCalcDatabase>(RuntimeEnvironment.getApplication(), GOALS_FILE)
            .setSingleConnectionPool()
            .setDriver(driver)
            .build()
    private val goals = RoomGoalRepository(database, GoalToday(), TestClock())

    @After
    fun close() = database.close()

    @Test
    fun twoAdjustStartedTogetherMakeTwoSteps() =
        runTest {
            val id = goals.add(setupGoal("Sèche", -0.13))
            var other: Deferred<Unit>? = null
            var locked = false
            driver.onStep = { sql ->
                if (other == null && "FROM goal WHERE id" in sql) {
                    locked = isWriteLocked(GOALS_FILE)
                    other = CoroutineScope(Dispatchers.IO).async { goals.adjust(id, GoalSetting.ADJUSTMENT, true) }
                    // Time for the second one to ask for the connection.
                    Thread.sleep(200)
                }
            }

            goals.adjust(id, GoalSetting.ADJUSTMENT, up = true)
            requireNotNull(other).await()

            assertEquals(true, locked)
            assertEquals(
                -0.11,
                goals
                    .goals()
                    .first()
                    .single()
                    .settings.adjustment,
                0.0,
            )
        }
}
