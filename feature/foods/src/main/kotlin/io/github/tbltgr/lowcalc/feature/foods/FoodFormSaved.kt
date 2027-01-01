package io.github.tbltgr.lowcalc.feature.foods

import androidx.lifecycle.SavedStateHandle
import io.github.tbltgr.lowcalc.core.domain.food.FoodOrigin
import io.github.tbltgr.lowcalc.core.domain.nutrition.FoodBase
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient

// Apart from the arguments of the route, "id" and "barcode", which the same handle holds.
private const val PREFIX = "form."
private const val READY = PREFIX + "ready"
private const val ID = PREFIX + "id"
private const val NAME = PREFIX + "name"
private const val BASE = PREFIX + "base"
private const val NUMBER = PREFIX + "number."
private const val FREE_SUGAR = PREFIX + "freeSugar"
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
private const val BARCODE_TAKEN = PREFIX + "barcodeTaken"

/** Keeps what the user would lose with the process. Nothing until the food is read. */
internal fun SavedStateHandle.keep(form: FoodFormState) {
    if (form.status != FormStatus.READY) return
    this[ID] = form.id
    this[NAME] = form.input.name
    this[BASE] = form.input.base
    Nutrient.entries.forEach { this[NUMBER + it.name] = form.input.numbers[it] }
    this[FREE_SUGAR] = form.input.freeSugar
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
    this[BARCODE_TAKEN] = form.barcodeTaken != null
    this[READY] = true
}

/** The form as it was kept, or null when there is none. */
internal fun SavedStateHandle.keptForm(): FoodFormState? {
    if (get<Boolean>(READY) != true) return null
    val numbers =
        Nutrient.entries
            .mapNotNull { nutrient -> get<String>(NUMBER + nutrient.name)?.let { nutrient to it } }
            .toMap()
    val keptSugar = get<String>(KEPT_SUGAR)
    val keptFreeSugar = get<Double>(KEPT_FREE_SUGAR)
    return FoodFormState(
        status = FormStatus.READY,
        id = get<Long>(ID),
        input =
            FoodInput(
                name = get<String>(NAME).orEmpty(),
                base = get<FoodBase>(BASE) ?: FoodBase.G100,
                numbers = numbers,
                freeSugar = get<FreeSugarKind>(FREE_SUGAR),
            ),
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
    )
}

/** Whether the form said that another food has its barcode. */
internal val SavedStateHandle.saidBarcodeTaken: Boolean
    get() = get<Boolean>(BARCODE_TAKEN) == true
