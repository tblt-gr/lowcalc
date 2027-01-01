package io.github.tbltgr.lowcalc.feature.foods

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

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
    viewModel: FoodFormViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val close by rememberUpdatedState(onClose)
    val open by rememberUpdatedState(onOpen)
    val archived by rememberUpdatedState(onArchive)
    LaunchedEffect(state.done) {
        when (val done = state.done) {
            null -> {}

            FormDone.Saved -> {
                close()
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
    FoodFormScreen(
        state = state,
        actions =
            FoodFormActions(
                onClose = { close() },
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
            ),
        modifier = modifier,
    )
}
