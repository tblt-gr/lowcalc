package io.github.tbltgr.lowcalc.core.domain.importing

import io.github.tbltgr.lowcalc.core.domain.food.FoodDraft
import io.github.tbltgr.lowcalc.core.domain.food.FoodOrigin
import io.github.tbltgr.lowcalc.core.domain.nutrition.FoodBase
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrients
import org.junit.Assert.assertEquals

/** One of the files in `src/test/resources/importing`. Their lines end with LF, as git stores them. */
internal fun resource(name: String): ByteArray =
    requireNotNull(Csv::class.java.getResourceAsStream("/importing/$name")) { name }.use { it.readBytes() }

private object Csv

internal fun parse(text: String): CsvResult = parseFoodCsv(text.encodeToByteArray())

internal fun rows(content: ByteArray): CsvResult.Rows {
    val result = parseFoodCsv(content)
    check(result is CsvResult.Rows) { "$result" }
    return result
}

internal fun rows(text: String): CsvResult.Rows = rows(text.encodeToByteArray())

/** The drafts of a file in which no line is rejected. */
internal fun drafts(text: String): List<FoodDraft> =
    rows(text).rows.map { row ->
        check(row is CsvRow.Read) { "$row" }
        row.draft
    }

/** Why the only line of food of [text] is rejected. */
internal fun reason(text: String): RejectionReason {
    val row = rows(text).rows.single()
    check(row is CsvRow.Rejected) { "$row" }
    return row.reason
}

internal fun imported(
    name: String,
    base: FoodBase = FoodBase.G100,
    barcode: String? = null,
    vararg values: Pair<Nutrient, Double>,
) = FoodDraft(name, base, barcode, Nutrients(mapOf(*values)), FoodOrigin.IMPORT)

internal fun CsvResult.Rows.assertLines(vararg lines: Int) = assertEquals(lines.toList(), rows.map { it.line })
