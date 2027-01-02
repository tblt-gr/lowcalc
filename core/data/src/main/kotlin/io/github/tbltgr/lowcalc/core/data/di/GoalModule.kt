package io.github.tbltgr.lowcalc.core.data.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.github.tbltgr.lowcalc.core.data.RoomGoalRepository
import io.github.tbltgr.lowcalc.core.data.RoomSetupRepository
import io.github.tbltgr.lowcalc.core.data.db.LowCalcDatabase
import io.github.tbltgr.lowcalc.core.domain.day.Today
import io.github.tbltgr.lowcalc.core.domain.goal.GoalRepository
import io.github.tbltgr.lowcalc.core.domain.settings.SetupRepository
import java.time.Clock

@Module
@InstallIn(SingletonComponent::class)
internal object GoalModule {
    @Provides
    fun goalRepository(
        database: LowCalcDatabase,
        today: Today,
    ): GoalRepository = RoomGoalRepository(database, today, Clock.systemUTC())

    @Provides
    fun setupRepository(
        database: LowCalcDatabase,
        today: Today,
    ): SetupRepository = RoomSetupRepository(database, today)
}
