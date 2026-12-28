package io.github.tbltgr.lowcalc.core.domain

/** Bounds are inclusive. NaN and the infinities are outside every range used here. */
internal fun requireWithin(
    field: String,
    value: Double,
    range: ClosedFloatingPointRange<Double>,
) = require(value in range) { "$field must be within $range, was $value" }
