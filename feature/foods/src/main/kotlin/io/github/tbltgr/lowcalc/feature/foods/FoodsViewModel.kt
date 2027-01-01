package io.github.tbltgr.lowcalc.feature.foods

import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.tbltgr.lowcalc.core.designsystem.component.UndoableItem
import io.github.tbltgr.lowcalc.core.domain.food.Food
import io.github.tbltgr.lowcalc.core.domain.food.FoodRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

// Long enough to keep the subscription through a rotation.
private const val STOP_TIMEOUT_MILLIS = 5_000L
private const val QUERY = "query"
private const val ASKED = "asked"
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

        // The food that the sheet asks about, by its id: kept through the death of the process.
        private val asked = savedState.getStateFlow<Long?>(ASKED, null)

        // What the screen holds besides the query, the list and the sheet, which [state] sets over it.
        private val screen = MutableStateFlow(FoodsUiState())

        val state: StateFlow<FoodsUiState> =
            combine(query, query.flatMapLatest(::read), asked, screen) { query, list, asked, screen ->
                val food = (list as? FoodList.Read)?.foods?.find { it.id == asked }
                screen.copy(query = query, list = list, toArchive = food)
            }.stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                // The query restored: an empty one would wipe the field, which is restored too.
                FoodsUiState(query = query.value),
            )

        fun search(query: String) {
            savedState[QUERY] = query
            // A food restored and not found by this search does not move a later list.
            screen.update { it.copy(revealId = null) }
        }

        /** A food that its form archived is offered back like one archived here. */
        fun offerUndo(food: ArchivedFood) =
            screen.update { it.copy(archived = UndoableItem(food.id, food.name), failures = 0) }

        fun askToArchive(food: Food) {
            savedState[ASKED] = food.id
        }

        fun dismissArchive() {
            savedState[ASKED] = null
        }

        fun confirmArchive() {
            // Taken at once: the sheet can be tapped again before it leaves the screen.
            val food = state.value.toArchive?.takeIf { it.id == asked.value } ?: return
            dismissArchive()
            write {
                repository.archive(food.id)
                screen.update { it.copy(archived = UndoableItem(food.id, food.name)) }
            }
        }

        fun undo(food: UndoableItem) {
            forget(food)
            write(
                // The message comes back, to try again, unless a newer one is there.
                onFailure = {
                    screen.update { it.copy(archived = it.archived ?: UndoableItem(food.id, food.name)) }
                },
            ) {
                repository.restore(food.id)
                screen.update { it.copy(revealId = food.id) }
            }
        }

        /** Takes the message of [food] away, unless a newer one has replaced it. */
        fun forget(food: UndoableItem) = screen.update { if (it.archived === food) it.copy(archived = null) else it }

        fun revealed() = screen.update { it.copy(revealId = null) }

        // Caught here, so that the failure of one query leaves the next one to be read.
        private fun read(query: String): Flow<FoodList> =
            repository
                .foods(query)
                .onEach(::forgetIfGone)
                .map<List<Food>, FoodList> { FoodList.Read(query, it) }
                .catch { cause ->
                    Log.e(TAG, "The foods cannot be read", cause)
                    emit(FoodList.Unreadable)
                }

        // A food gone meanwhile closes the sheet, which does not open on its own if the food comes back.
        private fun forgetIfGone(foods: List<Food>) {
            if (foods.none { it.id == asked.value }) dismissArchive()
        }

        // Whatever the repository throws, an unknown id included, is said rather than crash the app.
        private fun write(
            onFailure: () -> Unit = {},
            block: suspend () -> Unit,
        ) {
            viewModelScope.launch {
                try {
                    block()
                    screen.update { it.copy(failures = 0) }
                } catch (cause: CancellationException) {
                    throw cause
                } catch (cause: Exception) {
                    Log.e(TAG, "The food cannot be written", cause)
                    screen.update { it.copy(failures = it.failures + 1) }
                    onFailure()
                }
            }
        }
    }
