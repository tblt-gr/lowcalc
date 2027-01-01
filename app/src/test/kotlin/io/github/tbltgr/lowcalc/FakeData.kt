package io.github.tbltgr.lowcalc

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.rules.ActivityScenarioRule
import io.github.tbltgr.lowcalc.core.domain.backup.Backup
import io.github.tbltgr.lowcalc.core.domain.backup.BackupCheck
import io.github.tbltgr.lowcalc.core.domain.backup.BackupRepository
import io.github.tbltgr.lowcalc.core.domain.backup.BackupSummary
import io.github.tbltgr.lowcalc.feature.settings.ContentBackupFiles
import io.github.tbltgr.lowcalc.feature.settings.DataOperations
import io.github.tbltgr.lowcalc.feature.settings.DataViewModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.robolectric.Shadows.shadowOf
import java.io.InputStream
import java.io.OutputStream
import java.time.Instant

/** Finds every file a valid backup. A restore held here ends once the gate is completed. */
internal class FakeBackupRepository : BackupRepository {
    var restoreGate: CompletableDeferred<Unit>? = null

    override suspend fun export(output: OutputStream) = output.write("backup".toByteArray())

    override suspend fun read(input: InputStream): BackupCheck =
        BackupCheck.Valid(
            object : Backup {
                override val summary = BackupSummary(Instant.parse("2027-01-05T09:00:00Z"), 2, 1)
            },
        )

    override suspend fun restore(backup: Backup) {
        restoreGate?.await()
    }
}

/** The data of the settings on [backups], with the real access to the documents. */
internal fun fakeData(backups: BackupRepository = FakeBackupRepository()): DataViewModel {
    val resolver = ApplicationProvider.getApplicationContext<android.app.Application>().contentResolver
    val operations =
        DataOperations(backups, ContentBackupFiles(resolver), CoroutineScope(Dispatchers.Main), Dispatchers.Main)
    return DataViewModel(operations, SavedStateHandle())
}

/** Picks a file to restore from the Réglages in front, up to the confirmation. */
internal fun AndroidComposeTestRule<ActivityScenarioRule<ComponentActivity>, ComponentActivity>.pickABackup() {
    val document = Uri.parse("content://documents/backup")
    shadowOf(activity.contentResolver).registerInputStream(document, "backup".byteInputStream())
    onNodeWithText("Restaurer une sauvegarde").performClick()
    waitForIdle()
    val picker = shadowOf(activity).nextStartedActivityForResult
    runOnUiThread { shadowOf(activity).receiveResult(picker.intent, Activity.RESULT_OK, Intent().setData(document)) }
    waitForIdle()
}
