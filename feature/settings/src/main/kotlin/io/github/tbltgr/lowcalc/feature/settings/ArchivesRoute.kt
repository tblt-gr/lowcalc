package io.github.tbltgr.lowcalc.feature.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/** The sub-screen of the archives, closed by [onBack]. */
@Composable
fun ArchivesRoute(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ArchivesViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ArchivesScreen(state = state, onBack = onBack, onRestore = viewModel::restore, modifier = modifier)
}
