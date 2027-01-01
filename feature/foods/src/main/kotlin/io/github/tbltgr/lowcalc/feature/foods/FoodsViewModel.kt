package io.github.tbltgr.lowcalc.feature.foods

import android.database.SQLException
import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.tbltgr.lowcalc.core.designsystem.component.UndoableItem
import io.github.tbltgr.lowcalc.core.domain.food.Food
import io.github.tbltgr.lowcalc.core.domain.food.FoodRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

// Long enough to keep the subscription through a rotation.
private const val STOP_TIMEOUT_MILLIS = 5_000L
private const val QUERY = "query"
private const val TAG = "FoodsViewModel"

sealed interface FoodList {
    data object Loading : FoodList

    data object Unreadable : FoodList

    /** [query] is the one that [foods] answer, which may be older than the one being typed. */
    data class Read(
        val query: String,
        val foods: List<Food>,
    ) : FoodList
}

data class FoodsUiState(
    val query: String = "",
    val list: FoodList = FoodList.Loading,
    /** The food that the open sheet asks about. */
    val toArchive: Food? = null,
    val archived: UndoableItem? = null,
    /** Failed writes since the last one that succeeded. */
    val failures: Int = 0,
    /** A food just restored, to be brought into view. */
    val revealId: Long? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class FoodsViewModel
    @Inject
    constructor(
        private val repository: FoodRepository,
        private val savedState: SavedStateHandle,
    ) : ViewModel() {
        private val query = savedState.getStateFlow(QUERY, "")
        private val toArchive = MutableStateFlow<Food?>(null)
        private val archived = MutableStateFlow<UndoableItem?>(null)
        private val failures = MutableStateFlow(0)

        val state: StateFlow<FoodsUiState> =
            combine(query, query.flatMapLatest(::read), toArchive, archived, failures, ::FoodsUiState)
                .stateIn(
                    viewModelScope,
                    SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                    // The query restored: an empty one would wipe the field, which is restored too.
                    FoodsUiState(query = query.value),
                )

        fun search(query: String) {
            savedState[QUERY] = query
        }

        fun askToArchive(food: Food) {
            toArchive.value = food
        }

        fun dismissArchive() {
            toArchive.value = null
        }

        fun confirmArchive() {
            // Taken at once: the sheet can be tapped again before it leaves the screen.
            val food = toArchive.value ?: return
            toArchive.value = null
            write {
                repository.archive(food.id)
                archived.value = UndoableItem(food.id, food.name)
            }
        }

        fun undo(food: UndoableItem) {
            forget(food)
            write { repository.restore(food.id) }
        }

        /** Takes the message of [food] away, unless a newer one has replaced it. */
        fun forget(food: UndoableItem) {
            archived.compareAndSet(food, null)
        }

        fun revealed() = Unit

        // Caught here, so that the failure of one query leaves the next one to be read.
        private fun read(query: String): Flow<FoodList> =
            repository
                .foods(query)
                .map<List<Food>, FoodList> { FoodList.Read(query, it) }
                .catch { cause ->
                    Log.e(TAG, "The foods cannot be read", cause)
                    emit(FoodList.Unreadable)
                }

        private fun write(block: suspend () -> Unit) {
            viewModelScope.launch {
                try {
                    block()
                    failures.value = 0
                } catch (cause: SQLException) {
                    failed(cause)
                } catch (cause: IllegalArgumentException) {
                    // No food has the id any more, as after a restored backup.
                    failed(cause)
                }
            }
        }

        private fun failed(cause: Exception) {
            Log.e(TAG, "The food cannot be written", cause)
            failures.update { it + 1 }
        }
    }
