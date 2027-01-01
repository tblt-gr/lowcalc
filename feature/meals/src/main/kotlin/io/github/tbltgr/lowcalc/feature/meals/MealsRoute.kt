package io.github.tbltgr.lowcalc.feature.meals

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/** The Repas tab: the saved meals. */
@Composable
fun MealsRoute(
    modifier: Modifier = Modifier,
    viewModel: MealsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    MealsScreen(
        state = state,
        onSearch = viewModel::search,
        onArchive = viewModel::archive,
        onUndo = viewModel::undo,
        onForget = viewModel::forget,
        onReveal = viewModel::revealed,
        modifier = modifier,
    )
}
