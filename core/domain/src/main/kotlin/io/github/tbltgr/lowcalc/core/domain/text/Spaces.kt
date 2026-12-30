package io.github.tbltgr.lowcalc.core.domain.text

/** Unlike [isWhitespace], also true for the no-break spaces that French typography uses. */
internal fun Char.isAnySpace(): Boolean = isWhitespace() || Character.isSpaceChar(this)
