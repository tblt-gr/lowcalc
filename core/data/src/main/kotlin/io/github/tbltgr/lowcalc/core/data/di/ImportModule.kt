package io.github.tbltgr.lowcalc.core.data.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.github.tbltgr.lowcalc.core.data.db.LowCalcDatabase
import io.github.tbltgr.lowcalc.core.data.importing.RoomFoodImporter
import io.github.tbltgr.lowcalc.core.domain.importing.FoodImporter
import java.time.Clock

@Module
@InstallIn(SingletonComponent::class)
internal object ImportModule {
    @Provides
    fun foodImporter(database: LowCalcDatabase): FoodImporter = RoomFoodImporter(database, Clock.systemUTC())
}
