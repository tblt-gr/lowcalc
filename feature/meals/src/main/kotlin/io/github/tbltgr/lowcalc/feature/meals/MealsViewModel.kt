package io.github.tbltgr.lowcalc.feature.meals

import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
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
        private val archived = MutableStateFlow<ArchivedMeal?>(null)
        private val failures = MutableStateFlow(0)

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
            combine(query, list, archived, failures, ::MealsUiState).stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                MealsUiState(query.value),
            )

        internal fun search(query: String) {
            savedState[QUERY] = query
        }

        internal fun archive(meal: ArchivedMeal) =
            write {
                repository.archive(meal.id)
                archived.value = meal
            }

        /** Restores [meal], that of the message tapped, even if another message has just taken its place. */
        internal fun undo(meal: ArchivedMeal) {
            closeUndo(meal)
            write { repository.restore(meal.id) }
        }

        internal fun closeUndo(meal: ArchivedMeal) {
            archived.compareAndSet(meal, null)
        }

        // Whatever the repository throws, an unknown id included, is said rather than crash the app.
        private fun write(block: suspend () -> Unit) {
            viewModelScope.launch {
                try {
                    block()
                    failures.value = 0
                } catch (cause: CancellationException) {
                    throw cause
                } catch (cause: Exception) {
                    Log.e(TAG, "The meal cannot be written", cause)
                    failures.update { it + 1 }
                }
            }
        }
    }
