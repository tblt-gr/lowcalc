package io.github.tbltgr.lowcalc.feature.meals

/** What the composer screen can ask. */
internal data class ComposerActions(
    val onClose: () -> Unit = {},
    val onStay: () -> Unit = {},
    val onAbandon: () -> Unit = {},
    val onName: (String) -> Unit = {},
    val line: LineActions = LineActions(),
    val onAddFood: () -> Unit = {},
    val onScan: () -> Unit = {},
    val onSave: () -> Unit = {},
    val onAskToArchive: () -> Unit = {},
    val onConfirmArchive: () -> Unit = {},
    val onDismissArchive: () -> Unit = {},
    val onAttend: () -> Unit = {},
    val onReveal: () -> Unit = {},
)

/** What a line can ask, each by its key. */
internal data class LineActions(
    val onQuantity: (Long, String) -> Unit = { _, _ -> },
    val onIncrease: (Long, Double) -> Unit = { _, _ -> },
    val onDecrease: (Long, Double) -> Unit = { _, _ -> },
    val onToggle: (Long) -> Unit = {},
    val onRemove: (Long) -> Unit = {},
)
