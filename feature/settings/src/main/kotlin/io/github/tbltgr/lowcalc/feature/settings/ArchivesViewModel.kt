package io.github.tbltgr.lowcalc.feature.settings

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.tbltgr.lowcalc.core.domain.food.FoodRepository
import io.github.tbltgr.lowcalc.core.domain.meal.SavedMealRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import javax.inject.Inject

// Long enough to keep the subscription through a rotation.
private const val STOP_TIMEOUT_MILLIS = 5_000L
private const val TAG = "ArchivesViewModel"

enum class ArchivedKind { FOOD, MEAL }

data class ArchivedItem(
    val kind: ArchivedKind,
    val id: Long,
    val name: String,
)

sealed interface ArchiveList {
    data object Loading : ArchiveList

    data object Unreadable : ArchiveList

    /** The archived foods, then the archived meals. */
    data class Read(
        val items: List<ArchivedItem>,
    ) : ArchiveList
}

data class ArchivesUiState(
    val list: ArchiveList = ArchiveList.Loading,
    /** Failed restores since the last one that succeeded. */
    val failures: Int = 0,
)

@HiltViewModel
class ArchivesViewModel
    @Inject
    constructor(
        private val foods: FoodRepository,
        private val meals: SavedMealRepository,
        private val operations: DataOperations,
    ) : ViewModel() {
        private val failures = MutableStateFlow(0)

        // One failure for both: half of the archives would read as all of them.
        private val list: Flow<ArchiveList> =
            combine(foods.archivedFoods(), meals.archivedMeals()) { foods, meals ->
                val items =
                    foods.map { ArchivedItem(ArchivedKind.FOOD, it.id, it.name) } +
                        meals.map { ArchivedItem(ArchivedKind.MEAL, it.id, it.name) }
                ArchiveList.Read(items) as ArchiveList
            }.catch { cause ->
                Log.e(TAG, "The archives cannot be read", cause)
                emit(ArchiveList.Unreadable)
            }

        val state: StateFlow<ArchivesUiState> =
            combine(list, failures, ::ArchivesUiState)
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), ArchivesUiState())

        fun restore(item: ArchivedItem) =
            operations.restoreArchived {
                try {
                    when (item.kind) {
                        ArchivedKind.FOOD -> foods.restore(item.id)
                        ArchivedKind.MEAL -> meals.restore(item.id)
                    }
                    failures.value = 0
                } catch (cause: CancellationException) {
                    throw cause
                } catch (cause: Exception) {
                    // Whatever the repository throws, an unknown id included, is said rather than a crash.
                    Log.e(TAG, "The archived item cannot be restored", cause)
                    failures.update { it + 1 }
                }
            }
    }
