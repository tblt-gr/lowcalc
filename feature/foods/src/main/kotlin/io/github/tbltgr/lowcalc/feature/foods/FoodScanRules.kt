package io.github.tbltgr.lowcalc.feature.foods

import io.github.tbltgr.lowcalc.core.domain.food.FoodOrigin
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient
import io.github.tbltgr.lowcalc.core.domain.scan.ProductLookup
import io.github.tbltgr.lowcalc.core.domain.scan.ScannedProduct
import io.github.tbltgr.lowcalc.core.domain.text.editableDecimal

/** What the answer about [code] does to the form. */
internal fun FoodFormState.lookedUp(
    code: String,
    lookup: ProductLookup,
): FoodFormState =
    when (lookup) {
        is ProductLookup.Found -> filledWith(lookup.product)
        ProductLookup.NotFound -> unfilled(code, ScanMessage.NOT_FOUND)
        ProductLookup.Offline -> unfilled(code, ScanMessage.OFFLINE)
        ProductLookup.TimedOut -> unfilled(code, ScanMessage.TIMED_OUT)
        ProductLookup.Unavailable -> unfilled(code, ScanMessage.UNAVAILABLE)
        ProductLookup.InvalidResponse -> unfilled(code, ScanMessage.INVALID_RESPONSE)
    }

/** The form given [code]: the one said to be taken, if any, is no longer its own. */
internal fun FoodFormState.attached(code: String): FoodFormState =
    copy(barcode = code, barcodeTaken = barcodeTaken.takeIf { code == barcode })

/** [code] kept and nothing typed changed, with the reason. */
private fun FoodFormState.unfilled(
    code: String,
    message: ScanMessage,
): FoodFormState = attached(code).said(message)

/** The scan is over, with something to say. */
internal fun FoodFormState.said(message: ScanMessage): FoodFormState =
    copy(scanStep = null, firstScan = false, scanMessage = message, attention = FormTarget.SCAN)

/**
 * The base and every value become those of [product], its unknown ones empty and the free sugar not chosen,
 * which is never deduced: no typed value stays under another base. A typed name stays when it has none.
 */
private fun FoodFormState.filledWith(product: ScannedProduct): FoodFormState {
    val numbers =
        Nutrient.entries
            .filter { it != Nutrient.FREE_SUGAR }
            .mapNotNull { nutrient -> product.nutrients[nutrient]?.let { nutrient to editableDecimal(it) } }
            .toMap()
    return attached(product.barcode).copy(
        input = FoodInput(name = product.name ?: input.name, base = product.base, numbers = numbers),
        keptFreeSugar = null,
        origin = FoodOrigin.OFF,
        scanStep = null,
        firstScan = false,
    )
}
