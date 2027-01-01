package io.github.tbltgr.lowcalc.core.domain.importing

import io.github.tbltgr.lowcalc.core.domain.food.FoodDraft

interface FoodImporter {
    /**
     * Creates one food per draft, all in one transaction, and changes no other. Throws, and adds nothing, when one
     * of them cannot be saved, such as for a barcode taken since the preview.
     *
     * The import starts once no other write holds the data. A coroutine cancelled before that, while it waits
     * included, adds nothing and throws. From then on a cancellation no longer stops it: it runs to its end, and
     * the function returns.
     */
    suspend fun import(drafts: List<FoodDraft>)
}
