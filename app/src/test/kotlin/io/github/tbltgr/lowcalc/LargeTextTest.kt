package io.github.tbltgr.lowcalc

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme
import io.github.tbltgr.lowcalc.feature.settings.SettingsViewModel
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_QUALIFIERS
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_SDK
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [SCREENSHOT_SDK], qualifiers = SCREENSHOT_QUALIFIERS)
class LargeTextTest {
    @get:Rule(order = 0)
    val bareActivity = BareActivityRule()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun noLabelIsCutAtTwiceTheTextSize() {
        RuntimeEnvironment.setFontScale(2f)
        val pages = fakedPages(SettingsViewModel(FakeProfileRepository()))
        compose.setContent {
            LowCalcTheme(darkTheme = false) { AppShell(page = pages) }
        }

        listOf("Journée", "Repas", "Aliments", "Réglages").forEach { label ->
            compose.onNode(hasText(label) and hasAnyAncestor(isTab), useUnmergedTree = true).assertWholeOnOneLine(label)
        }
        compose.tab("Réglages").performClick()
        listOf("Appareil", "Clair", "Sombre").forEach { label ->
            compose.onNodeWithText(label, useUnmergedTree = true).assertWholeOnOneLine(label)
        }
    }

    private fun SemanticsNodeInteraction.assertWholeOnOneLine(label: String) {
        val layouts = mutableListOf<TextLayoutResult>()
        performSemanticsAction(SemanticsActions.GetTextLayoutResult) { check(it(layouts)) }
        val layout = layouts.single()
        assertEquals("$label is wrapped", 1, layout.lineCount)
        assertFalse("$label is cut at the bottom", layout.didOverflowHeight)
        assertFalse("$label is shortened", layout.isLineEllipsized(0))
    }
}
