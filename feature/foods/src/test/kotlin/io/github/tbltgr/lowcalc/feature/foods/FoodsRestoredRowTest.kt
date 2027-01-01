package io.github.tbltgr.lowcalc.feature.foods

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.lifecycle.SavedStateHandle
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

private const val FIRST = 101
private const val MIDDLE = 120
private const val LAST = 140

/** Where the list is after "Annuler", with far more foods than the screen holds. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [SCREENSHOT_SDK], qualifiers = SCREENSHOT_QUALIFIERS)
class FoodsRestoredRowTest {
    @get:Rule
    val compose = createComposeRule()

    private val repository =
        FakeFoodRepository(*(FIRST..LAST).map { food(it.toLong(), "Aliment $it") }.toTypedArray())

    private fun show() = compose.setContent(foodsTab(FoodsViewModel(repository, SavedStateHandle())))

    private fun scrollTo(number: Int) {
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(number - FIRST)
        compose.waitForIdle()
    }

    private fun undo() {
        compose.onNodeWithText("Annuler").performClick()
        compose.waitForIdle()
    }

    private fun topOf(number: Int) =
        compose
            .row("Aliment $number")
            .fetchSemanticsNode()
            .positionInRoot.y

    private fun assertWhole(
        number: Int,
        case: String,
    ) {
        val node = compose.row("Aliment $number").fetchSemanticsNode()
        val list = compose.onNode(hasScrollToIndexAction()).fetchSemanticsNode().boundsInRoot
        val top = node.positionInRoot.y
        assertTrue("Aliment $number is cut $case", top >= list.top && top + node.size.height <= list.bottom)
    }

    private fun restoredRowIsInView(number: Int) {
        show()
        // Where it was, then the top, further down and the bottom.
        listOf(number, FIRST, MIDDLE - 5, LAST).forEach { place ->
            scrollTo(number)
            compose.archive("Aliment $number")
            scrollTo(place.coerceAtMost(LAST - 1))
            undo()
            assertWhole(number, "from $place")
        }
    }

    @Test
    fun theFirstRowIsInViewOnceRestored() = restoredRowIsInView(FIRST)

    @Test
    fun aMiddleRowIsInViewOnceRestored() = restoredRowIsInView(MIDDLE)

    @Test
    fun theLastRowIsInViewOnceRestored() = restoredRowIsInView(LAST)

    @Test
    fun aRestoredFoodThatTheSearchLeavesOutMovesNothingThenOrLater() {
        show()
        scrollTo(LAST)
        compose.archive("Aliment $LAST")
        compose.search("$FIRST")

        undo()

        compose.row("Aliment $FIRST").assertIsDisplayed()
        compose.onNodeWithContentDescription("Effacer la recherche").performClick()
        compose.waitForIdle()
        assertWhole(FIRST, "once the search is cleared")
    }

    @Test
    fun aFoodAddedOrRestoredElsewhereDoesNotMoveTheList() {
        show()
        scrollTo(MIDDLE)
        val before = topOf(MIDDLE + 1)

        compose.runOnIdle { repository.add(food(1, "Abricot")) }
        compose.waitForIdle()

        assertEquals(before, topOf(MIDDLE + 1), 0f)
    }
}
