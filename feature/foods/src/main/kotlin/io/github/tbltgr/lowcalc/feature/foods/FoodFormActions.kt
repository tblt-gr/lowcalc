package io.github.tbltgr.lowcalc.feature.foods

import io.github.tbltgr.lowcalc.core.domain.nutrition.FoodBase
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient

/** What the form screen can ask. */
internal data class FoodFormActions(
    val onClose: () -> Unit = {},
    val onStay: () -> Unit = {},
    val onAbandon: () -> Unit = {},
    val onName: (String) -> Unit = {},
    val onNumber: (Nutrient, String) -> Unit = { _, _ -> },
    val onBase: (FoodBase) -> Unit = {},
    val onFreeSugar: (FreeSugarKind) -> Unit = {},
    val onSave: () -> Unit = {},
    val onCopy: (String) -> Unit = {},
    val onOpenTaken: () -> Unit = {},
    val onRestoreTaken: () -> Unit = {},
    val onAskToArchive: () -> Unit = {},
    val onConfirmArchive: () -> Unit = {},
    val onDismissArchive: () -> Unit = {},
    val onAttend: () -> Unit = {},
    val onScan: () -> Unit = {},
    val onCancelScan: () -> Unit = {},
    val onRestoreScanned: () -> Unit = {},
    val onDropForScanned: () -> Unit = {},
)
