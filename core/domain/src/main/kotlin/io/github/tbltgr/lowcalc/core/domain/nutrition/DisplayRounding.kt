package io.github.tbltgr.lowcalc.core.domain.nutrition

import io.github.tbltgr.lowcalc.core.domain.roundHalfUp

private const val SALT_STEPS_PER_GRAM = 10

/** [value] as it is displayed: salt to 0.1 g, everything else to a whole number. */
fun Nutrient.rounded(value: Double): Double = roundHalfUp(value, if (this == Nutrient.SALT) SALT_STEPS_PER_GRAM else 1)
