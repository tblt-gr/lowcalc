package io.github.tbltgr.lowcalc.feature.foods

import io.github.tbltgr.lowcalc.core.domain.food.Food

/** Where a scan under way is. */
internal sealed interface ScanStep {
    data object Camera : ScanStep

    /** Looking for the code among the foods. */
    data class Reading(
        val code: String,
    ) : ScanStep

    /** Asking Open Food Facts. */
    data class Searching(
        val code: String,
    ) : ScanStep

    /** The code is that of a food, and the form holds changes: asks to drop them. */
    data class Dropping(
        val food: Food,
    ) : ScanStep

    /** The food of the code is archived: asks to restore it. */
    data class Archived(
        val food: Food,
    ) : ScanStep
}

/** What the form says after a scan that did not fill it. */
internal enum class ScanMessage {
    SHOP_LABEL,
    NOT_FOUND,
    OFFLINE,
    TIMED_OUT,
    UNAVAILABLE,
    INVALID_RESPONSE,
    CAMERA_REFUSED,
    NO_SCANNER,
}
