package io.github.tbltgr.lowcalc.core.data.backup

/** Far above the nesting and the number of keys of the format, which a later version may raise a little. */
private const val MAX_DEPTH = 64
private const val MAX_KEYS = 10_000

/**
 * One JSON text as RFC 8259 writes it, read from its start without being built in memory. Anything else throws an
 * [IllegalArgumentException], as does a key written twice: a lenient reader would guess what a file holds.
 */
internal class JsonScanner(
    private val text: String,
) {
    private var at = 0

    /** Reads an object and returns its keys, calling [value] to read the value of each. */
    fun members(value: (String) -> Unit): Set<String> {
        expect('{')
        val keys = mutableSetOf<String>()
        if (take('}')) return keys
        do {
            val key = string()
            require(keys.add(key) && keys.size <= MAX_KEYS) { "A key comes twice, or too many keys" }
            expect(':')
            value(key)
        } while (take(','))
        expect('}')
        return keys
    }

    fun elements(element: () -> Unit) {
        expect('[')
        if (take(']')) return
        do {
            element()
        } while (take(','))
        expect(']')
    }

    fun string(): String {
        expect('"')
        val string = StringBuilder()
        while (true) {
            when (val character = character()) {
                '"' -> {
                    return string.toString()
                }

                '\\' -> {
                    string.append(escaped())
                }

                else -> {
                    require(character >= ' ') { "A control character is not escaped" }
                    string.append(character)
                }
            }
        }
    }

    /** A number as it is written. Read by hand: the same on the phone as in the tests, whatever its length. */
    fun number(): String {
        next()
        val start = at
        optional('-')
        if (!optional('0')) digits()
        if (optional('.')) digits()
        if (optional('e') || optional('E')) {
            if (!optional('+')) optional('-')
            digits()
        }
        return text.substring(start, at)
    }

    fun takeNull(): Boolean = takeWord("null")

    /** Reads one value of any kind. */
    fun skip(depth: Int = 0) {
        require(depth < MAX_DEPTH) { "Nested too deeply" }
        when (next()) {
            '{' -> members { skip(depth + 1) }
            '[' -> elements { skip(depth + 1) }
            '"' -> string()
            else -> if (!takeNull() && !takeWord("true") && !takeWord("false")) number()
        }
    }

    /** Nothing but white space is left. */
    fun end() {
        skipSpaces()
        require(at == text.length) { "Text after the value" }
    }

    private fun skipSpaces() {
        while (at < text.length && text[at] in " \t\n\r") at++
    }

    /** The next character that is not white space, left in place. */
    private fun next(): Char {
        skipSpaces()
        require(at < text.length) { "The text is cut" }
        return text[at]
    }

    private fun take(expected: Char): Boolean = (next() == expected).also { if (it) at++ }

    private fun expect(expected: Char) = require(take(expected)) { "$expected expected at $at" }

    private fun takeWord(word: String): Boolean {
        next()
        return text.startsWith(word, at).also { if (it) at += word.length }
    }

    /** Takes [expected] only if it comes right here. */
    private fun optional(expected: Char): Boolean = (text.getOrNull(at) == expected).also { if (it) at++ }

    private fun digits() {
        val start = at
        while (text.getOrNull(at) in '0'..'9') at++
        require(at > start) { "A digit is expected at $at" }
    }

    private fun character(): Char {
        require(at < text.length) { "The text is cut" }
        return text[at++]
    }

    private fun escaped(): Char =
        when (character()) {
            '"' -> '"'
            '\\' -> '\\'
            '/' -> '/'
            'b' -> '\b'
            'f' -> '\u000C'
            'n' -> '\n'
            'r' -> '\r'
            't' -> '\t'
            'u' -> (0 until 4).fold(0) { code, _ -> code * 16 + hexDigit() }.toChar()
            else -> throw IllegalArgumentException("Unknown escape at $at")
        }

    private fun hexDigit(): Int {
        val digit = "0123456789abcdef".indexOf(character().lowercaseChar())
        require(digit >= 0) { "Not a hexadecimal digit at $at" }
        return digit
    }
}
