package io.github.tbltgr.lowcalc.feature.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/** The sub-screen of the import of a picked file, closed by [onClose]. */
@Composable
fun ImportRoute(
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ImportViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val close by rememberUpdatedState(onClose)
    // The settings say how the import ended.
    LaunchedEffect(state.done) { if (state.done) close() }
    ImportScreen(
        state = state,
        onClose = onClose,
        onIncludeDuplicates = viewModel::includeDuplicates,
        onConfirm = viewModel::confirm,
        modifier = modifier,
    )
}
