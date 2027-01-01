package io.github.tbltgr.lowcalc.core.data.di

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import java.io.ByteArrayOutputStream

@RunWith(RobolectricTestRunner::class)
class BackupModuleTest {
    @Test
    fun theFileNamesTheVersionOfTheInstalledApp() =
        runTest {
            val context = RuntimeEnvironment.getApplication()
            shadowOf(context.packageManager).getInternalMutablePackageInfo(context.packageName).versionName = "1.2.3"
            val database = DataModule.database(context)
            val output = ByteArrayOutputStream()

            BackupModule.backupRepository(context, database).export(output)
            database.close()

            assertTrue("$output", "\"appVersion\":\"1.2.3\"" in output.toString())
        }
}
