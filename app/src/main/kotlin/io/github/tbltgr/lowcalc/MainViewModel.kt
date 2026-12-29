package io.github.tbltgr.lowcalc

import android.util.Log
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
import javax.inject.Inject

// Long enough to keep the subscription through a rotation.
private const val STOP_TIMEOUT_MILLIS = 5_000L

internal sealed interface MainUiState {
    /** The database has not answered yet. */
    data object Loading : MainUiState

    data class Ready(
        val themeMode: ThemeMode,
    ) : MainUiState

    /** The stored data cannot be read. */
    data object Unreadable : MainUiState
}

@HiltViewModel
internal class MainViewModel
    @Inject
    constructor(
        repository: ProfileRepository,
    ) : ViewModel() {
        /** Read again when the app comes back, so that a passing failure does not last. */
        val state: StateFlow<MainUiState> =
            repository.themeMode
                .map<ThemeMode, MainUiState>(MainUiState::Ready)
                .catch { cause ->
                    Log.e("MainViewModel", "The stored theme cannot be read", cause)
                    emit(MainUiState.Unreadable)
                }.stateIn(
                    viewModelScope,
                    SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                    MainUiState.Loading,
                )
    }
