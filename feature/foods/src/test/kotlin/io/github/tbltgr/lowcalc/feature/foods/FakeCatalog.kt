package io.github.tbltgr.lowcalc.feature.foods

import io.github.tbltgr.lowcalc.core.domain.scan.ProductCatalog
import io.github.tbltgr.lowcalc.core.domain.scan.ProductLookup
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred

/** Answers [answer] to every code, once [gate] lets it. */
internal class FakeCatalog(
    var answer: ProductLookup = ProductLookup.NotFound,
) : ProductCatalog {
    val asked = mutableListOf<String>()
    var gate: CompletableDeferred<Unit>? = null
    var failure: Throwable? = null

    /** Lookups cancelled while they waited. */
    var cancelled = 0

    override suspend fun lookUp(barcode: String): ProductLookup {
        asked += barcode
        try {
            gate?.await()
        } catch (cause: CancellationException) {
            cancelled++
            throw cause
        }
        failure?.let { throw it }
        return answer
    }
}
