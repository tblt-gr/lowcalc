package io.github.tbltgr.lowcalc.core.designsystem.component

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_QUALIFIERS
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_SDK
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** A field deep in what scrolls stays in view, as one that is a direct child does. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [SCREENSHOT_SDK], qualifiers = SCREENSHOT_QUALIFIERS)
class NestedFieldsTest {
    @get:Rule
    val compose = createComposeRule()

    private var above by mutableStateOf(150.dp)

    private fun field() = compose.onNode(hasSetTextAction())

    private fun show() {
        compose.setContent {
            LowCalcTheme(darkTheme = false) {
                Column(Modifier.testTag("view").height(240.dp).verticalScroll(rememberScrollState())) {
                    NestedFields {
                        // What grows is no sibling of the field, nor of what holds it.
                        Column { Column { Spacer(Modifier.height(above)) } }
                        Column {
                            Column { FigureField("100", {}, "Quantité", FieldUnit("g", "grammes"), "inconnu") }
                        }
                        Spacer(Modifier.height(600.dp))
                    }
                }
            }
        }
    }

    private fun assertWholeInView() {
        val node = field().fetchSemanticsNode()
        assertEquals("the height left in view", node.size.height.toFloat(), node.boundsInRoot.height)
    }

    @Test
    fun whatGrowsAboveDoesNotPushTheFocusedFieldOutOfView() {
        show()
        field().performClick()
        field().assertIsFocused()
        assertWholeInView()

        compose.runOnIdle { above = 400.dp }
        compose.waitForIdle()

        assertWholeInView()
    }

    @Test
    fun scrollingTheFocusedFieldAwayLeavesItThere() {
        show()
        field().performClick()

        compose.onNodeWithTag("view").performTouchInput { repeat(3) { swipeUp() } }
        compose.waitForIdle()

        assertEquals(0f, field().fetchSemanticsNode().boundsInRoot.height)
    }
}
