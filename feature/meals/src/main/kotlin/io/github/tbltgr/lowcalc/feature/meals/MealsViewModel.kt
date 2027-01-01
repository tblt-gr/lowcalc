package io.github.tbltgr.lowcalc.feature.meals

import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.tbltgr.lowcalc.core.designsystem.component.UndoableItem
import io.github.tbltgr.lowcalc.core.domain.meal.SavedMeal
import io.github.tbltgr.lowcalc.core.domain.meal.SavedMealRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
private const val TAG = "MealsViewModel"
private const val QUERY = "query"

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class MealsViewModel
    @Inject
    constructor(
        private val repository: SavedMealRepository,
        private val savedState: SavedStateHandle,
    ) : ViewModel() {
        private val query = savedState.getStateFlow(QUERY, "")

        // What the screen holds besides the query and the list, which [state] sets over it.
        private val screen = MutableStateFlow(MealsUiState())

        // A failure is caught for each search: the next one, or coming back to the screen, reads again.
        private val list =
            query.flatMapLatest { asked ->
                repository
                    .meals(asked)
                    .map<List<SavedMeal>, MealList> { meals -> MealList.Loaded(asked, meals.map { it.toRow() }) }
                    .catch { cause ->
                        Log.e(TAG, "The meals cannot be read", cause)
                        emit(MealList.Unreadable)
                    }
            }

        internal val state: StateFlow<MealsUiState> =
            combine(query, list, screen) { query, list, screen -> screen.copy(query = query, list = list) }
                .stateIn(
                    viewModelScope,
                    SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                    // The query restored: an empty one would wipe the field, which is restored too.
                    MealsUiState(query = query.value),
                )

        internal fun search(query: String) {
            savedState[QUERY] = query
            // A meal restored and not found by this search does not move a later list.
            screen.update { it.copy(revealId = null) }
        }

        /** A meal that the composer archived is offered back like one archived here. */
        internal fun offerUndo(meal: ArchivedMeal) =
            screen.update { it.copy(archived = UndoableItem(meal.id, meal.name), failures = 0) }

        internal fun archive(
            id: Long,
            name: String,
        ) = write {
            repository.archive(id)
            screen.update { it.copy(archived = UndoableItem(id, name)) }
        }

        /** Restores [meal], that of the message tapped, even if another message has just taken its place. */
        internal fun undo(meal: UndoableItem) {
            forget(meal)
            write(
                // The message comes back, to try again, unless a newer one is there.
                onFailure = { screen.update { it.copy(archived = it.archived ?: UndoableItem(meal.id, meal.name)) } },
            ) {
                repository.restore(meal.id)
                screen.update { it.copy(revealId = meal.id) }
            }
        }

        /** Takes the message of [meal] away, unless a newer one has replaced it. */
        internal fun forget(meal: UndoableItem) =
            screen.update { if (it.archived === meal) it.copy(archived = null) else it }

        internal fun revealed() = screen.update { it.copy(revealId = null) }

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
                    Log.e(TAG, "The meal cannot be written", cause)
                    screen.update { it.copy(failures = it.failures + 1) }
                    onFailure()
                }
            }
        }
    }
