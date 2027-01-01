package io.github.tbltgr.lowcalc.core.data.di

import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.github.tbltgr.lowcalc.core.data.backup.RoomBackupRepository
import io.github.tbltgr.lowcalc.core.data.db.LowCalcDatabase
import io.github.tbltgr.lowcalc.core.domain.backup.BackupRepository
import java.time.Clock

@Module
@InstallIn(SingletonComponent::class)
internal object BackupModule {
    @Provides
    fun backupRepository(
        @ApplicationContext context: Context,
        database: LowCalcDatabase,
    ): BackupRepository {
        // The version of the installed app, which this module cannot read from `app`.
        val version =
            context.packageManager
                .getPackageInfo(context.packageName, 0)
                .versionName
                .orEmpty()
        return RoomBackupRepository(database, Clock.systemUTC(), version)
    }
}
