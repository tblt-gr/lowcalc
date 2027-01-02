package io.github.tbltgr.lowcalc.core.designsystem.component

import android.view.View
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityNodeProvider
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_QUALIFIERS
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_SDK
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** A [FigureField] without visible label, placed among other things. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [SCREENSHOT_SDK], qualifiers = SCREENSHOT_QUALIFIERS)
class FigureFieldWithoutLabelTest {
    @get:Rule
    val compose = createComposeRule()

    private val grams = FieldUnit("g", "grammes")
    private var error by mutableStateOf<String?>(null)

    private fun field(label: String) = compose.onNode(hasSetTextAction() and hasText(label))

    private fun texts(label: String) =
        field(label)
            .fetchSemanticsNode()
            .config[SemanticsProperties.Text]
            .map { it.text }

    @Test
    fun aFieldWithoutVisibleLabelIsStillReadWithItsName() {
        compose.setContent {
            LowCalcTheme(darkTheme = false) {
                FigureField(
                    value = "60",
                    onValueChange = {},
                    label = "Quantité",
                    unit = FieldUnit("g", "grammes"),
                    placeholder = "–",
                    spokenLabel = "Quantité, Riz",
                    showLabel = false,
                    error = error,
                    frame = { input ->
                        Column {
                            input()
                            Text("sous le champ")
                        }
                    },
                )
            }
        }
        compose.onNodeWithText("Quantité", useUnmergedTree = true).assertDoesNotExist()
        assertEquals(listOf("Quantité, Riz", "grammes"), texts("Quantité, Riz"))
        field("Quantité, Riz").assertHeightIsAtLeast(48.dp)

        error = "Trop."

        // Under the whole of the frame, not under the field alone.
        val framed = compose.onNodeWithText("sous le champ").fetchSemanticsNode().boundsInRoot
        val said = compose.onNodeWithText("Trop.").fetchSemanticsNode().boundsInRoot
        assertTrue("$said under $framed", said.top >= framed.bottom)
    }

    // A node with no size is left out of what TalkBack is given, whatever the merged tree holds.
    @Test
    fun theNameOfAFieldWithoutLabelHasASize() {
        compose.setContent {
            LowCalcTheme(darkTheme = false) {
                FigureField("60", {}, "Quantité", grams, "–", spokenLabel = "Quantité, Riz", showLabel = false)
            }
        }

        val name = compose.onNodeWithText("Quantité, Riz", useUnmergedTree = true).fetchSemanticsNode()

        assertFalse("${name.boundsInRoot}", name.boundsInRoot.isEmpty)
    }

    // The tree the accessibility service is given leaves out a node that others cover.
    @Test
    fun theNameOfAFieldWithoutLabelIsGivenToTalkBackWhateverTheFieldHolds() {
        var value by mutableStateOf("60")
        var top by mutableStateOf(0.dp)
        lateinit var view: View
        compose.setContent {
            view = LocalView.current
            LowCalcTheme(darkTheme = false) {
                // Cut by the top of the list, as a field scrolled half out is.
                Box(Modifier.clipToBounds()) {
                    FigureField(
                        value,
                        {},
                        "Quantité",
                        grams,
                        "–",
                        modifier = Modifier.offset { IntOffset(0, top.roundToPx()) },
                        error = error,
                        spokenLabel = "Quantité, Riz",
                        showLabel = false,
                    )
                }
            }
        }

        // What is read under the edit box, in order.
        fun offered(): List<String> {
            compose.waitForIdle()
            val box = compose.onNode(hasSetTextAction()).fetchSemanticsNode().id
            return compose.runOnUiThread { view.accessibilityNodeProvider.saidUnder(box) }
        }

        assertEquals(listOf("Quantité, Riz", "grammes"), offered())
        value = ""
        assertEquals(listOf("Quantité, Riz", "grammes", "–"), offered())
        error = "Trop."
        assertEquals(listOf("Quantité, Riz", "grammes", "–"), offered())
        top = (-12).dp
        assertEquals(listOf("Quantité, Riz", "grammes", "–"), offered())
    }

    @Test
    fun theOutlineFollowsTheFocusOfTheInputAlone() {
        compose.setContent {
            LowCalcTheme(darkTheme = false) {
                FigureField(
                    value = "60",
                    onValueChange = {},
                    label = "Quantité",
                    unit = grams,
                    placeholder = "–",
                    showLabel = false,
                    frame = { input ->
                        Column {
                            input()
                            Box(Modifier.testTag("step").size(48.dp).focusable())
                        }
                    },
                )
            }
        }
        val atRest = field("Quantité").captureToImage().toPixelMap()

        compose.onNodeWithTag("step").performSemanticsAction(SemanticsActions.RequestFocus)
        compose.onNodeWithTag("step").assertIsFocused()

        val after = field("Quantité").captureToImage().toPixelMap()
        assertEquals(atRest.buffer.toList(), after.buffer.toList())
    }
}

// Follows the children each node declares, as TalkBack does: asked for by its id, a node that is not in the
// tree still answers, with an empty one. The link to a child has no public getter.
private fun AccessibilityNodeProvider.saidUnder(id: Int): List<String> {
    val node = checkNotNull(createAccessibilityNodeInfo(id))
    val childId = AccessibilityNodeInfo::class.java.getMethod("getChildId", Int::class.javaPrimitiveType)
    return (0 until node.childCount).flatMap { index ->
        val child = (childId.invoke(node, index) as Long shr Int.SIZE_BITS).toInt()
        val info = checkNotNull(createAccessibilityNodeInfo(child))
        listOfNotNull(info.text, info.contentDescription).map { it.toString() } + saidUnder(child)
    }
}
