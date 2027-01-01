package io.github.tbltgr.lowcalc.core.domain.importing

import io.github.tbltgr.lowcalc.core.domain.food.Food
import io.github.tbltgr.lowcalc.core.domain.food.FoodDraft
import io.github.tbltgr.lowcalc.core.domain.food.FoodProblem
import io.github.tbltgr.lowcalc.core.domain.food.energyMismatch
import io.github.tbltgr.lowcalc.core.domain.food.problems
import io.github.tbltgr.lowcalc.core.domain.text.normalizeName

/**
 * What importing a file would do. Every row is in exactly one of [newRows], [duplicates] and [rejected], each in
 * the order of the file.
 */
data class ImportPlan(
    val newRows: List<CsvRow.Read>,
    /** The name is that of a food of the app, archived or not, or of an earlier line. */
    val duplicates: List<CsvRow.Read>,
    val rejected: List<CsvRow.Rejected>,
) {
    /** The rows that an import would add, in the order of the file. */
    fun imported(includeDuplicates: Boolean): List<CsvRow.Read> =
        if (includeDuplicates) (newRows + duplicates).sortedBy { it.line } else newRows

    fun drafts(includeDuplicates: Boolean): List<FoodDraft> = imported(includeDuplicates).map { it.draft }

    /** Those of [imported] whose stated energy does not match the macros: they are imported as they are. */
    fun inconsistentEnergy(includeDuplicates: Boolean): List<CsvRow.Read> =
        imported(includeDuplicates).filter { energyMismatch(it.draft.nutrients) != null }

    /** Those of [imported] without energy or a macro, to be completed before they are used in a meal. */
    fun incomplete(includeDuplicates: Boolean): List<CsvRow.Read> =
        imported(includeDuplicates).filter { row -> row.draft.problems().any { it is FoodProblem.Missing } }
}

/** [existing] holds every food of the app, the archived ones too. */
fun planImport(
    rows: List<CsvRow>,
    existing: List<Food>,
): ImportPlan {
    val names = existing.mapTo(HashSet()) { normalizeName(it.name) }
    val foodsByBarcode = HashMap<String, String>()
    for (food in existing) food.barcode?.let { foodsByBarcode[it] = food.name }
    val linesByBarcode = HashMap<String, Int>()
    val newRows = ArrayList<CsvRow.Read>()
    val duplicates = ArrayList<CsvRow.Read>()
    val rejected = ArrayList<CsvRow.Rejected>()
    for (row in rows) {
        when (row) {
            is CsvRow.Rejected -> {
                rejected.add(row)
            }

            is CsvRow.Read -> {
                val barcode = row.draft.barcode
                val taken =
                    barcode?.let { code ->
                        foodsByBarcode[code]?.let(RejectionReason::BarcodeOfFood)
                            ?: linesByBarcode[code]?.let(RejectionReason::BarcodeOfLine)
                    }
                if (taken != null) {
                    rejected.add(CsvRow.Rejected(row.line, taken))
                } else {
                    barcode?.let { linesByBarcode[it] = row.line }
                    val isNew = names.add(normalizeName(row.draft.name))
                    (if (isNew) newRows else duplicates).add(row)
                }
            }
        }
    }
    return ImportPlan(newRows, duplicates, rejected)
}
