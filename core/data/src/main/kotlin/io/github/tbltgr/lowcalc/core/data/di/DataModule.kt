package io.github.tbltgr.lowcalc.core.data.di

import android.content.Context
import androidx.room3.Room
import androidx.room3.RoomDatabase
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.github.tbltgr.lowcalc.core.data.RoomFoodRepository
import io.github.tbltgr.lowcalc.core.data.RoomProfileRepository
import io.github.tbltgr.lowcalc.core.data.RoomSavedMealRepository
import io.github.tbltgr.lowcalc.core.data.db.LowCalcDatabase
import io.github.tbltgr.lowcalc.core.data.db.MIGRATION_1_2
import io.github.tbltgr.lowcalc.core.data.db.MIGRATION_2_3
import io.github.tbltgr.lowcalc.core.data.db.MIGRATION_3_4
import io.github.tbltgr.lowcalc.core.domain.day.SystemToday
import io.github.tbltgr.lowcalc.core.domain.day.Today
import io.github.tbltgr.lowcalc.core.domain.food.FoodRepository
import io.github.tbltgr.lowcalc.core.domain.meal.SavedMealRepository
import io.github.tbltgr.lowcalc.core.domain.settings.ProfileRepository
import java.time.Clock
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
            // Android's own driver deletes a file it finds damaged. See docs/adr/0002.
            .setDriver(BundledSQLiteDriver())
            // Room sets synchronous = NORMAL in WAL mode, so a power cut could lose the last writes.
            // One connection, so that the callback reaches the one that writes.
            .setJournalMode(RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING)
            .setSingleConnectionPool()
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
            .addCallback(
                object : RoomDatabase.Callback() {
                    override suspend fun onOpen(connection: SQLiteConnection) {
                        connection.execSQL("PRAGMA synchronous = FULL")
                    }
                },
            ).build()

    @Provides
    fun today(): Today = SystemToday

    @Provides
    fun profileRepository(
        database: LowCalcDatabase,
        today: Today,
    ): ProfileRepository = RoomProfileRepository(database, today)

    @Provides
    fun foodRepository(database: LowCalcDatabase): FoodRepository = RoomFoodRepository(database, Clock.systemUTC())

    @Provides
    fun savedMealRepository(database: LowCalcDatabase): SavedMealRepository =
        RoomSavedMealRepository(database, Clock.systemUTC())
}
