package io.github.tbltgr.lowcalc.feature.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/**
 * The settings tab. [versionName] comes from the application module, which alone knows it, and [data]
 * is the [DataRoute] below the theme.
 */
@Composable
fun SettingsRoute(
    versionName: String,
    data: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    SettingsScreen(
        state = state,
        versionName = versionName,
        onSelectTheme = viewModel::selectTheme,
        modifier = modifier,
        data = data,
    )
}
