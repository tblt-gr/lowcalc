package io.github.tbltgr.lowcalc.core.domain.food

import io.github.tbltgr.lowcalc.core.domain.isAbove
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrients

/** How the free sugar of a food was chosen. */
sealed interface FreeSugar {
    data object None : FreeSugar

    data object All : FreeSugar

    data class Value(
        val grams: Double,
    ) : FreeSugar
}

/** The choice that gives the stored values, or null when the free sugar is unknown. */
fun Nutrients.freeSugarChoice(): FreeSugar? {
    val freeSugar = this[Nutrient.FREE_SUGAR] ?: return null
    val sugar = this[Nutrient.SUGAR]
    return when {
        freeSugar == 0.0 -> FreeSugar.None
        sugar != null && !freeSugar.isAbove(sugar) && !sugar.isAbove(freeSugar) -> FreeSugar.All
        else -> FreeSugar.Value(freeSugar)
    }
}
