package io.github.tbltgr.lowcalc.feature.settings

import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme
import io.github.tbltgr.lowcalc.core.domain.settings.ThemeMode
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_QUALIFIERS
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_SDK
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private val Exporting = DataState(DataStep.Exporting)
private val Restoring = DataState(DataStep.Restoring)

private fun ended(outcome: DataOutcome) = DataState(outcome = outcome, outcomes = 1)

private fun imported(count: Int) = ended(DataOutcome.IMPORTED).copy(imported = count)

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [SCREENSHOT_SDK], qualifiers = SCREENSHOT_QUALIFIERS)
class SettingsScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun light() = screen("settings_light", dark = false)

    @Test
    fun dark() = screen("settings_dark", dark = true)

    @Test
    fun lightAtTwiceTheTextSize() = screen("settings_light_200", dark = false, fontScale = 2f)

    @Test
    fun darkAtTwiceTheTextSize() = screen("settings_dark_200", dark = true, fontScale = 2f)

    @Test
    fun endLightAtTwiceTheTextSize() = screen("settings_end_light_200", dark = false, fontScale = 2f, toTheEnd = true)

    @Test
    fun endDarkAtTwiceTheTextSize() = screen("settings_end_dark_200", dark = true, fontScale = 2f, toTheEnd = true)

    @Test
    fun exporting() = screen("settings_exporting_light", dark = false, data = Exporting)

    @Test
    fun restoringAtTwiceTheTextSize() = screen("settings_restoring_dark_200", dark = true, fontScale = 2f, Restoring)

    @Test
    fun exported() = screen("settings_exported_dark", dark = true, data = ended(DataOutcome.EXPORTED))

    @Test
    fun exportFailed() =
        screen("settings_export_failed_light_200", dark = false, fontScale = 2f, ended(DataOutcome.EXPORT_FAILED))

    @Test
    fun exportLeftAFile() =
        screen(
            "settings_export_left_a_file_dark_200",
            dark = true,
            fontScale = 2f,
            ended(DataOutcome.EXPORT_LEFT_A_FILE),
        )

    @Test
    fun exportLostTheEarlierBackup() =
        screen("settings_export_lost_light_200", dark = false, fontScale = 2f, ended(DataOutcome.EXPORT_LOST_EARLIER))

    @Test
    fun exportMayHaveLostAndLeftAFile() =
        screen(
            "settings_export_may_have_lost_left_a_file_dark_200",
            dark = true,
            fontScale = 2f,
            ended(DataOutcome.EXPORT_MAY_HAVE_LOST_AND_LEFT_A_FILE),
        )

    @Test
    fun restored() = screen("settings_restored_light", dark = false, data = ended(DataOutcome.RESTORED))

    @Test
    fun restoreFailed() = screen("settings_restore_failed_dark", dark = true, data = ended(DataOutcome.RESTORE_FAILED))

    @Test
    fun imported() = screen("settings_imported_light_200", dark = false, fontScale = 2f, imported(5_000))

    @Test
    fun importFailed() = screen("settings_import_failed_dark", dark = true, data = ended(DataOutcome.IMPORT_FAILED))

    @Test
    fun importing() = screen("settings_importing_dark", dark = true, data = DataState(DataStep.Importing))

    @Test
    fun unreadable() =
        screen("settings_unreadable_light_200", dark = false, fontScale = 2f, ended(DataOutcome.UNREADABLE))

    @Test
    fun tooRecent() = screen("settings_too_recent_dark_200", dark = true, fontScale = 2f, ended(DataOutcome.TOO_RECENT))

    @Test
    fun exportSheet() = screen("export_sheet_light", dark = false) { ExportSheet(onConfirm = {}, onDismiss = {}) }

    @Test
    fun exportSheetAtTwiceTheTextSize() =
        screen("export_sheet_dark_200", dark = true, fontScale = 2f) { ExportSheet(onConfirm = {}, onDismiss = {}) }

    @Test
    fun restoreSheet() = screen("restore_sheet_light", dark = false) { Asked(summary()) }

    @Test
    fun restoreSheetDark() = screen("restore_sheet_dark", dark = true) { Asked(summary(foods = 12_500, meals = 1)) }

    @Test
    fun restoreSheetAtTwiceTheTextSize() =
        screen("restore_sheet_light_200", dark = false, fontScale = 2f) {
            Asked(summary(foods = 0, meals = 0, createdAt = "2027-08-01T12:00:00Z"))
        }

    @Test
    fun restoreSheetDarkAtTwiceTheTextSize() =
        screen("restore_sheet_dark_200", dark = true, fontScale = 2f) {
            Asked(summary(foods = 1, meals = 2, createdAt = "2027-12-28T12:00:00Z"))
        }

    @Composable
    private fun Asked(summary: io.github.tbltgr.lowcalc.core.domain.backup.BackupSummary) {
        RestoreSheet(summary = summary, onConfirm = {}, onDismiss = {})
    }

    private fun screen(
        name: String,
        dark: Boolean,
        fontScale: Float = 1f,
        data: DataState = DataState(),
        toTheEnd: Boolean = false,
        sheet: @Composable () -> Unit = {},
    ) {
        compose.captureWholeScreen(
            name = name,
            fontScale = fontScale,
            spinning = data.step != DataStep.Idle,
            then = { if (toTheEnd) compose.onNodeWithText("Version 0.2.0").performScrollTo() },
        ) {
            LowCalcTheme(dark) {
                SettingsScreen(
                    state = SettingsUiState.Ready(ThemeMode.SYSTEM),
                    versionName = "0.2.0",
                    onSelectTheme = {},
                    modifier = Modifier.background(LowCalcTheme.colors.background),
                    data = {
                        DataSection(
                            state = data,
                            onExport = {},
                            onRestore = {},
                            onImport = {},
                            onOpenArchives = {},
                        )
                    },
                )
                sheet()
            }
        }
    }
}
