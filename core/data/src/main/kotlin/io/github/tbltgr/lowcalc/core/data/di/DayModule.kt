package io.github.tbltgr.lowcalc.core.data.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.github.tbltgr.lowcalc.core.data.DayHistory
import io.github.tbltgr.lowcalc.core.data.RoomDayRepository
import io.github.tbltgr.lowcalc.core.data.db.LowCalcDatabase
import io.github.tbltgr.lowcalc.core.domain.day.DayRepository
import io.github.tbltgr.lowcalc.core.domain.day.Today
import io.github.tbltgr.lowcalc.core.domain.meal.SavedMealRepository
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
internal object DayModule {
    /** Held once for the app: the repository and the planner share the change that can be undone. */
    @Provides
    @Singleton
    fun dayHistory(): DayHistory = DayHistory()

    @Provides
    fun dayRepository(
        database: LowCalcDatabase,
        meals: SavedMealRepository,
        history: DayHistory,
        today: Today,
    ): DayRepository = RoomDayRepository(database, meals, history, today)
}
