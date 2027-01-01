package io.github.tbltgr.lowcalc.feature.settings

import io.github.tbltgr.lowcalc.core.domain.importing.CsvResult
import io.github.tbltgr.lowcalc.core.domain.importing.ImportPlan

/** What an import of the picked file would do, against the foods of one moment. */
data class ImportPreview(
    val plan: ImportPlan,
    val includeDuplicates: Boolean,
) {
    val imported = plan.imported(includeDuplicates)
    val inconsistent = plan.inconsistentEnergy(includeDuplicates)
    val incomplete = plan.incomplete(includeDuplicates)
}

/** What the screen of the import shows. */
sealed interface ImportContent {
    data object Reading : ImportContent

    data class Refused(
        val reason: CsvResult.Refused,
    ) : ImportContent

    /** The foods of the app cannot be read, so nothing can be previewed. */
    data object Unavailable : ImportContent

    data class Ready(
        val preview: ImportPreview,
    ) : ImportContent
}

data class ImportUiState(
    val content: ImportContent = ImportContent.Reading,
    /** The foods are being added: the screen closes once they are, or are not. */
    val writing: Boolean = false,
    /** Another operation on the data is under way. */
    val busy: Boolean = false,
    /** How often "Importer" found that the foods had changed since the preview. */
    val changes: Int = 0,
    val done: Boolean = false,
)
