package io.github.tbltgr.lowcalc.core.domain.text

import java.text.Normalizer

/** The accents left on their own by canonical decomposition. The marks of other scripts are not in this block. */
private val ACCENTS = Regex("[\\u0300-\\u036F]")

/** [name] as names are compared and searched: without case, accents, ligatures or extra spaces. */
fun normalizeName(name: String): String {
    // lowercase() does not depend on the language of the phone. It comes first, as it gives İ an accent.
    val plain =
        Normalizer
            .normalize(name.lowercase(), Normalizer.Form.NFD)
            .replace(ACCENTS, "")
            .replace("œ", "oe")
            .replace("æ", "ae")
            .replace('’', '\'')
    return plain
        .map { if (it.isWhitespace()) ' ' else it }
        .joinToString("")
        .split(' ')
        .filter { it.isNotEmpty() }
        .joinToString(" ")
}
