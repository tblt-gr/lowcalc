package io.github.tbltgr.lowcalc.core.domain.importing

/**
 * The lines of food of a CSV file in UTF-8, with or without a byte order mark, or why none can be read. A barcode
 * that is already taken is for [planImport] to reject.
 */
fun parseFoodCsv(content: ByteArray): CsvResult {
    if (content.size > MAX_CSV_BYTES) return CsvResult.TooBig
    val text =
        try {
            content.decodeToString(throwOnInvalidSequence = true)
        } catch (_: CharacterCodingException) {
            return CsvResult.NotUtf8
        }
    if ('\u0000' in text) {
        // UTF-16 without a byte order mark decodes: its first character has a zero byte.
        return if (content.take(2).contains(0)) CsvResult.NotUtf8 else CsvResult.Unreadable
    }
    return try {
        readLines(csvReader(text.removePrefix("\uFEFF")))
    } catch (_: MalformedCsv) {
        CsvResult.Unreadable
    }
}

private fun readLines(reader: CsvReader): CsvResult {
    var columns: Columns? = null
    var ignoredLines = 0
    val rows = ArrayList<CsvRow>()
    while (true) {
        val record = reader.next() ?: break
        val known = columns
        when {
            record.isBlank -> {
                ignoredLines++
            }

            known == null -> {
                when (val header = readHeader(record, reader.separator)) {
                    is Header.Refused -> return header.reason
                    is Header.Read -> columns = header.columns
                }
            }

            rows.size == MAX_CSV_FOODS -> {
                return CsvResult.TooBig
            }

            else -> {
                rows.add(known.row(record))
            }
        }
    }
    return if (columns == null) CsvResult.MissingColumns else CsvResult.Rows(rows, ignoredLines)
}
