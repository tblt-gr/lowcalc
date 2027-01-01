package io.github.tbltgr.lowcalc.feature.foods

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/** The foods tab. */
@Composable
fun FoodsRoute(
    modifier: Modifier = Modifier,
    viewModel: FoodsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    FoodsScreen(
        state = state,
        onQueryChange = viewModel::search,
        onAskToArchive = viewModel::askToArchive,
        onConfirmArchive = viewModel::confirmArchive,
        onDismissArchive = viewModel::dismissArchive,
        onUndo = viewModel::undo,
        onForget = viewModel::forget,
        onReveal = viewModel::revealed,
        modifier = modifier,
    )
}
