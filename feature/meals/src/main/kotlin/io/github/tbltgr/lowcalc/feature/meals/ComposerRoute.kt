package io.github.tbltgr.lowcalc.feature.meals

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/**
 * The composer of a saved meal, new or stored. [onClose] leaves it, and [onArchive] leaves it for the list,
 * which offers to undo.
 */
@Composable
fun ComposerRoute(
    onClose: () -> Unit,
    onArchive: (ArchivedMeal) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ComposerViewModel = hiltViewModel(),
    picker: FoodPickerViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val close by rememberUpdatedState(onClose)
    val archived by rememberUpdatedState(onArchive)
    // Back goes the way of the cross. Otherwise the system handles it, and shows what is under the composer.
    BackHandler(enabled = state.done == null && (state.changed || state.busy), onBack = viewModel::leave)
    LaunchedEffect(state.done) {
        when (val done = state.done) {
            null -> {}

            ComposerDone.Saved, ComposerDone.Left -> {
                close()
            }

            is ComposerDone.Archived -> {
                archived(done.meal)
            }
        }
    }
    ComposerScreen(
        state = state,
        actions =
            ComposerActions(
                onClose = viewModel::leave,
                onStay = viewModel::stay,
                onAbandon = viewModel::abandon,
                onName = viewModel::name,
                line =
                    LineActions(
                        onQuantity = viewModel::quantity,
                        onIncrease = viewModel::increase,
                        onDecrease = viewModel::decrease,
                        onToggle = viewModel::toggle,
                        onRemove = viewModel::remove,
                    ),
                onAddFood = viewModel::openPicker,
                onSave = viewModel::save,
                onAskToArchive = viewModel::askToArchive,
                onConfirmArchive = viewModel::confirmArchive,
                onDismissArchive = viewModel::dismissArchive,
                onAttend = viewModel::attended,
                onReveal = viewModel::revealed,
            ),
        modifier = modifier,
    )
}
