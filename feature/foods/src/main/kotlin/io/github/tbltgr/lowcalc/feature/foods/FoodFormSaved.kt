package io.github.tbltgr.lowcalc.feature.foods

import androidx.lifecycle.SavedStateHandle
import io.github.tbltgr.lowcalc.core.domain.food.FoodOrigin
import io.github.tbltgr.lowcalc.core.domain.nutrition.FoodBase
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient

// Apart from the arguments of the route, "id" and "barcode", which the same handle holds.
private const val PREFIX = "form."
private const val READY = PREFIX + "ready"
private const val ID = PREFIX + "id"
private const val TYPED = PREFIX + "typed."
private const val OPENED = PREFIX + "opened."
private const val HAS_OPENED = PREFIX + "hasOpened"

// Under TYPED or OPENED.
private const val NAME = "name"
private const val BASE = "base"
private const val NUMBER = "number."
private const val FREE_SUGAR = "freeSugar"
private const val BARCODE = PREFIX + "barcode"
private const val ORIGIN = PREFIX + "origin"
private const val STORED_NAME = PREFIX + "storedName"
private const val STORED_BASE = PREFIX + "storedBase"
private const val ARCHIVABLE = PREFIX + "archivable"
private const val KEPT_SUGAR = PREFIX + "keptSugar"
private const val KEPT_FREE_SUGAR = PREFIX + "keptFreeSugar"
private const val LOCKED = PREFIX + "locked"
private const val TRIED = PREFIX + "tried"
private const val ASKS_ARCHIVE = PREFIX + "asksArchive"
private const val ASKS_LEAVE = PREFIX + "asksLeave"
private const val BARCODE_TAKEN = PREFIX + "barcodeTaken"
private const val HAS_FILLED = PREFIX + "hasFilled"
private const val FILLED = PREFIX + "filled."
private const val OPENED_BARCODE = PREFIX + "openedBarcode"
private const val SCANNING = PREFIX + "scanning"
private const val SCANNED_CODE = PREFIX + "scannedCode"
private const val SCAN_MESSAGE = PREFIX + "scanMessage"
private const val RETURNS_FOOD = PREFIX + "returnsFood"
private const val FIRST_SCAN = PREFIX + "firstScan"

/** Keeps what the user would lose with the process. Nothing until the food is read. */
internal fun SavedStateHandle.keep(form: FoodFormState) {
    if (form.status != FormStatus.READY) return
    this[ID] = form.id
    keep(TYPED, form.input)
    this[HAS_OPENED] = form.opened != null
    form.opened?.let { keep(OPENED, it) }
    this[BARCODE] = form.barcode
    this[ORIGIN] = form.origin
    this[STORED_NAME] = form.storedName
    this[STORED_BASE] = form.storedBase
    this[ARCHIVABLE] = form.archivable
    this[KEPT_SUGAR] = form.keptFreeSugar?.sugarText
    this[KEPT_FREE_SUGAR] = form.keptFreeSugar?.grams
    this[LOCKED] = form.locked
    this[TRIED] = form.tried
    this[ASKS_ARCHIVE] = form.asksArchive
    this[ASKS_LEAVE] = form.asksLeave
    this[BARCODE_TAKEN] = form.barcodeTaken != null
    this[OPENED_BARCODE] = form.openedBarcode
    this[HAS_FILLED] = form.filled != null
    form.filled?.let { keep(FILLED, it) }
    keep(form.scanStep)
    this[SCAN_MESSAGE] = form.scanMessage
    this[RETURNS_FOOD] = form.returnsFood
    this[FIRST_SCAN] = form.firstScan
    this[READY] = true
}

/** The form as it was kept, or null when there is none. */
internal fun SavedStateHandle.keptForm(): FoodFormState? {
    if (get<Boolean>(READY) != true) return null
    val keptSugar = get<String>(KEPT_SUGAR)
    val keptFreeSugar = get<Double>(KEPT_FREE_SUGAR)
    return FoodFormState(
        status = FormStatus.READY,
        id = get<Long>(ID),
        input = keptInput(TYPED),
        opened = if (get<Boolean>(HAS_OPENED) == true) keptInput(OPENED) else null,
        barcode = get<String>(BARCODE),
        origin = get<FoodOrigin>(ORIGIN) ?: FoodOrigin.MANUAL,
        storedName = get<String>(STORED_NAME).orEmpty(),
        storedBase = get<FoodBase>(STORED_BASE),
        archivable = get<Boolean>(ARCHIVABLE) == true,
        keptFreeSugar =
            if (keptSugar != null && keptFreeSugar != null) KeptFreeSugar(keptSugar, keptFreeSugar) else null,
        locked = get<Boolean>(LOCKED) == true,
        tried = get<Boolean>(TRIED) == true,
        asksArchive = get<Boolean>(ASKS_ARCHIVE) == true,
        asksLeave = get<Boolean>(ASKS_LEAVE) == true,
        openedBarcode = get<String>(OPENED_BARCODE),
        filled = if (get<Boolean>(HAS_FILLED) == true) keptInput(FILLED) else null,
        scanStep = keptScanStep(),
        scanMessage = get<ScanMessage>(SCAN_MESSAGE),
        returnsFood = get<Boolean>(RETURNS_FOOD) == true,
        firstScan = get<Boolean>(FIRST_SCAN) == true,
    )
}

// A code is looked for again: its lookup, or the sheet of its archived food, comes back from that.
private fun SavedStateHandle.keep(step: ScanStep?) {
    this[SCANNING] = step == ScanStep.Camera
    this[SCANNED_CODE] =
        when (step) {
            null, ScanStep.Camera -> null
            is ScanStep.Reading -> step.code
            is ScanStep.Searching -> step.code
            is ScanStep.Dropping -> step.food.barcode
            is ScanStep.Archived -> step.food.barcode
        }
}

private fun SavedStateHandle.keptScanStep(): ScanStep? =
    when {
        get<Boolean>(SCANNING) == true -> ScanStep.Camera
        else -> get<String>(SCANNED_CODE)?.let { ScanStep.Reading(it) }
    }

private fun SavedStateHandle.keep(
    under: String,
    input: FoodInput,
) {
    this[under + NAME] = input.name
    this[under + BASE] = input.base
    Nutrient.entries.forEach { this[under + NUMBER + it.name] = input.numbers[it] }
    this[under + FREE_SUGAR] = input.freeSugar
}

private fun SavedStateHandle.keptInput(under: String): FoodInput =
    FoodInput(
        name = get<String>(under + NAME).orEmpty(),
        base = get<FoodBase>(under + BASE) ?: FoodBase.G100,
        numbers =
            Nutrient.entries
                .mapNotNull { nutrient -> get<String>(under + NUMBER + nutrient.name)?.let { nutrient to it } }
                .toMap(),
        freeSugar = get<FreeSugarKind>(under + FREE_SUGAR),
    )

/** Whether the form said that another food has its barcode. */
internal val SavedStateHandle.saidBarcodeTaken: Boolean
    get() = get<Boolean>(BARCODE_TAKEN) == true
