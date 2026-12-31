package io.github.tbltgr.lowcalc.core.designsystem.component

import androidx.activity.ComponentDialog
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.click
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_QUALIFIERS
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_SDK
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [SCREENSHOT_SDK], qualifiers = SCREENSHOT_QUALIFIERS)
class ConfirmSheetTest {
    @get:Rule
    val compose = createComposeRule()

    private val calls = mutableListOf<String>()

    @Test
    fun eachButtonCallsItsOwnLambdaOnce() {
        show()

        compose.onNodeWithText("Archiver").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Annuler").performClick()
        compose.waitForIdle()

        assertEquals(listOf("confirm", "dismiss"), calls)
    }

    @Test
    fun backDismissesOnce() {
        show()

        compose.runOnIdle {
            (ShadowDialog.getLatestDialog() as ComponentDialog).onBackPressedDispatcher.onBackPressed()
        }
        compose.waitForIdle()

        assertEquals(listOf("dismiss"), calls)
    }

    @Test
    fun aTapOutsideDismissesOnce() {
        show()

        val roots = compose.onAllNodes(isRoot())
        roots[roots.fetchSemanticsNodes().lastIndex].performTouchInput { click(Offset(centerX, height * 0.05f)) }
        compose.waitForIdle()

        assertEquals(listOf("dismiss"), calls)
    }

    @Test
    fun theButtonsAreSideBySideWhenTheirLabelsFit() {
        show()

        val dismiss = bounds("Annuler")
        val confirm = bounds("Archiver")
        assertEquals(dismiss.top, confirm.top, 1f)
        assertTrue(dismiss.right <= confirm.left)
        listOf("Annuler", "Archiver").forEach { compose.onNodeWithText(it).assertHeightIsAtLeast(48.dp) }
    }

    @Test
    fun theButtonsStackWhenALabelDoesNotFit() {
        RuntimeEnvironment.setFontScale(2f)
        show(confirm = "Supprimer définitivement")

        val dismiss = bounds("Annuler")
        val confirm = bounds("Supprimer définitivement")
        assertTrue("$dismiss $confirm", dismiss.bottom <= confirm.top)
        assertEquals(dismiss.width, confirm.width, 1f)
    }

    private fun bounds(label: String) = compose.onNodeWithText(label).fetchSemanticsNode().boundsInRoot

    private fun show(confirm: String = "Archiver") {
        compose.setContent {
            LowCalcTheme(darkTheme = false) {
                ConfirmSheet(
                    title = "Archiver l’aliment ?",
                    message = "Il ne sera plus proposé.",
                    confirmLabel = confirm,
                    dismissLabel = "Annuler",
                    onConfirm = { calls += "confirm" },
                    onDismiss = { calls += "dismiss" },
                )
            }
        }
        compose.waitForIdle()
    }
}
