package io.github.tbltgr.lowcalc.feature.meals

import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.tbltgr.lowcalc.core.domain.food.Food
import io.github.tbltgr.lowcalc.core.domain.food.FoodRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

private const val QUERY = "picker.query"
private const val STOP_TIMEOUT_MILLIS = 5_000L

internal sealed interface PickerList {
    /** The foods have not been read yet. */
    data object Loading : PickerList

    data object Unreadable : PickerList

    /** [query] is the search that gave [foods], which may be older than what is typed. */
    data class Read(
        val query: String,
        val foods: List<Food>,
    ) : PickerList
}

internal data class PickerState(
    val query: String = "",
    val list: PickerList = PickerList.Loading,
)

/** The foods that the composer offers to add. */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class FoodPickerViewModel
    @Inject
    constructor(
        private val repository: FoodRepository,
        private val savedState: SavedStateHandle,
    ) : ViewModel() {
        private val query = savedState.getStateFlow(QUERY, "")

        internal val state: StateFlow<PickerState> =
            combine(query, query.flatMapLatest(::read), ::PickerState)
                .stateIn(
                    viewModelScope,
                    SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                    // The query restored: an empty one would wipe the field, which is restored too.
                    PickerState(query = query.value),
                )

        internal fun search(query: String) {
            savedState[QUERY] = query
        }

        /** The next time the picker opens, it searches for nothing. */
        internal fun clear() = search("")

        // Caught here, so that the failure of one search leaves the next one to be read.
        private fun read(query: String): Flow<PickerList> =
            repository
                .foods(query)
                .map<List<Food>, PickerList> { PickerList.Read(query, it) }
                .catch { cause ->
                    Log.e("FoodPickerViewModel", "The foods cannot be read", cause)
                    emit(PickerList.Unreadable)
                }
    }
