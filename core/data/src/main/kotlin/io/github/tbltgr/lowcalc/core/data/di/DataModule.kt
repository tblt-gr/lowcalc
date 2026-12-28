package io.github.tbltgr.lowcalc.core.data.di

import android.content.Context
import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.github.tbltgr.lowcalc.core.data.RoomProfileRepository
import io.github.tbltgr.lowcalc.core.data.db.LowCalcDatabase
import io.github.tbltgr.lowcalc.core.domain.settings.ProfileRepository
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
internal object DataModule {
    @Provides
    @Singleton
    fun database(
        @ApplicationContext context: Context,
    ): LowCalcDatabase =
        Room
            .databaseBuilder<LowCalcDatabase>(context, "lowcalc.db")
            .setDriver(AndroidSQLiteDriver())
            .build()

    @Provides
    fun profileRepository(database: LowCalcDatabase): ProfileRepository = RoomProfileRepository(database.profileDao())
}
