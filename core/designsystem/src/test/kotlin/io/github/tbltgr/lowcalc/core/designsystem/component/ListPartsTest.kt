package io.github.tbltgr.lowcalc.core.designsystem.component

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.tbltgr.lowcalc.core.designsystem.R
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_QUALIFIERS
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_SDK
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The sentence where a list would be, the line of a failure and the figure of a row. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [SCREENSHOT_SDK], qualifiers = SCREENSHOT_QUALIFIERS)
class ListPartsTest {
    @get:Rule
    val compose = createComposeRule()

    private val isPolite = SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite)

    private fun id(text: String) = compose.onNodeWithText(text).fetchSemanticsNode().id

    @Test
    fun aNoticeIsAnnouncedPolitelyAndStaysTheSameOneWhileItsWordsDo() {
        var typed by mutableStateOf("a")
        compose.setContent { LowCalcTheme(darkTheme = false) { Notice("Illisible", Modifier.testTag(typed)) } }
        compose.onNodeWithText("Illisible").assert(isPolite)
        val first = id("Illisible")

        compose.runOnIdle { typed = "ab" }

        // A screen reader announces a node that appears, and a node whose words change.
        assertEquals(first, id("Illisible"))
    }

    @Test
    fun aFailureIsAnnouncedAgainAtEachNewOne() {
        var failures by mutableIntStateOf(0)
        compose.setContent { LowCalcTheme(darkTheme = false) { FailureLine("Raté", failures) } }
        compose.onNodeWithText("Raté").assertDoesNotExist()

        compose.runOnIdle { failures = 1 }
        compose.onNodeWithText("Raté").assert(isPolite)
        val first = id("Raté")
        compose.runOnIdle { failures = 2 }

        assertNotEquals(first, id("Raté"))
    }

    private var density = Density(1f)

    private fun iconSide(): Float {
        val figure =
            compose
                .onNodeWithTag("figure", useUnmergedTree = true)
                .fetchSemanticsNode()
                .size.width
        val text =
            compose
                .onNodeWithText("13 g", useUnmergedTree = true)
                .fetchSemanticsNode()
                .size.width
        return figure - text - with(density) { 4.dp.toPx() }
    }

    private fun showFigure(fontScale: Float) {
        RuntimeEnvironment.setFontScale(fontScale)
        compose.setContent {
            density = LocalDensity.current
            LowCalcTheme(darkTheme = false) {
                Figure("13 g", Modifier.testTag("figure"), icon = R.drawable.ic_drumstick)
            }
        }
    }

    @Test
    fun theIconOfAFigureIsSixteenAtTheUsualTextSize() {
        showFigure(1f)

        assertEquals(with(density) { 16.dp.toPx() }, iconSide(), 1f)
    }

    @Test
    fun theIconOfAFigureGrowsWithTheText() {
        showFigure(2f)

        assertTrue("the icon is ${iconSide()} px", iconSide() > with(density) { 24.dp.toPx() })
    }
}
