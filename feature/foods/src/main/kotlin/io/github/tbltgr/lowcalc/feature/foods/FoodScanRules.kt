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

/**
 * The label a shop prints for what it weighs is the number of no food. A new form keeps nothing of the code
 * scanned before it, neither that code nor what its product put. A stored food keeps its barcode.
 */
internal fun FoodFormState.labelled(label: String): FoodFormState {
    val kept =
        if (id != null) {
            this
        } else {
            emptied(
                label,
            ).copy(barcode = openedBarcode, barcodeTaken = barcodeTaken.takeIf { barcode == openedBarcode })
        }
    return kept.said(ScanMessage.SHOP_LABEL)
}

/** [code] kept and nothing typed changed, with the reason. */
private fun FoodFormState.unfilled(
    code: String,
    message: ScanMessage,
): FoodFormState = emptied(code).attached(code).said(message)

/**
 * The form without what the product of another code than [code] had put in it and nobody has changed since.
 * The base stays if it was chosen by hand, or if a figure is left, which was typed for it.
 */
private fun FoodFormState.emptied(code: String): FoodFormState {
    val put = filled?.takeIf { code != barcode } ?: return this
    val numbers = input.numbers.filterNot { (nutrient, text) -> put.numbers[nutrient] == text }
    val untouched = input.base == put.base && numbers.values.all(String::isBlank)
    return copy(
        input =
            input.copy(
                name = input.name.takeUnless { it == put.name }.orEmpty(),
                base = if (untouched) FoodInput().base else input.base,
                numbers = numbers,
            ),
        filled = null,
        origin = FoodOrigin.MANUAL,
    )
}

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
    val kept = emptied(product.barcode)
    // Found again without its name, the product keeps the one it had put.
    val put = FoodInput(name = product.name ?: kept.filled?.name.orEmpty(), base = product.base, numbers = numbers)
    return kept.attached(product.barcode).copy(
        input = put.copy(name = product.name ?: kept.input.name),
        filled = put,
        keptFreeSugar = null,
        origin = FoodOrigin.OFF,
        scanStep = null,
        firstScan = false,
        // The fields fill with no word: the code that brought them is read out.
        attention = FormTarget.BARCODE,
    )
}
