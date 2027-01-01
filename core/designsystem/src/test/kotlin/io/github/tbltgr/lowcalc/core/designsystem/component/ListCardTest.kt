package io.github.tbltgr.lowcalc.core.designsystem.component

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performSemanticsAction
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
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val ROWS = 40
private const val LAST = ROWS - 1

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [SCREENSHOT_SDK], qualifiers = SCREENSHOT_QUALIFIERS)
class ListCardTest {
    @get:Rule
    val compose = createComposeRule()

    private var items by mutableStateOf(List(ROWS) { it })
    private var search by mutableStateOf("")
    private var reveal by mutableStateOf<Int?>(null)
    private var revealed = 0

    private fun content(): @androidx.compose.runtime.Composable () -> Unit =
        {
            LowCalcTheme(darkTheme = false) {
                ListCard(
                    items = items,
                    key = { it },
                    scrollKey = search,
                    modifier = Modifier.height(400.dp),
                    revealKey = reveal,
                    onReveal = {
                        revealed++
                        reveal = null
                    },
                ) { item ->
                    Text("Ligne $item", Modifier.fillMaxWidth().height(60.dp))
                }
            }
        }

    private fun show() = compose.setContent(content())

    private fun list() = compose.onNode(hasScrollToIndexAction())

    private fun scrollTo(index: Int) {
        list().performScrollToIndex(index)
        compose.waitForIdle()
    }

    private fun scrollBy(pixels: Float) {
        list().performSemanticsAction(SemanticsActions.ScrollBy) { check(it(0f, pixels)) }
        compose.waitForIdle()
    }

    private fun change(block: () -> Unit) {
        compose.runOnIdle(block)
        compose.waitForIdle()
    }

    private fun topOf(item: Int) =
        compose
            .onNodeWithText("Ligne $item")
            .fetchSemanticsNode()
            .positionInRoot.y

    private fun assertWhole(
        item: Int,
        case: String = "",
    ) {
        val node = compose.onNodeWithText("Ligne $item").fetchSemanticsNode()
        val card = list().fetchSemanticsNode().boundsInRoot
        val top = node.positionInRoot.y
        assertTrue("Ligne $item is cut $case", top >= card.top && top + node.size.height <= card.bottom)
    }

    /** Takes [item] out, goes where [then] says, and puts it back asking to see it. */
    private fun removeAndRestore(
        item: Int,
        then: Int,
    ) {
        scrollTo(item)
        change { items = items - item }
        scrollTo(then)
        change {
            reveal = item
            items = (items + item).sorted()
        }
    }

    private fun restoredRowIsInView(item: Int) {
        show()
        // At the top, scrolled, at the bottom, and wherever the removal left the list.
        listOf(0, LAST / 2, LAST - 1, item.coerceAtMost(LAST - 1)).forEach { place ->
            removeAndRestore(item, place)
            assertWhole(item, "from $place")
        }
        assertEquals(4, revealed)
    }

    @Test
    fun aRestoredFirstRowIsBroughtIntoView() = restoredRowIsInView(0)

    @Test
    fun aRestoredMiddleRowIsBroughtIntoView() = restoredRowIsInView(LAST / 2)

    @Test
    fun aRestoredLastRowIsBroughtIntoView() = restoredRowIsInView(LAST)

    @Test
    fun aRestoredRowThatArrivesAfterTheRequestIsBroughtIntoView() {
        show()
        change { items = items - 0 }
        change { reveal = 0 }

        change { items = listOf(0) + items }

        assertWhole(0)
        assertEquals(1, revealed)
    }

    // The drag holds the list, so that the move to the restored row is refused.
    @Test
    fun aRequestThatComesWhileAFingerDragsTheListIsAnsweredAllTheSame() {
        show()
        scrollTo(10)
        change { items = items - 0 }
        list().performTouchInput {
            down(center)
            moveBy(Offset(0f, -100f))
            moveBy(Offset(0f, -100f))
        }
        compose.waitForIdle()

        change {
            reveal = 0
            items = listOf(0) + items
        }
        list().performTouchInput { up() }
        compose.waitForIdle()

        assertEquals(1, revealed)
    }

    @Test
    fun aRowCutAtTheBottomIsShownWholeByTheSmallestMove() {
        show()
        scrollBy(30f)
        val above = topOf(3)
        val card = list().fetchSemanticsNode().boundsInRoot
        val cut = (1 until ROWS).first { topOf(it) + 120 > card.bottom }

        change { reveal = cut }

        assertWhole(cut)
        assertTrue("the list jumped", above - topOf(3) < 121f)
    }

    @Test
    fun aRestoredRowAlreadyInViewDoesNotMoveTheList() {
        show()
        scrollTo(10)
        change { items = items - 12 }
        val before = topOf(11)

        change {
            reveal = 12
            items = (items + 12).sorted()
        }

        assertEquals(before, topOf(11), 0f)
        assertEquals(1, revealed)
    }

    @Test
    fun aRowThatIsNotInTheListMovesNothing() {
        show()
        scrollTo(10)
        val before = topOf(11)

        change { reveal = 100 }

        assertEquals(before, topOf(11), 0f)
        assertEquals(0, revealed)
    }

    @Test
    fun aRowThatComesBackOrIsAddedWithoutAnyRequestDoesNotMoveTheList() {
        show()
        change { items = items - 2 }
        scrollTo(10)
        val before = topOf(11)

        change { items = listOf(-1) + (items + 2).sorted() }

        assertEquals(before, topOf(11), 0f)
    }

    @Test
    fun anotherSearchStartsAtTheTop() {
        show()
        scrollTo(20)

        change { search = "a" }

        assertWhole(0)
    }

    @Test
    fun theSamePlaceIsFoundAgainAfterARotation() {
        val restoration = StateRestorationTester(compose)
        restoration.setContent(content())
        scrollTo(20)

        restoration.emulateSavedInstanceStateRestore()

        assertWhole(20)
    }
}
