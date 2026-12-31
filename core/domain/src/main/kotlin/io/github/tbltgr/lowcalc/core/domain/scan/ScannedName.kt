package io.github.tbltgr.lowcalc.core.domain.scan

import java.text.BreakIterator

private const val MAX_NAME_LENGTH = 200

/** Control and format characters, separators, and code points that stand for no character. */
private val INVISIBLE_TYPES =
    setOf(
        Character.CONTROL,
        Character.FORMAT,
        Character.SURROGATE,
        Character.PRIVATE_USE,
        Character.SPACE_SEPARATOR,
        Character.LINE_SEPARATOR,
        Character.PARAGRAPH_SEPARATOR,
    ).map { it.toInt() }.toSet()

/** Shown blank although Unicode files them under letters, marks or symbols. */
private val BLANKS = setOf(0x034F, 0x115F, 0x1160, 0x17B4, 0x17B5, 0x2800, 0x3164, 0xFFA0)

/** A mark sits on another character: alone, there is nothing to see. */
private val MARK_TYPES =
    setOf(
        Character.NON_SPACING_MARK,
        Character.ENCLOSING_MARK,
        Character.COMBINING_SPACING_MARK,
    ).map { it.toInt() }.toSet()

/**
 * [name] as a product read elsewhere can be shown: each run of blank or invisible characters is one space, and
 * it has [MAX_NAME_LENGTH] characters at most. Null when nothing of it would be seen.
 */
fun cleanProductName(name: String): String? {
    val spaced = StringBuilder()
    for (codePoint in name.codePoints()) {
        if (Character.getType(codePoint) !in INVISIBLE_TYPES && codePoint !in BLANKS) {
            spaced.appendCodePoint(codePoint)
        } else if (spaced.isNotEmpty() && spaced.last() != ' ') {
            spaced.append(' ')
        }
    }
    val cleaned = spaced.toString().cutAt(MAX_NAME_LENGTH).trimEnd()
    return cleaned.takeIf { shown -> shown.codePoints().anyMatch { it != ' '.code && it.isNoMark() } }
}

private fun Int.isNoMark() = Character.getType(this) !in MARK_TYPES

/** At most [length] long, cut between two characters as they are seen, not inside one. */
private fun String.cutAt(length: Int): String {
    if (this.length <= length) return this
    val characters = BreakIterator.getCharacterInstance()
    characters.setText(this)
    return substring(0, characters.preceding(length + 1))
}
