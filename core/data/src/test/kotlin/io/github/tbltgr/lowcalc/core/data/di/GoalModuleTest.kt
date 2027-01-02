package io.github.tbltgr.lowcalc.core.data.di

import io.github.tbltgr.lowcalc.core.data.RoomGoalRepository
import io.github.tbltgr.lowcalc.core.data.RoomSetupRepository
import io.github.tbltgr.lowcalc.core.domain.day.SystemToday
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class GoalModuleTest {
    @Test
    fun theAppGetsTheRepositoriesAndTheTodayOfThePhone() {
        val database = DataModule.database(RuntimeEnvironment.getApplication())
        val today = DataModule.today()

        val goals = GoalModule.goalRepository(database, today)
        val setup = GoalModule.setupRepository(database, today)
        database.close()

        assertSame(SystemToday, today)
        assertTrue(goals is RoomGoalRepository)
        assertTrue(setup is RoomSetupRepository)
    }
}
