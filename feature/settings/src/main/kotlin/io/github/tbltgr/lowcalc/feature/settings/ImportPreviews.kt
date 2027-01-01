package io.github.tbltgr.lowcalc.feature.settings

import android.content.res.Configuration
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme
import io.github.tbltgr.lowcalc.core.domain.importing.CsvResult
import io.github.tbltgr.lowcalc.core.domain.importing.parseFoodCsv
import io.github.tbltgr.lowcalc.core.domain.importing.planImport

// Made-up foods: one new, its duplicate, one to complete and one rejected.
private const val SAMPLE =
    "nom;energie_kcal;proteines_g;glucides_g;lipides_g;base\n" +
        "Galette inventée;250;5;30;12;100g\n" +
        "Galette inventée;250;5;30;12;100g\n" +
        "Soupe imaginaire;40;;;;100ml\n" +
        "Boisson fictive;-;;;;100ml\n"

@Preview(widthDp = 360, heightDp = 640)
@Preview(widthDp = 360, heightDp = 640, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun ImportScreenPreview() {
    val rows = (parseFoodCsv(SAMPLE.toByteArray()) as CsvResult.Rows).rows
    val preview = ImportPreview(planImport(rows, existing = emptyList()), includeDuplicates = false)
    LowCalcTheme(darkTheme = isSystemInDarkTheme()) {
        ImportScreen(
            state = ImportUiState(ImportContent.Ready(preview)),
            onClose = {},
            onIncludeDuplicates = {},
            onConfirm = {},
        )
    }
}
