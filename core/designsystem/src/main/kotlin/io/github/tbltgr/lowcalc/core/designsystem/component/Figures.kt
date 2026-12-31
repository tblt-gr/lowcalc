package io.github.tbltgr.lowcalc.core.designsystem.component

import java.math.BigDecimal
import java.math.RoundingMode

private const val UNKNOWN = "–"
private const val GROUP_SEPARATOR = "\u202F"
private const val GROUP_SIZE = 3

/**
 * [value] as written in French: a comma, and a narrow no-break space between thousands. The value
 * is expected to be rounded already, to at most [decimals] places; that many are written.
 * A value that is unknown, or not a number, is a dash, never a zero.
 */
fun formatFigure(
    value: Double?,
    decimals: Int = 0,
): String {
    if (value == null || !value.isFinite()) return UNKNOWN
    // A BigDecimal has no negative zero, and toPlainString no locale.
    val plain = BigDecimal.valueOf(value).setScale(decimals, RoundingMode.HALF_UP).toPlainString()
    val integer = plain.substringBefore('.')
    val digits = integer.removePrefix("-")
    val grouped =
        digits
            .reversed()
            .chunked(GROUP_SIZE)
            .joinToString(GROUP_SEPARATOR)
            .reversed()
    val sign = if (integer.startsWith('-')) "-" else ""
    val fraction = plain.substringAfter('.', missingDelimiterValue = "")
    return sign + grouped + if (fraction.isEmpty()) "" else ",$fraction"
}
