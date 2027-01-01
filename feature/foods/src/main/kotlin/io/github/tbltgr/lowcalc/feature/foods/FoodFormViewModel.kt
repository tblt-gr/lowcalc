package io.github.tbltgr.lowcalc.feature.foods

import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.tbltgr.lowcalc.core.domain.food.FoodOrigin
import io.github.tbltgr.lowcalc.core.domain.food.FoodRepository
import io.github.tbltgr.lowcalc.core.domain.food.SaveFoodResult
import io.github.tbltgr.lowcalc.core.domain.food.isBarcode
import io.github.tbltgr.lowcalc.core.domain.nutrition.FoodBase
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient
import io.github.tbltgr.lowcalc.core.domain.scan.ProductCatalog
import io.github.tbltgr.lowcalc.core.domain.scan.isShopLabel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

// The arguments of the route.
private const val ID = "id"
private const val BARCODE = "barcode"
private const val SCAN = "scan"
private const val TAG = "FoodFormViewModel"

@HiltViewModel
class FoodFormViewModel
    @Inject
    constructor(
        private val repository: FoodRepository,
        catalog: ProductCatalog,
        private val savedState: SavedStateHandle,
    ) : ViewModel() {
        // What was kept is there at once: the fields, restored too, would take an empty form for a new value.
        private val form = MutableStateFlow(savedState.keptForm() ?: first())
        internal val state: StateFlow<FoodFormState> = form
        internal val scan = FoodScan(repository, catalog, viewModelScope, { form.value }, ::change)

        init {
            val kept = form.value
            when {
                kept.status == FormStatus.LOADING -> load()

                // What others may have changed is read again.
                else -> reread(kept)
            }
            // A lookup that the death of the process cut short.
            (kept.scanStep as? ScanStep.Reading)?.let { scan.resolve(it.code) }
        }

        internal fun name(text: String) = type { copy(name = text) }

        internal fun number(
            nutrient: Nutrient,
            text: String,
        ) = type { copy(numbers = numbers + (nutrient to text)) }

        /** A locked food keeps its base: nothing but that one can be chosen. */
        internal fun base(base: FoodBase) {
            val current = form.value
            if (current.locked && base != current.storedBase) return
            type { copy(base = base) }
        }

        /** The chosen kind, asked again, is cleared. */
        internal fun freeSugar(kind: FreeSugarKind) = type { copy(freeSugar = kind.takeIf { it != freeSugar }) }

        internal fun save() {
            val current = form.value
            if (!current.isIdle) return
            val first = current.errors().keys.minOrNull()
            if (first != null) {
                change { copy(tried = true, attention = first) }
                return
            }
            change { copy(tried = true, busy = true, barcodeTaken = null) }
            write(FormFailure.SAVE) {
                when (val result = repository.save(current.id, current.draft())) {
                    is SaveFoodResult.Saved -> {
                        change { copy(done = FormDone.Saved(result.id)) }
                    }

                    is SaveFoodResult.BarcodeTaken -> {
                        change { copy(busy = false, barcodeTaken = result.food, attention = FormTarget.BARCODE) }
                    }

                    SaveFoodResult.BaseLocked -> {
                        change { copy(busy = false, locked = true, attention = FormTarget.BASE) }
                    }
                }
            }
        }

        /** Makes the form that of a new food with the same values, under [name]. The stored one is untouched. */
        internal fun copy(name: String) {
            if (!form.value.isIdle) return
            change {
                copy(
                    id = null,
                    input = input.copy(name = name),
                    opened = null,
                    barcode = null,
                    openedBarcode = null,
                    scanMessage = null,
                    origin = FoodOrigin.MANUAL,
                    storedName = "",
                    storedBase = null,
                    archivable = false,
                    locked = false,
                    tried = false,
                    failure = null,
                    failures = 0,
                    barcodeTaken = null,
                    attention = null,
                )
            }
        }

        internal fun openTaken() {
            val food = form.value.barcodeTaken ?: return
            if (!form.value.isIdle) return
            // Gone from the form: on the way back, the next save asks again.
            change { copy(barcodeTaken = null, opens = food.id) }
        }

        internal fun restoreTaken() {
            val food = form.value.barcodeTaken ?: return
            if (!form.value.isIdle) return
            change { copy(busy = true) }
            write(FormFailure.OPERATION) {
                repository.restore(food.id)
                change { copy(busy = false, barcodeTaken = null, opens = food.id) }
            }
        }

        internal fun askToArchive() {
            if (form.value.isIdle && form.value.archivable) change { copy(asksArchive = true) }
        }

        internal fun dismissArchive() = change { copy(asksArchive = false) }

        internal fun confirmArchive() {
            val current = form.value
            // Taken at once: the sheet can be tapped again before it leaves the screen.
            val id = current.id?.takeIf { current.asksArchive } ?: return
            change { copy(asksArchive = false, busy = true) }
            write(FormFailure.OPERATION) {
                repository.archive(id)
                change { copy(done = FormDone.Archived(ArchivedFood(id, current.storedName))) }
            }
        }

        /** Leaves the form, at once when nothing would be lost, and once asked otherwise. Not while it writes. */
        internal fun leave() {
            val current = form.value
            if (current.busy || current.done != null) return
            change { if (changed) copy(asksLeave = true) else copy(done = FormDone.Left) }
        }

        internal fun stay() = change { copy(asksLeave = false) }

        internal fun abandon() {
            if (!form.value.asksLeave || form.value.done != null) return
            change { copy(asksLeave = false, done = FormDone.Left) }
        }

        internal fun attended() = change { copy(attention = null) }

        internal fun opened() = change { copy(opens = null) }

        private fun first(): FoodFormState {
            savedState.get<Long>(ID)?.let { return FoodFormState(id = it) }
            if (savedState.get<Boolean>(SCAN) == true) {
                return FoodFormState(
                    status = FormStatus.READY,
                    scanStep = ScanStep.Camera,
                    returnsFood = true,
                    firstScan = true,
                )
            }
            // A text that is no barcode would keep the food from ever being saved, with no field to mend.
            // The label of a shop is not one of a food.
            val barcode = savedState.get<String>(BARCODE)?.takeIf { isBarcode(it) && !isShopLabel(it) }
            return FoodFormState(status = FormStatus.READY, barcode = barcode, openedBarcode = barcode)
        }

        private fun load() {
            val id = savedState.get<Long>(ID) ?: return
            read {
                val food = repository.food(id)
                if (food == null) {
                    change { if (done == null) copy(status = FormStatus.GONE) else this }
                } else {
                    val locked = repository.isBaseLocked(id)
                    change { if (done == null) formOf(food, locked) else this }
                }
            }
        }

        private fun reread(kept: FoodFormState) {
            val barcode = kept.barcode.takeIf { savedState.saidBarcodeTaken }
            read {
                kept.id?.let { id ->
                    val locked = repository.isBaseLocked(id)
                    // Archived by this very form, maybe: it is not offered again.
                    val archivable = repository.food(id)?.let { it.archivedAt == null } == true
                    // Not those of a copy made meanwhile.
                    change {
                        if (this.id != id) return@change this
                        copy(locked = locked, archivable = archivable, asksArchive = asksArchive && archivable)
                    }
                }
                barcode?.let { code ->
                    val holder = repository.foodByBarcode(code)
                    change { copy(barcodeTaken = holder?.takeIf { it.id != id }) }
                }
            }
        }

        // Typed in a form that is read only: nothing comes over it later.
        private fun type(typed: FoodInput.() -> FoodInput) {
            if (form.value.status != FormStatus.READY) return
            change { copy(input = input.typed()) }
        }

        private fun change(transform: FoodFormState.() -> FoodFormState) {
            form.update(transform)
            // Left, archived or saved: no answer is awaited any more.
            if (form.value.done != null) scan.stop()
            savedState.keep(form.value)
        }

        private fun read(block: suspend () -> Unit) {
            viewModelScope.launch {
                try {
                    block()
                } catch (cause: CancellationException) {
                    throw cause
                } catch (cause: Exception) {
                    Log.e(TAG, "The food cannot be read", cause)
                    // A form already there stays: a save will say what fails.
                    change {
                        if (status == FormStatus.LOADING &&
                            done == null
                        ) {
                            copy(status = FormStatus.UNREADABLE)
                        } else {
                            this
                        }
                    }
                }
            }
        }

        // Whatever the repository throws, an unknown id included, is said rather than crash the app.
        private fun write(
            failure: FormFailure,
            block: suspend () -> Unit,
        ) {
            viewModelScope.launch {
                try {
                    block()
                    change { copy(failure = null, failures = 0) }
                } catch (cause: CancellationException) {
                    throw cause
                } catch (cause: Exception) {
                    Log.e(TAG, "The food cannot be written", cause)
                    change { copy(busy = false, failure = failure, failures = failures + 1) }
                }
            }
        }

        /** Ready for a write: read, with none under way, and not over. */
        private val FoodFormState.isIdle: Boolean
            get() = status == FormStatus.READY && !busy && done == null
    }
