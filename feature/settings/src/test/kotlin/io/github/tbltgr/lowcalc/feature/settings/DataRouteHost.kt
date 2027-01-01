package io.github.tbltgr.lowcalc.feature.settings

import android.app.Activity
import android.net.Uri
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.robolectric.util.ReflectionHelpers

internal const val EXPORT = "Exporter une sauvegarde"
internal const val RESTORE = "Restaurer une sauvegarde"
internal const val TOP = "top"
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
    val filesToImport = mutableListOf<Uri>()
    val operations =
        DataOperations(backups, documents, CoroutineScope(Dispatchers.Unconfined), Dispatchers.Unconfined)

    /** False while another tab or screen is in front. */
    var onScreen by mutableStateOf(true)

    /** Pushes the section down, off the screen. */
    var above by mutableStateOf(0.dp)

    /** Pushes the section aside, part of it past the edge of the window. */
    var aside by mutableStateOf(0.dp)

    /** The height of what scrolls, when a test wants it short. */
    var room by mutableStateOf(Dp.Unspecified)
    private var activity: Activity? = null
    val viewModel = DataViewModel(operations, SavedStateHandle())

    fun show() {
        restoration.setContent {
            activity = LocalActivity.current
            picker.Hosting {
                LowCalcTheme(darkTheme = false) {
                    Column(Modifier.offset(x = aside).height(room).verticalScroll(rememberScrollState())) {
                        Spacer(Modifier.height(above).testTag(TOP))
                        if (onScreen) {
                            DataRoute(
                                onOpenArchives = { openedArchives++ },
                                onImport = { filesToImport += it },
                                viewModel = viewModel,
                            )
                        }
                    }
                }
            }
        }
    }

    fun leaveAndReturn() {
        compose.runOnIdle { onScreen = false }
        compose.runOnIdle { onScreen = true }
        compose.waitForIdle()
    }

    /** As a rotation does it: the composition goes with its activity, and comes back from its state. */
    fun rotate() {
        compose.runOnIdle {
            ReflectionHelpers.setField(Activity::class.java, checkNotNull(activity), "mChangingConfigurations", true)
        }
        restoration.emulateSavedInstanceStateRestore()
        compose.waitForIdle()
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
