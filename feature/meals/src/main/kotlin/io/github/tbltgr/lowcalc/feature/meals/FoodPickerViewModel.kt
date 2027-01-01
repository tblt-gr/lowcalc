package io.github.tbltgr.lowcalc.feature.meals

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.tbltgr.lowcalc.core.domain.food.Food
import io.github.tbltgr.lowcalc.core.domain.food.FoodRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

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
@HiltViewModel
class FoodPickerViewModel
    @Inject
    constructor(
        private val repository: FoodRepository,
        private val savedState: SavedStateHandle,
    ) : ViewModel() {
        internal val state: StateFlow<PickerState> = MutableStateFlow(PickerState())

        internal fun search(query: String) = Unit

        internal fun clear() = Unit
    }
