package io.github.tbltgr.lowcalc.core.domain.text

/**
 * The longest name of a food or of a meal, in UTF-16 units, as it is stored.
 * Backups of version 1 depend on it: never lower it.
 */
const val MAX_NAME_LENGTH = 200

/**
 * [name] as it is stored: without what the database would change or drop, U+FEFF, U+FFFE, U+FFFF and lone
 * surrogates, then trimmed. A name that is empty once stored is blank.
 * Backups of version 1 depend on it: it may remove less, never more.
 */
fun storedName(name: String): String {
    val kept = StringBuilder()
    for (codePoint in name.codePoints()) {
        if (!codePoint.isNeverStored()) kept.appendCodePoint(codePoint)
    }
    return kept.toString().trim()
}

/** A code point that is a surrogate is a lone one: a pair is read as the character that it makes. */
internal fun Int.isNeverStored(): Boolean =
    this == 0xFEFF || this == 0xFFFE || this == 0xFFFF || this in Char.MIN_SURROGATE.code..Char.MAX_SURROGATE.code
