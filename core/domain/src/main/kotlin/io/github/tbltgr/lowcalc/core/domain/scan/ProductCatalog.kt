package io.github.tbltgr.lowcalc.core.domain.scan

import io.github.tbltgr.lowcalc.core.domain.nutrition.FoodBase
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrients

/** A product read elsewhere, under the barcode asked for. It is not saved: the user completes it. */
data class ScannedProduct(
    val barcode: String,
    val name: String?,
    val base: FoodBase,
    val nutrients: Nutrients,
)

sealed interface ProductLookup {
    data class Found(
        val product: ScannedProduct,
    ) : ProductLookup

    data object NotFound : ProductLookup

    data object Offline : ProductLookup

    data object TimedOut : ProductLookup

    /** 429, 5xx, any other HTTP error, or a secure connection that cannot be made. */
    data object Unavailable : ProductLookup

    data object InvalidResponse : ProductLookup
}

interface ProductCatalog {
    suspend fun lookUp(barcode: String): ProductLookup
}
