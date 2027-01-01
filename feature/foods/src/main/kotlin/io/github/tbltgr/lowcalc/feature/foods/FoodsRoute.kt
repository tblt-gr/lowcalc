package io.github.tbltgr.lowcalc.feature.foods

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/**
 * The foods tab. [onAdd] and [onOpen] ask for the form of a food. [archived] is a food that its form archived:
 * the list offers to undo it, then calls [onArchivedReceive].
 */
@Composable
fun FoodsRoute(
    modifier: Modifier = Modifier,
    viewModel: FoodsViewModel = hiltViewModel(),
    onAdd: () -> Unit = {},
    onOpen: (Long) -> Unit = {},
    archived: ArchivedFood? = null,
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
    FoodsScreen(
        state = state,
        onQueryChange = viewModel::search,
        onAdd = onAdd,
        onOpen = { onOpen(it.id) },
        onAskToArchive = viewModel::askToArchive,
        onConfirmArchive = viewModel::confirmArchive,
        onDismissArchive = viewModel::dismissArchive,
        onUndo = viewModel::undo,
        onForget = viewModel::forget,
        onReveal = viewModel::revealed,
        modifier = modifier,
    )
}
