package io.github.tbltgr.lowcalc.feature.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.SavedStateHandle
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers

internal const val EXPORT = "Exporter une sauvegarde"
internal const val RESTORE = "Restaurer une sauvegarde"
internal const val QUESTION = "Restaurer cette sauvegarde\u00A0?"

/** The data section on fakes, with what a test does to it and reads on it. */
internal class DataRouteHost(
    private val compose: ComposeContentTestRule,
) {
    val backups = FakeBackupRepository()
    val documents = FakeDocuments().apply { put("12") }
    val picker = FakePicker()
    val restoration = StateRestorationTester(compose)
    var openedArchives = 0
    private val viewModel =
        DataViewModel(
            DataOperations(backups, documents, CoroutineScope(Dispatchers.Unconfined), Dispatchers.Unconfined),
            SavedStateHandle(),
        )

    fun show() {
        restoration.setContent {
            picker.Hosting {
                LowCalcTheme(darkTheme = false) {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        DataRoute(onOpenArchives = { openedArchives++ }, viewModel = viewModel)
                    }
                }
            }
        }
    }

    fun click(text: String) {
        compose.onNodeWithText(text).performClick()
        compose.waitForIdle()
    }

    fun says(text: String) {
        compose.onNodeWithText(text).assertIsDisplayed()
    }

    fun saysNot(text: String) = compose.onNodeWithText(text).assertDoesNotExist()

    fun pick(words: String = "12") {
        documents.put(words)
        compose.runOnIdle { picker.pick() }
        compose.waitForIdle()
    }

    fun cancel() {
        compose.runOnIdle { picker.cancel() }
        compose.waitForIdle()
    }

    fun export() {
        click(EXPORT)
        click("Exporter")
    }
}
