package io.github.tbltgr.lowcalc.core.domain.nutrition

/** [value] is null when there are foods and none of them has a known value. */
data class NutrientTotal(
    val value: Double?,
    val unknownCount: Int,
)

fun Iterable<Nutrients>.total(nutrient: Nutrient): NutrientTotal {
    val amounts = map { it[nutrient] }
    val known = amounts.filterNotNull()
    return NutrientTotal(
        value = if (known.isEmpty() && amounts.isNotEmpty()) null else known.sum(),
        unknownCount = amounts.size - known.size,
    )
}
