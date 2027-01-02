package io.github.tbltgr.lowcalc.feature.meals

import android.graphics.Insets
import android.view.View
import android.view.WindowInsets
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue

/** Tells the screen of [view] that a keyboard takes [pixels] at the bottom of its window. */
internal fun ComposeTestRule.raiseKeyboard(
    view: View,
    pixels: Int,
) {
    runOnUiThread {
        val insets =
            WindowInsets
                .Builder()
                .setInsets(WindowInsets.Type.ime(), Insets.of(0, 0, 0, pixels))
                .setVisible(WindowInsets.Type.ime(), true)
                .build()
        view.dispatchApplyWindowInsets(insets)
    }
    waitForIdle()
}

/** The whole of the node is on screen, above a keyboard of [keyboard] pixels. */
internal fun ComposeTestRule.assertInSight(
    node: SemanticsNodeInteraction,
    what: String,
    keyboard: Int,
) {
    val fetched = node.fetchSemanticsNode()
    val bounds = fetched.boundsInRoot
    assertEquals("the height of $what left in sight", fetched.size.height.toFloat(), bounds.height)
    val top = onRoot().fetchSemanticsNode().boundsInRoot.bottom - keyboard
    assertTrue("$what ends at ${bounds.bottom}, the keyboard starts at $top", bounds.bottom <= top)
}

private val scrolls = hasAnyAncestor(SemanticsMatcher.keyIsDefined(SemanticsActions.ScrollBy))

/** What says [text] stays where it is, out of the scroll. */
internal fun ComposeTestRule.assertInPlace(text: String) {
    onNodeWithText(text).assert(!scrolls)
}

/** What says [text] scrolls with the list. */
internal fun ComposeTestRule.assertScrolls(text: String) {
    onNodeWithText(text).assert(scrolls)
}
