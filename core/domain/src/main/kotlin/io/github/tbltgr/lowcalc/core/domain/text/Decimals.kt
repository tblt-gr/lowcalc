package io.github.tbltgr.lowcalc.core.domain.text

/**
 * ASCII digits with at most one separator. At least one digit is checked apart. The second run of digits needs
 * the separator: two runs side by side would make a long invalid input quadratic.
 */
private val DECIMAL = Regex("[0-9]*(?:[.,][0-9]*)?")

sealed interface DecimalInput {
    data object Empty : DecimalInput

    data class Number(
        val value: Double,
    ) : DecimalInput

    data object Invalid : DecimalInput
}

/**
 * What a number field holds. A comma and a point are both accepted, and a digit is needed on one side of it
 * only: "5," and ",5" are what is on screen while a number is typed.
 */
fun parseDecimal(text: String): DecimalInput {
    val typed = text.trim { it.isAnySpace() }
    if (typed.isEmpty()) return DecimalInput.Empty
    val value =
        typed
            .takeIf { DECIMAL.matches(it) }
            ?.replace(',', '.')
            ?.toDoubleOrNull()
            ?.takeIf { it.isFinite() }
    return if (value == null) DecimalInput.Invalid else DecimalInput.Number(value)
}

/** [value] as a number field shows it, for [parseDecimal] to read back without loss. */
fun editableDecimal(value: Double): String {
    require(value.isFinite() && value >= 0) { "value must be finite and not negative, was $value" }
    // BigDecimal writes every size without an exponent.
    return value
        .toBigDecimal()
        .stripTrailingZeros()
        .toPlainString()
        .replace('.', ',')
}
