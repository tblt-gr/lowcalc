package io.github.tbltgr.lowcalc.core.domain.importing

/** Far more columns than a spreadsheet adds by itself. No cell beyond them is kept, so that memory stays small. */
private const val MAX_CELLS = 1_000

private const val QUOTE = '"'

/** One line of a CSV file, or several when a quoted cell has line breaks. */
internal class CsvRecord(
    /** The number of its first line. */
    val line: Int,
    /** The cells, trimmed, up to the last one that is not empty. */
    val cells: List<String>,
    /** How many cells the record has, the empty ones included. */
    val width: Int,
    /** A cell beyond [MAX_CELLS] is not empty. */
    val overflows: Boolean,
) {
    val isBlank: Boolean
        get() = cells.isEmpty() && !overflows
}

/** A quoted cell that never closes, or that is followed by something else than the end of its cell. */
internal class MalformedCsv : Exception()

/**
 * Reads [text] record by record, from [position] on. A line ends with LF, CRLF or CR. A cell that starts with a
 * quote is quoted: `""` stands for a quote, and it may hold separators and line breaks. Any other quote is kept.
 */
internal class CsvReader(
    private val text: String,
    private val separator: Char,
    private var position: Int,
    private var line: Int,
) {
    /** The next record, or null after the last one. */
    fun next(): CsvRecord? {
        if (position >= text.length) return null
        val start = line
        val cells = ArrayList<String>()
        var width = 0
        var overflows = false
        do {
            val cell = cell().trim()
            if (cell.isNotEmpty()) {
                if (width < MAX_CELLS) {
                    while (cells.size < width) cells.add("")
                    cells.add(cell)
                } else {
                    overflows = true
                }
            }
            width++
        } while (separatorFollows())
        return CsvRecord(start, cells, width, overflows)
    }

    private fun cell(): String {
        if (text.getOrNull(position) == QUOTE) return quotedCell()
        val start = position
        while (!isCellEnd(position)) position++
        return text.substring(start, position)
    }

    private fun quotedCell(): String {
        val cell = StringBuilder()
        position++
        while (true) {
            val char = text.getOrNull(position++) ?: throw MalformedCsv()
            if (char == QUOTE) {
                if (text.getOrNull(position) != QUOTE) break
                position++
            } else if (char == '\n' || (char == '\r' && text.getOrNull(position) != '\n')) {
                line++
            }
            cell.append(char)
        }
        if (!isCellEnd(position)) throw MalformedCsv()
        return cell.toString()
    }

    private fun isCellEnd(index: Int): Boolean {
        val char = text.getOrNull(index) ?: return true
        return char == separator || char == '\n' || char == '\r'
    }

    /** Moves past the separator, or past the end of the line when there is none. */
    private fun separatorFollows(): Boolean {
        val char = text.getOrNull(position) ?: return false
        position++
        if (char == separator) return true
        if (char == '\r' && text.getOrNull(position) == '\n') position++
        line++
        return false
    }
}

/** `sep=;`, which a spreadsheet writes above the column names to say how it split them. */
private val SEPARATOR_HINT = Regex("\"?sep=.\"?[;,]*", RegexOption.IGNORE_CASE)

/** What a line of column names cannot be made of alone. */
private const val NOT_A_NAME = ";,\""

/**
 * A reader of the file [text] from its column names on, or from the empty lines above them. The separator is the
 * one the column names use, `;` or `,`.
 */
internal fun csvReader(text: String): CsvReader {
    val firstEnd = text.indexOfAny(charArrayOf('\n', '\r')).let { if (it < 0) text.length else it }
    val first = text.substring(0, firstEnd).trim()
    if (!SEPARATOR_HINT.matches(first)) return CsvReader(text, separatorOf(text, 0), position = 0, line = 1)
    val next = firstEnd + if (text.startsWith("\r\n", firstEnd)) 2 else 1
    val start = next.coerceAtMost(text.length)
    return CsvReader(text, separatorOf(text, start), start, line = 2)
}

/** The first `;` or `,` outside quotes on the first line, from [start] on, that has a name. */
private fun separatorOf(
    text: String,
    start: Int,
): Char {
    var name = start
    while (name < text.length && (text[name].isWhitespace() || text[name] in NOT_A_NAME)) name++
    var index = name
    while (index > start && text[index - 1] != '\n' && text[index - 1] != '\r') index--
    var quoted = false
    while (index < text.length) {
        val char = text[index++]
        if (char == QUOTE) quoted = !quoted
        if (!quoted && (char == ';' || char == ',')) return char
        if (!quoted && (char == '\n' || char == '\r')) break
    }
    return ';'
}
