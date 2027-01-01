package io.github.tbltgr.lowcalc.core.domain

import kotlin.math.floor

/**
 * Binary floating point can hold an exact half just below it, 2.0 x 116.25 gives 232.49999999999997, or a sum
 * just above the bound it equals, 94.9 + 0.2 + 4.9 gives 100.00000000000001.
 * Backups of version 1 depend on it: never lower it.
 */
private const val TOLERANCE = 1e-9

/** From 2^52 on a double has no fraction left to round. */
private const val NO_FRACTION = 4_503_599_627_370_496.0

/** Greater than [bound] by more than what binary floating point adds or loses. */
internal fun Double.isAbove(bound: Double): Boolean = this > bound + TOLERANCE

/** [x] to the nearest multiple of 1 / [perUnit], halves rounded up. The only rounding of the domain. */
internal fun roundHalfUp(
    x: Double,
    perUnit: Int = 1,
): Double = if (x < NO_FRACTION) floor(x * perUnit + 0.5 + TOLERANCE) / perUnit else x

/** The multiple of [step] nearest to [x], halves rounded up. */
internal fun roundToStep(
    x: Double,
    step: Int,
): Int = (roundHalfUp(x / step) * step).toInt()
