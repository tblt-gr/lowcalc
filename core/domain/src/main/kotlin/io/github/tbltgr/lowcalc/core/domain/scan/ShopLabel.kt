package io.github.tbltgr.lowcalc.core.domain.scan

/** An EAN-13, or a UPC read as one. An EAN-8 has no room for a weight. */
private const val SHOP_LABEL_LENGTH = 13

/**
 * Whether [code] is a label that a shop prints for what it weighs or cuts: 13 digits starting with 02 or 20
 * to 29. Its number may hold a weight or a price, so it does not identify a food.
 */
fun isShopLabel(code: String): Boolean =
    code.length == SHOP_LABEL_LENGTH && (code.startsWith("02") || code.startsWith("2"))
