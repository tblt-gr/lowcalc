package io.github.tbltgr.lowcalc.feature.settings

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme
import io.github.tbltgr.lowcalc.core.domain.settings.ThemeMode

@Preview(widthDp = 360, heightDp = 640)
@Preview(widthDp = 360, heightDp = 640, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun SettingsScreenPreview() {
    LowCalcTheme(darkTheme = isSystemInDarkTheme()) {
        SettingsScreen(
            state = SettingsUiState.Ready(ThemeMode.SYSTEM),
            versionName = "0.1.0",
            onSelectTheme = {},
            modifier = Modifier.background(LowCalcTheme.colors.background),
            data = {
                DataSection(
                    state = DataState(outcome = DataOutcome.EXPORTED),
                    onExport = {},
                    onRestore = {},
                    onImport = {},
                    onOpenArchives = {},
                )
            },
        )
    }
}

@Preview(widthDp = 360, heightDp = 640)
@Preview(widthDp = 360, heightDp = 640, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun ArchivesScreenPreview() {
    val items =
        listOf(
            ArchivedItem(ArchivedKind.FOOD, id = 1, name = "Flocons d’avoine"),
            ArchivedItem(ArchivedKind.MEAL, id = 1, name = "Porridge"),
        )
    LowCalcTheme(darkTheme = isSystemInDarkTheme()) {
        ArchivesScreen(
            state = ArchivesUiState(ArchiveList.Read(items)),
            onBack = {},
            onRestore = {},
        )
    }
}
