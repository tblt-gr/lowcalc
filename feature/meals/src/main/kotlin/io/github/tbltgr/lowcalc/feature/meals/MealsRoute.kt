package io.github.tbltgr.lowcalc.feature.meals

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/**
 * The Repas tab: the saved meals. [onAdd] and [onOpen] ask for the composer. [archived] is a meal that the
 * composer archived: the list offers to undo it, then calls [onArchivedReceive].
 */
@Composable
fun MealsRoute(
    modifier: Modifier = Modifier,
    viewModel: MealsViewModel = hiltViewModel(),
    onAdd: () -> Unit = {},
    onOpen: (Long) -> Unit = {},
    archived: ArchivedMeal? = null,
    onArchivedReceive: () -> Unit = {},
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val received by rememberUpdatedState(onArchivedReceive)
    LaunchedEffect(viewModel, archived) {
        if (archived != null) {
            viewModel.offerUndo(archived)
            received()
        }
    }
    MealsScreen(
        state = state,
        onSearch = viewModel::search,
        onArchive = viewModel::archive,
        onUndo = viewModel::undo,
        onForget = viewModel::forget,
        onReveal = viewModel::revealed,
        onAdd = onAdd,
        onOpen = onOpen,
        modifier = modifier,
    )
}
