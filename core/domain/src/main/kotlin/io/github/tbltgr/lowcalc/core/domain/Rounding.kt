package io.github.tbltgr.lowcalc.core.domain

import kotlin.math.floor

/** Binary floating point can hold an exact half just below it: 2.0 x 116.25 gives 232.49999999999997. */
private const val HALF_TOLERANCE = 1e-9

/** The multiple of [step] nearest to [x], halves rounded up. The only rounding of the domain. */
internal fun roundToStep(
    x: Double,
    step: Int,
): Int = (floor(x / step + 0.5 + HALF_TOLERANCE) * step).toInt()
