package io.github.tbltgr.lowcalc.feature.settings

import android.database.SQLException
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.tbltgr.lowcalc.core.domain.settings.ProfileRepository
import io.github.tbltgr.lowcalc.core.domain.settings.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

// Long enough to keep the subscription through a rotation.
private const val STOP_TIMEOUT_MILLIS = 5_000L
private const val TAG = "SettingsViewModel"

sealed interface SettingsUiState {
    data object Loading : SettingsUiState

    data class Ready(
        val themeMode: ThemeMode,
        val saveFailed: Boolean = false,
    ) : SettingsUiState

    /** The app module says so in place of the tabs. */
    data object Unreadable : SettingsUiState
}

@HiltViewModel
class SettingsViewModel
    @Inject
    constructor(
        private val repository: ProfileRepository,
    ) : ViewModel() {
        private val saveFailed = MutableStateFlow(false)

        val state: StateFlow<SettingsUiState> =
            repository.themeMode
                .combine<ThemeMode, Boolean, SettingsUiState>(saveFailed, SettingsUiState::Ready)
                .catch { cause ->
                    Log.e(TAG, "The stored theme cannot be read", cause)
                    emit(SettingsUiState.Unreadable)
                }.stateIn(
                    viewModelScope,
                    SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                    SettingsUiState.Loading,
                )

        fun selectTheme(mode: ThemeMode) {
            viewModelScope.launch {
                // A message already there is not announced again: it goes while the write runs.
                saveFailed.value = false
                try {
                    repository.setThemeMode(mode)
                    saveFailed.value = false
                } catch (cause: SQLException) {
                    Log.e(TAG, "The chosen theme cannot be saved", cause)
                    saveFailed.value = true
                }
            }
        }
    }
