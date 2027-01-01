package io.github.tbltgr.lowcalc.core.domain.importing

import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient
import io.github.tbltgr.lowcalc.core.domain.scan.cleanProductName
import io.github.tbltgr.lowcalc.core.domain.text.MAX_NAME_LENGTH
import io.github.tbltgr.lowcalc.core.domain.text.storedName

/** The columns a file can have, named as its first line names them. */
internal enum class Column(
    val title: String,
    val nutrient: Nutrient? = null,
) {
    NAME("nom"),
    BASE("base"),
    ENERGY("energie_kcal", Nutrient.ENERGY),
    PROTEIN("proteines_g", Nutrient.PROTEIN),
    CARBS("glucides_g", Nutrient.CARBS),
    FAT("lipides_g", Nutrient.FAT),
    FIBER("fibres_g", Nutrient.FIBER),
    SALT("sel_g", Nutrient.SALT),
    SUGAR("sucre_g", Nutrient.SUGAR),
    FREE_SUGAR("sucre_libre_g", Nutrient.FREE_SUGAR),
    BARCODE("code_barres"),
}

internal sealed interface Header {
    data class Read(
        val columns: Columns,
    ) : Header

    data class Refused(
        val reason: CsvResult.Refused,
    ) : Header
}

internal fun readHeader(record: CsvRecord): Header {
    val columns = record.cells.map { cell -> storedName(cell).lowercase() }
    val known = columns.map { title -> Column.entries.find { it.title == title } }
    // Nothing known: this is no line of column names, rather than one with a wrong one.
    if (known.all { it == null }) return Header.Refused(CsvResult.MissingColumns)
    val unknown = columns.indices.firstOrNull { columns[it].isNotEmpty() && known[it] == null }
    if (unknown != null) return Header.Refused(unknownColumn(record.cells[unknown]))
    val positions = known.withIndex().mapNotNull { (index, column) -> column?.let { it to index } }
    val byColumn = positions.toMap()
    return when {
        // A column given twice, or one so far to the right that it was not read.
        byColumn.size != positions.size || record.overflows -> Header.Refused(CsvResult.Unreadable)

        Column.NAME !in byColumn || Column.BASE !in byColumn -> Header.Refused(CsvResult.MissingColumns)

        else -> Header.Read(Columns(byColumn))
    }
}

/** A cell of any length, as it can be shown. */
private fun unknownColumn(cell: String): CsvResult.Refused =
    cleanProductName(cell.take(2 * MAX_NAME_LENGTH))?.let(CsvResult::UnknownColumn) ?: CsvResult.Unreadable
