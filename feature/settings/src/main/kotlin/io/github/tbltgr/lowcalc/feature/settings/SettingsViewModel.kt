package io.github.tbltgr.lowcalc.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.tbltgr.lowcalc.core.domain.settings.ProfileRepository
import io.github.tbltgr.lowcalc.core.domain.settings.ThemeMode
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

// Long enough to keep the subscription through a rotation.
private const val STOP_TIMEOUT_MILLIS = 5_000L

data class SettingsUiState(
    val themeMode: ThemeMode,
)

@HiltViewModel
class SettingsViewModel
    @Inject
    constructor(
        private val repository: ProfileRepository,
    ) : ViewModel() {
        /** Null while loading, and when the theme cannot be read: the app module says so then. */
        val state: StateFlow<SettingsUiState?> =
            repository.themeMode
                .map<ThemeMode, SettingsUiState?>(::SettingsUiState)
                .catch { emit(null) }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)

        fun selectTheme(mode: ThemeMode) {
            viewModelScope.launch { repository.setThemeMode(mode) }
        }
    }
