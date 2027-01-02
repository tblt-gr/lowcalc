package io.github.tbltgr.lowcalc.core.domain.goal

private const val PERCENT_DIGITS = 2

/** The percentage a finite [fraction] stands for: 0.29 gives 29.0. */
fun percentOf(fraction: Double): Double =
    // The point is moved in decimal: in binary, 0.29 times 100 is 28.999999999999996.
    fraction.toBigDecimal().movePointRight(PERCENT_DIGITS).toDouble()

/** The fraction a finite [percent] stands for: 29 gives 0.29. */
fun fractionOf(percent: Double): Double = percent.toBigDecimal().movePointLeft(PERCENT_DIGITS).toDouble()
