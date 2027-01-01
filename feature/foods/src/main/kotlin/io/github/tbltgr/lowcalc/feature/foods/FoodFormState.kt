package io.github.tbltgr.lowcalc.feature.foods

import io.github.tbltgr.lowcalc.core.domain.food.Food
import io.github.tbltgr.lowcalc.core.domain.food.FoodOrigin
import io.github.tbltgr.lowcalc.core.domain.nutrition.FoodBase
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient

internal enum class FreeSugarKind { NONE, ALL, VALUE }

/** The places of the form that can be wrong or have something to say, from top to bottom. */
internal enum class FormTarget {
    SCAN,
    NAME,
    BARCODE,
    BASE,
    ENERGY,
    PROTEIN,
    CARBS,
    FAT,
    FIBER,
    SALT,
    SUGAR,
    FREE_SUGAR,
    FREE_SUGAR_VALUE,
}

/** The field of [nutrient]; that of the free sugar is the one of its "Valeur". */
internal val Nutrient.target: FormTarget
    get() =
        when (this) {
            Nutrient.ENERGY -> FormTarget.ENERGY
            Nutrient.PROTEIN -> FormTarget.PROTEIN
            Nutrient.CARBS -> FormTarget.CARBS
            Nutrient.FAT -> FormTarget.FAT
            Nutrient.FIBER -> FormTarget.FIBER
            Nutrient.SALT -> FormTarget.SALT
            Nutrient.SUGAR -> FormTarget.SUGAR
            Nutrient.FREE_SUGAR -> FormTarget.FREE_SUGAR_VALUE
        }

/** What the form holds, as typed. */
internal data class FoodInput(
    val name: String = "",
    val base: FoodBase = FoodBase.G100,
    /** The text of each number field. That of the free sugar counts for [FreeSugarKind.VALUE] only. */
    val numbers: Map<Nutrient, String> = emptyMap(),
    val freeSugar: FreeSugarKind? = null,
) {
    fun number(nutrient: Nutrient): String = numbers[nutrient].orEmpty()
}

/**
 * The free sugar of a food read as "Tout", with the total sugar it came with: the two may differ by what
 * binary floating point adds, and an untouched food is written back as it was.
 */
internal data class KeptFreeSugar(
    val sugarText: String,
    val grams: Double,
)

internal enum class FormStatus { LOADING, READY, GONE, UNREADABLE }

internal enum class FormFailure { SAVE, OPERATION }

/** What ends the form: the screen then closes. */
internal sealed interface FormDone {
    data class Saved(
        val id: Long,
    ) : FormDone

    /** A stored food that a scan ends on, with nothing written. */
    data class Known(
        val id: Long,
    ) : FormDone

    /** Left without anything being written. */
    data object Left : FormDone

    data class Archived(
        val food: ArchivedFood,
    ) : FormDone
}

/** A food archived from its form, for the list to offer to undo. */
data class ArchivedFood(
    val id: Long,
    val name: String,
)

internal data class FoodFormState(
    val status: FormStatus = FormStatus.LOADING,
    /** Null for a food that is not stored yet. */
    val id: Long? = null,
    val input: FoodInput = FoodInput(),
    /** What the form opened with; null for a copy, which holds from the start what nothing else has. */
    val opened: FoodInput? = FoodInput(),
    val barcode: String? = null,
    /** The barcode the form opened with. */
    val openedBarcode: String? = null,
    val origin: FoodOrigin = FoodOrigin.MANUAL,
    /** The name and the base the food is stored with. */
    val storedName: String = "",
    val storedBase: FoodBase? = null,
    val archivable: Boolean = false,
    val keptFreeSugar: KeptFreeSugar? = null,
    /** A saved meal uses the food: it keeps [storedBase]. */
    val locked: Boolean = false,
    /** A save has been asked: the errors show. */
    val tried: Boolean = false,
    val asksArchive: Boolean = false,
    /** The form is being left with changes. */
    val asksLeave: Boolean = false,
    /** A write is under way. */
    val busy: Boolean = false,
    val failure: FormFailure? = null,
    /** Failed writes since the last one that succeeded. */
    val failures: Int = 0,
    /** The food that has the barcode of this one. */
    val barcodeTaken: Food? = null,
    /** To be given the focus, once. */
    val attention: FormTarget? = null,
    val done: FormDone? = null,
    /** A food to open above this form, once. */
    val opens: Long? = null,
    /** What the product found by a scan put in the fields, to take back if another code follows. */
    val filled: FoodInput? = null,
    val scanStep: ScanStep? = null,
    val scanMessage: ScanMessage? = null,
    /** The form of the whole scan: it ends on a food, which it gives back. */
    val returnsFood: Boolean = false,
    /** Of that form, until its first scan has led somewhere: cancelled, it leaves. */
    val firstScan: Boolean = false,
)
