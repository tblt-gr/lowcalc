package io.github.tbltgr.lowcalc.core.designsystem.component

import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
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
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [SCREENSHOT_SDK], qualifiers = SCREENSHOT_QUALIFIERS)
class ScreenHeaderTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun aTitleOfOneLineSitsInTheMiddleBelowTheTopMargin() {
        show("Réglages")

        val header = compose.onNodeWithTag("header").fetchSemanticsNode().boundsInRoot
        val title = compose.onNodeWithText("Réglages").fetchSemanticsNode().boundsInRoot
        with(compose.density) {
            assertEquals(60.dp.toPx(), header.height, 1f)
            // A 4 dp margin above, the title centred in the 56 dp left.
            assertEquals(32.dp.toPx(), title.center.y - header.top, 1f)
        }
    }

    @Test
    fun aTitleOfSeveralLinesKeepsClearOfWhatIsBelow() {
        val text = "Un titre assez long pour tenir sur plusieurs lignes d’un écran étroit"
        show(text)

        val header = compose.onNodeWithTag("header").fetchSemanticsNode().boundsInRoot
        val title = compose.onNodeWithText(text).fetchSemanticsNode().boundsInRoot
        with(compose.density) {
            assertTrue("one line", title.height > 40.dp.toPx())
            assertTrue("${header.bottom - title.bottom} px below", header.bottom - title.bottom >= 8.dp.toPx())
        }
    }

    @Test
    fun theAddButtonEndsAtTheMarginOfTheContent() {
        compose.setContent {
            LowCalcTheme(darkTheme = false) {
                ListHeader("Repas", addLabel = "Créer un repas", onAdd = {}, modifier = Modifier.testTag("header"))
            }
        }

        val header = compose.onNodeWithTag("header").fetchSemanticsNode().boundsInRoot
        val button = compose.onNodeWithContentDescription("Créer un repas").fetchSemanticsNode().boundsInRoot
        with(compose.density) { assertEquals(16.dp.toPx(), header.right - button.right, 1f) }
    }

    private fun show(title: String) {
        compose.setContent {
            LowCalcTheme(darkTheme = false) {
                ScreenHeader(title = title, modifier = Modifier.testTag("header"))
            }
        }
    }
}
