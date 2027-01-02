package io.github.tbltgr.lowcalc.feature.meals

import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.tbltgr.lowcalc.core.domain.food.Food
import io.github.tbltgr.lowcalc.core.domain.food.FoodRepository
import io.github.tbltgr.lowcalc.core.domain.meal.SavedMealRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

// The argument of the route.
private const val ID = "id"
private const val TAG = "ComposerViewModel"

@HiltViewModel
class ComposerViewModel
    @Inject
    constructor(
        private val meals: SavedMealRepository,
        private val foods: FoodRepository,
        private val savedState: SavedStateHandle,
    ) : ViewModel() {
        // What was kept is there at once: the fields, restored too, would take an empty one for a new value.
        private val composer = MutableStateFlow(savedState.keptComposer() ?: first())
        internal val state: StateFlow<ComposerState> = composer

        init {
            if (composer.value.status == ComposerStatus.LOADING) load()
            followFoods()
            composer.value.id?.let(::followMeal)
        }

        internal fun name(text: String) = type { copy(name = text) }

        internal fun quantity(
            key: Long,
            text: String,
        ) = type { line(key) { it.copy(quantity = text) } }

        internal fun increase(
            key: Long,
            step: Double,
        ) = type { stepped(key, step, up = true) }

        internal fun decrease(
            key: Long,
            step: Double,
        ) = type { stepped(key, step, up = false) }

        internal fun toggle(key: Long) = type { line(key) { it.copy(expanded = !it.expanded) } }

        internal fun remove(key: Long) = type { copy(lines = lines.filterNot { it.key == key }) }

        internal fun openPicker() {
            if (composer.value.isIdle) change { copy(picking = true) }
        }

        internal fun closePicker() = change { copy(picking = false) }

        /** Adds [food], chosen in the picker, which closes. Once: the row can be tapped again before it goes. */
        internal fun pick(food: Food) {
            if (!composer.value.picking || !composer.value.isIdle || food.isIncomplete) return
            change { copy(picking = false).adding(food.id, food) }
        }

        /** Adds the food that a scan ended on. */
        internal fun scanned(foodId: Long) = type { adding(foodId) }

        internal fun save() {
            val current = composer.value
            if (!current.isIdle) return
            val content = current.content
            val problem = content.firstProblem
            if (problem != null) {
                change { copy(tried = true, attention = problem) }
                return
            }
            // A line whose food is not read yet would be left out.
            if (content.lines.size < current.lines.size) return
            change { copy(tried = true, busy = true) }
            write(ComposerFailure.SAVE) {
                meals.save(current.id, current.draft)
                change { copy(done = ComposerDone.Saved) }
            }
        }

        internal fun askToArchive() {
            val current = composer.value
            if (current.isIdle && current.id != null && !current.archived) change { copy(asksArchive = true) }
        }

        internal fun dismissArchive() = change { copy(asksArchive = false) }

        internal fun confirmArchive() {
            val current = composer.value
            // Taken at once: the sheet can be tapped again before it leaves the screen.
            val id = current.id?.takeIf { current.asksArchive } ?: return
            change { copy(asksArchive = false, busy = true) }
            write(ComposerFailure.OPERATION) {
                meals.archive(id)
                change { copy(done = ComposerDone.Archived(ArchivedMeal(id, current.storedName))) }
            }
        }

        /** Leaves the composer, at once when nothing would be lost, and once asked otherwise. Not while it writes. */
        internal fun leave() {
            val current = composer.value
            if (current.busy || current.done != null) return
            val lost = current.changed && !current.gone
            change { if (lost) copy(asksLeave = true) else copy(done = ComposerDone.Left) }
        }

        internal fun stay() = change { copy(asksLeave = false) }

        internal fun abandon() {
            if (!composer.value.asksLeave || composer.value.done != null) return
            change { copy(asksLeave = false, done = ComposerDone.Left) }
        }

        internal fun attended() = change { copy(attention = null) }

        internal fun revealed() = change { copy(reveal = null) }

        private fun first(): ComposerState {
            val id = savedState.get<Long>(ID)
            return ComposerState(
                status = if (id == null) ComposerStatus.READY else ComposerStatus.LOADING,
                id = id,
            )
        }

        private fun load() {
            val id = composer.value.id ?: return
            viewModelScope.launch {
                try {
                    val meal = meals.meal(id)
                    change { if (meal == null) copy(status = ComposerStatus.GONE) else opened(meal) }
                } catch (cause: CancellationException) {
                    throw cause
                } catch (cause: Exception) {
                    unreadable(cause)
                }
            }
        }

        // The foods as they are stored: renamed, completed, archived or given another base meanwhile.
        private fun followFoods() {
            combine(
                foods.foods(),
                foods.archivedFoods(),
            ) { there, archived -> (there + archived).associateBy { it.id } }
                .onEach { read -> change { follow(read) } }
                .orUnreadable()
        }

        // Archived or removed while it is open, by a restored backup for instance.
        private fun followMeal(id: Long) {
            combine(meals.meals(), meals.archivedMeals()) { there, archived ->
                there.any { it.id == id } to archived.any { it.id == id }
            }.onEach { (there, archived) ->
                // Not what the composer writes itself, which closes it.
                if (composer.value.done != null) return@onEach
                change {
                    copy(gone = !there && !archived, archived = archived, asksArchive = asksArchive && !archived)
                }
            }.orUnreadable()
        }

        private fun <T> Flow<T>.orUnreadable() = catch { unreadable(it) }.launchIn(viewModelScope)

        // A composer already there stays: a save will say what fails.
        private fun unreadable(cause: Throwable) {
            Log.e(TAG, "The meal or its foods cannot be read", cause)
            change {
                if (shownStatus == ComposerStatus.LOADING) copy(status = ComposerStatus.UNREADABLE) else this
            }
        }

        // Typed or tapped in a composer that is read only: nothing comes over it later.
        private fun type(transform: ComposerState.() -> ComposerState) {
            val current = composer.value
            if (current.status != ComposerStatus.READY || current.done != null) return
            change(transform)
        }

        private fun change(transform: ComposerState.() -> ComposerState) {
            composer.update(transform)
            savedState.keep(composer.value)
        }

        // Whatever the repository throws, an unknown id included, is said rather than crash the app.
        private fun write(
            failure: ComposerFailure,
            block: suspend () -> Unit,
        ) {
            viewModelScope.launch {
                try {
                    block()
                    change { copy(failure = null, failures = 0) }
                } catch (cause: CancellationException) {
                    throw cause
                } catch (cause: Exception) {
                    Log.e(TAG, "The meal cannot be written", cause)
                    change { copy(busy = false, failure = failure, failures = failures + 1) }
                }
            }
        }
    }
