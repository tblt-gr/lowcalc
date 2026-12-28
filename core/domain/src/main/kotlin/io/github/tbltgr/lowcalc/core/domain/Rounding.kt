package io.github.tbltgr.lowcalc.core.domain

import kotlin.math.floor

/** The multiple of [step] nearest to [x], halves rounded up. The only rounding of the domain. */
internal fun roundToStep(
    x: Double,
    step: Int,
): Int = (floor(x / step + 0.5) * step).toInt()
