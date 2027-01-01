package io.github.tbltgr.lowcalc.feature.foods

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.tbltgr.lowcalc.core.designsystem.component.SettledTouches

/** What the route shows, each taking touches once it has settled. */
private enum class ScanView { CAMERA, SEARCH, FORM }

/**
 * The form of a food, new or stored. [onClose] leaves it, [onOpen] opens the form of another food above it, and
 * [onArchive] leaves it for the list, which offers to undo.
 */
@Composable
fun FoodFormRoute(
    onClose: () -> Unit,
    onOpen: (Long) -> Unit,
    onArchive: (ArchivedFood) -> Unit,
    modifier: Modifier = Modifier,
    onFood: (Long) -> Unit = { onClose() },
    scanner: BarcodeScanner = CameraBarcodeScanner,
    viewModel: FoodFormViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val close by rememberUpdatedState(onClose)
    val open by rememberUpdatedState(onOpen)
    val food by rememberUpdatedState(onFood)
    val archived by rememberUpdatedState(onArchive)
    // Back goes the way of the cross. Otherwise the system handles it, and shows what is under the form.
    BackHandler(enabled = state.done == null && (state.changed || state.busy), onBack = viewModel::leave)
    // Over the one above: Back gives up a scan before it leaves the form.
    BackHandler(enabled = state.done == null && state.scanStep != null, onBack = viewModel.scan::cancel)
    LaunchedEffect(state.done) {
        when (val done = state.done) {
            null -> {}

            FormDone.Left -> {
                close()
            }

            is FormDone.Saved -> {
                food(done.id)
            }

            is FormDone.Known -> {
                food(done.id)
            }

            is FormDone.Archived -> {
                archived(done.food)
            }
        }
    }
    LaunchedEffect(state.opens) {
        state.opens?.let {
            open(it)
            viewModel.opened()
        }
    }
    val scanning = state.scanStep == ScanStep.Camera
    val view =
        when (state.scanStep) {
            ScanStep.Camera -> ScanView.CAMERA
            is ScanStep.Searching -> ScanView.SEARCH
            else -> ScanView.FORM
        }
    SettledTouches(view, modifier) {
        if (scanning) {
            scanner.Scan(viewModel.scan::scanned)
        } else {
            FoodFormScreen(
                state = state,
                actions =
                    FoodFormActions(
                        onClose = viewModel::leave,
                        onStay = viewModel::stay,
                        onAbandon = viewModel::abandon,
                        onName = viewModel::name,
                        onNumber = viewModel::number,
                        onBase = viewModel::base,
                        onFreeSugar = viewModel::freeSugar,
                        onSave = viewModel::save,
                        onCopy = viewModel::copy,
                        onOpenTaken = viewModel::openTaken,
                        onRestoreTaken = viewModel::restoreTaken,
                        onAskToArchive = viewModel::askToArchive,
                        onConfirmArchive = viewModel::confirmArchive,
                        onDismissArchive = viewModel::dismissArchive,
                        onAttend = viewModel::attended,
                        onScan = viewModel.scan::start,
                        onCancelScan = viewModel.scan::cancel,
                        onRestoreScanned = viewModel.scan::restore,
                        onDropForScanned = viewModel.scan::drop,
                    ),
            )
        }
    }
}
