package io.github.tbltgr.lowcalc.feature.foods

import android.util.Log
import io.github.tbltgr.lowcalc.core.domain.food.Food
import io.github.tbltgr.lowcalc.core.domain.food.FoodRepository
import io.github.tbltgr.lowcalc.core.domain.scan.ProductCatalog
import io.github.tbltgr.lowcalc.core.domain.scan.isShopLabel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch

private const val TAG = "FoodScan"

/** The scan of a food form: from the camera to what the code read does to the form. */
internal class FoodScan(
    private val repository: FoodRepository,
    private val catalog: ProductCatalog,
    private val scope: CoroutineScope,
    private val form: () -> FoodFormState,
    private val change: (FoodFormState.() -> FoodFormState) -> Unit,
) {
    private var job: Job? = null

    /** Opens the camera. */
    fun start() {
        val current = form()
        if (current.status != FormStatus.READY || current.busy || current.done != null) return
        if (current.scanStep == null) change { copy(scanStep = ScanStep.Camera, scanMessage = null, failure = null) }
    }

    /** The answer of the camera, which has one only. */
    fun scanned(result: ScanResult) {
        if (form().scanStep != ScanStep.Camera) return
        when (result) {
            is ScanResult.Code -> read(result.code)
            ScanResult.Cancelled -> cancel()
            ScanResult.Refused -> change { said(ScanMessage.CAMERA_REFUSED) }
            ScanResult.Unavailable -> change { said(ScanMessage.NO_SCANNER) }
        }
    }

    /** Gives up the scan under way, not a restoration once asked. The first of the whole scan leaves the form. */
    fun cancel() {
        if (form().scanStep == null || form().busy) return
        stop()
        change { copy(scanStep = null, done = done ?: FormDone.Left.takeIf { firstScan }) }
    }

    /** Ends the lookup under way, if any. */
    fun stop() {
        job?.cancel()
    }

    /** Drops the changes of the form, once asked, and goes on with the known food. */
    fun drop() {
        val food = (form().scanStep as? ScanStep.Dropping)?.food ?: return
        // Taken at once, as a restoration.
        if (form().busy) return
        change { copy(busy = true) }
        launch { goOn(food) }
    }

    /** Restores the archived food of the code, then goes on as for any known one. */
    fun restore() {
        val food = (form().scanStep as? ScanStep.Archived)?.food ?: return
        // Taken at once: the sheet can be tapped again before it leaves the screen.
        if (form().busy) return
        change { copy(busy = true) }
        launch {
            repository.restore(food.id)
            open(food.copy(archivedAt = null))
        }
    }

    /** Looks for [code] among the foods, then in Open Food Facts. */
    fun resolve(code: String) {
        job =
            launch {
                val food = repository.foodByBarcode(code)
                when {
                    food == null -> {
                        change { copy(scanStep = ScanStep.Searching(code)) }
                        val lookup = catalog.lookUp(code)
                        // Cancelled as the answer came: it changes nothing.
                        ensureActive()
                        change { lookedUp(code, lookup) }
                    }

                    // The whole scan would end on the food, and lose what the form holds.
                    form().returnsFood && form().changed -> {
                        change { copy(scanStep = ScanStep.Dropping(food)) }
                    }

                    else -> {
                        goOn(food)
                    }
                }
            }
    }

    private fun read(code: String) {
        when {
            isShopLabel(code) -> {
                change { said(ScanMessage.SHOP_LABEL) }
            }

            form().id != null -> {
                change { attached(code).copy(scanStep = null, attention = FormTarget.BARCODE) }
            }

            else -> {
                change { copy(scanStep = ScanStep.Reading(code)) }
                resolve(code)
            }
        }
    }

    /** To a known food, which an archived one is once restored. */
    private suspend fun goOn(food: Food) {
        if (food.archivedAt != null) {
            change { copy(busy = false, scanStep = ScanStep.Archived(food)) }
        } else {
            open(food)
        }
    }

    /** Above the form of a new food; for the whole scan, the food itself, once it can be eaten. */
    private suspend fun open(food: Food) {
        when {
            !form().returnsFood -> {
                change { copy(busy = false, scanStep = null, opens = food.id) }
            }

            !food.isIncomplete -> {
                change { copy(busy = false, scanStep = null, done = FormDone.Known(food.id)) }
            }

            else -> {
                val locked = repository.isBaseLocked(food.id)
                change { formOf(food, locked).copy(returnsFood = true) }
            }
        }
    }

    // Whatever the repository or the catalog throws is said rather than crash the app.
    private fun launch(block: suspend CoroutineScope.() -> Unit): Job =
        scope.launch {
            try {
                block()
            } catch (cause: CancellationException) {
                throw cause
            } catch (cause: Exception) {
                Log.e(TAG, "The scanned code cannot be followed", cause)
                change {
                    copy(
                        busy = false,
                        scanStep = null,
                        firstScan = false,
                        failure = FormFailure.OPERATION,
                        failures = failures + 1,
                    )
                }
            }
        }
}
