package io.github.tbltgr.lowcalc.feature.settings

import android.content.ActivityNotFoundException
import android.net.Uri
import android.util.Log
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.LocalDate

private const val BACKUP_TYPE = "application/json"

// Any type: a provider may not know that a backup is JSON, or may call a CSV file plain text, a sheet of
// Excel or plain bytes. The file is judged by what it holds.
private val AnyType = arrayOf("*/*")

/**
 * The data of the settings: the export, the restore, the import of the file that [onImport] is given, and the
 * way to the archives.
 */
@Composable
fun DataRoute(
    onOpenArchives: () -> Unit,
    onImport: (Uri) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: DataViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var askingExport by rememberSaveable { mutableStateOf(false) }
    // A picker is open or on its way. Kept like the request: an answer always comes, if only none.
    var picking by rememberSaveable { mutableStateOf(false) }
    val create =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(BACKUP_TYPE)) { document ->
            picking = false
            document?.let(viewModel::export)
        }
    val open =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { document ->
            picking = false
            document?.let(viewModel::open)
        }

    val import =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { document ->
            picking = false
            document?.let(onImport)
        }

    fun pick(
        ifMissing: DataOutcome,
        launch: () -> Unit,
    ) {
        if (picking) return
        try {
            launch()
            picking = true
        } catch (cause: ActivityNotFoundException) {
            Log.e("DataRoute", "No app picks files", cause)
            viewModel.fail(ifMissing)
        }
    }

    val activity = LocalActivity.current
    // Gone to another tab or screen, what was read is not said again. A rotation goes nowhere.
    DisposableEffect(viewModel) {
        onDispose { if (activity?.isChangingConfigurations != true) viewModel.leave() }
    }

    DataSection(
        state = state,
        onExport = { if (!picking) askingExport = true },
        onRestore = { pick(DataOutcome.RESTORE_FAILED) { open.launch(AnyType) } },
        onImport = { pick(DataOutcome.IMPORT_FAILED) { import.launch(AnyType) } },
        onOpenArchives = { if (!picking) onOpenArchives() },
        onSeeOutcome = viewModel::outcomeShown,
        modifier = modifier,
    )
    if (askingExport) {
        ExportSheet(
            onConfirm = {
                // The sheet has its own window: a second tap can come before it is gone.
                if (askingExport) {
                    askingExport = false
                    pick(DataOutcome.EXPORT_FAILED) { create.launch(backupFileName(LocalDate.now())) }
                }
            },
            onDismiss = { askingExport = false },
        )
    }
    (state.step as? DataStep.Confirming)?.let { asked ->
        RestoreSheet(
            summary = asked.backup.summary,
            onConfirm = viewModel::confirmRestore,
            onDismiss = viewModel::dismissRestore,
        )
    }
}
