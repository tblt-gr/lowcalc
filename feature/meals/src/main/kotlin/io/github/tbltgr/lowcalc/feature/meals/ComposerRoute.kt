package io.github.tbltgr.lowcalc.feature.meals

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.tbltgr.lowcalc.core.designsystem.component.SettledTouches

/**
 * The composer of a saved meal, new or stored. [onClose] leaves it, and [onArchive] leaves it for the list,
 * which offers to undo. [onScan] asks for a scan: the food it ends on comes back as [scanned], which the
 * composer adds before it calls [onScanTake].
 */
@Composable
fun ComposerRoute(
    onClose: () -> Unit,
    onArchive: (ArchivedMeal) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ComposerViewModel = hiltViewModel(),
    picker: FoodPickerViewModel = hiltViewModel(),
    scanned: Long? = null,
    onScanTake: () -> Unit = {},
    onScan: () -> Unit = {},
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val close by rememberUpdatedState(onClose)
    val archived by rememberUpdatedState(onArchive)
    // Back goes the way of the cross. Otherwise the system handles it, and shows what is under the composer.
    val guarded = !state.picking && state.done == null && (state.changed || state.busy)
    BackHandler(enabled = guarded, onBack = viewModel::leave)
    val takeScan by rememberUpdatedState(onScanTake)
    LaunchedEffect(viewModel, scanned) {
        if (scanned != null) {
            viewModel.scanned(scanned)
            takeScan()
        }
    }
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
    // The composer keeps where it was scrolled to while the picker covers it.
    val saved = rememberSaveableStateHolder()
    SettledTouches(state.picking, modifier) {
        if (state.picking) {
            val foods by picker.state.collectAsStateWithLifecycle()
            val closePicker = {
                picker.clear()
                viewModel.closePicker()
            }
            BackHandler(onBack = closePicker)
            FoodPicker(
                state = foods,
                onSearch = picker::search,
                onPick = { food ->
                    picker.clear()
                    viewModel.pick(food)
                },
                onClose = closePicker,
            )
        } else {
            saved.SaveableStateProvider("composer") {
                ComposerScreen(state = state, actions = viewModel.actions(onScan))
            }
        }
    }
}

private fun ComposerViewModel.actions(onScan: () -> Unit) =
    ComposerActions(
        onClose = ::leave,
        onStay = ::stay,
        onAbandon = ::abandon,
        onName = ::name,
        line =
            LineActions(
                onQuantity = ::quantity,
                onIncrease = ::increase,
                onDecrease = ::decrease,
                onToggle = ::toggle,
                onRemove = ::remove,
            ),
        onAddFood = ::openPicker,
        onScan = onScan,
        onSave = ::save,
        onAskToArchive = ::askToArchive,
        onConfirmArchive = ::confirmArchive,
        onDismissArchive = ::dismissArchive,
        onAttend = ::attended,
        onReveal = ::revealed,
    )
