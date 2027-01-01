package io.github.tbltgr.lowcalc.feature.settings

import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.github.tbltgr.lowcalc.core.domain.backup.BackupRepository
import io.github.tbltgr.lowcalc.core.domain.food.FoodRepository
import io.github.tbltgr.lowcalc.core.domain.importing.FoodImporter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
internal object DataModule {
    // One for the whole process, in a scope that no screen cancels: a confirmed restore runs to its
    // end, and its result waits for the screen to come back.
    @Provides
    @Singleton
    fun dataOperations(
        backups: BackupRepository,
        @ApplicationContext context: Context,
    ): DataOperations =
        DataOperations(
            backups,
            ContentBackupFiles(context.contentResolver),
            CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
            Dispatchers.IO,
        )

    @Provides
    fun foodImports(
        foods: FoodRepository,
        importer: FoodImporter,
        @ApplicationContext context: Context,
    ): FoodImports = FoodImports(ContentBackupFiles(context.contentResolver), foods, importer, Dispatchers.IO)
}
