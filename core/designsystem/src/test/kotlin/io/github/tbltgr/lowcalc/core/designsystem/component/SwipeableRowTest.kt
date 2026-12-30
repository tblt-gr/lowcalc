package io.github.tbltgr.lowcalc.core.designsystem.component

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.tbltgr.lowcalc.core.designsystem.R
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

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [SCREENSHOT_SDK], qualifiers = SCREENSHOT_QUALIFIERS)
class SwipeableRowTest {
    @get:Rule
    val compose = createComposeRule()

    private val fired = mutableListOf<String>()

    @Test
    fun belowTheThresholdNothingFiresAndTheRowSettlesBack() {
        show()

        drag(80.dp.value)
        assertTrue("the row does not follow the finger", left() > 0f)
        release()
        drag(-80.dp.value)
        assertTrue("the row does not follow the finger", left() < 0f)
        release()

        assertEquals(emptyList<String>(), fired)
        assertEquals(0f, left(), 0.5f)
    }

    @Test
    fun pastTheThresholdTheActionOfThatSideFiresOnceOnRelease() {
        show()

        drag(150f)
        assertEquals("fired before release", emptyList<String>(), fired)
        release()
        assertEquals(listOf("start"), fired)
        assertEquals("the row did not settle back", 0f, left(), 0.5f)

        drag(-150f)
        release()
        assertEquals(listOf("start", "end"), fired)
        assertEquals(0f, left(), 0.5f)
    }

    @Test
    fun draggingPastAndBackFiresNothing() {
        show()

        drag(200f)
        move(-180f)
        release()

        assertEquals(emptyList<String>(), fired)
    }

    // The system takes a gesture over, for its back gesture for instance: that is not a release.
    @Test
    fun aCancelledGestureFiresNothing() {
        show()

        drag(200f)
        compose.onNodeWithTag("row").performTouchInput { cancel() }
        compose.waitForIdle()

        assertEquals(emptyList<String>(), fired)
        assertEquals(0f, left(), 0.5f)
    }

    @Test
    fun aSideWithoutActionDoesNotMove() {
        show(start = null)

        drag(200f)
        assertEquals(0f, left(), 0.5f)
        release()

        assertEquals(emptyList<String>(), fired)
    }

    @Test
    fun theActionInPlaceAtReleaseIsTheOneThatFires() {
        var version by mutableStateOf("old")
        compose.setContent {
            LowCalcTheme(darkTheme = false) {
                // Each composition captures its own value: a lambda kept from before would report "old".
                val current = version
                SwipeableRow(
                    modifier = Modifier.testTag("row"),
                    endAction = RowAction(current, R.drawable.ic_archive) { fired += current },
                ) { Text("Pain complet") }
            }
        }

        drag(-200f)
        compose.runOnIdle { version = "new" }
        release()

        assertEquals(listOf("new"), fired)
    }

    @Test
    fun anActionRemovedDuringTheGestureDoesNotFire() {
        var removed by mutableStateOf(false)
        compose.setContent {
            LowCalcTheme(darkTheme = false) {
                SwipeableRow(
                    modifier = Modifier.testTag("row"),
                    endAction = if (removed) null else action("end"),
                ) { Text("Pain complet") }
            }
        }

        drag(-200f)
        compose.runOnIdle { removed = true }
        compose.waitForIdle()
        assertEquals(0f, left(), 0.5f)
        release()

        assertEquals(emptyList<String>(), fired)
    }

    @Test
    fun theStateOfARowStaysWithItInALazyList() {
        val names = mutableStateListOf("Pomme", "Poire", "Prune")
        compose.setContent {
            LowCalcTheme(darkTheme = false) {
                LazyColumn {
                    items(names, key = { it }) { name ->
                        SwipeableRow(Modifier.testTag(name), endAction = action(name)) { Text(name) }
                    }
                }
            }
        }

        compose.onNodeWithTag("Poire").performTouchInput {
            down(center)
            moveBy(Offset(-200.dp.toPx(), 0f))
        }
        compose.runOnIdle { names.remove("Poire") }
        compose.waitForIdle()

        listOf("Pomme", "Prune").forEach {
            assertEquals(
                it,
                0f,
                compose
                    .onNodeWithText(it)
                    .fetchSemanticsNode()
                    .boundsInRoot.left,
                0.5f,
            )
        }
        assertEquals(emptyList<String>(), fired)
    }

    @Test
    fun bothActionsAreCustomActionsOfTheRow() {
        show()

        val actions = compose.onNodeWithText("Pain complet").fetchSemanticsNode().config[SemanticsActions.CustomActions]
        assertEquals(listOf("Remplacer", "Retirer"), actions.map { it.label })
        compose.runOnIdle { actions.forEach { assertTrue(it.action()) } }

        assertEquals(listOf("start", "end"), fired)
    }

    @Test
    fun aRowIsATouchTargetAndGrowsWithItsActionsAtTwiceTheTextSize() {
        RuntimeEnvironment.setFontScale(2f)
        show()

        // A row of one line, made taller by the icon and label of its actions.
        compose.onNodeWithTag("row").assertHeightIsAtLeast(70.dp)
    }

    @Test
    fun aLongLabelMustBeFullyUncoveredBeforeItsActionFires() {
        RuntimeEnvironment.setFontScale(2f)
        show()

        // Past the set distance even without the touch slop, short of the width of "Remplacer" at this size.
        drag(140f)
        release()
        assertEquals(emptyList<String>(), fired)
        drag(220f)
        release()

        assertEquals(listOf("start"), fired)
    }

    @Test
    fun aRightToLeftLayoutKeepsThePhysicalDirections() {
        compose.setContent {
            CompositionLocalProvider(
                LocalLayoutDirection provides LayoutDirection.Rtl,
            ) {
                LowCalcTheme(darkTheme = false) {
                    SwipeableRow(Modifier.testTag("row"), startAction = action("start")) { Text("Pain complet") }
                }
            }
        }

        drag(200f)
        release()

        assertEquals(listOf("start"), fired)
    }

    private fun drag(dp: Float) {
        compose.onNodeWithTag("row").performTouchInput { down(Offset(centerX, centerY)) }
        move(dp)
    }

    // In two steps: the first one only passes the touch slop.
    private fun move(dp: Float) {
        compose.onNodeWithTag("row").performTouchInput {
            moveBy(half(dp))
            moveBy(half(dp))
        }
        compose.waitForIdle()
    }

    private fun TouchInjectionScope.half(dp: Float) = Offset(dp.dp.toPx() / 2, 0f)

    private fun release() {
        compose.onNodeWithTag("row").performTouchInput { up() }
        compose.waitForIdle()
    }

    private fun left() =
        compose
            .onNodeWithText("Pain complet")
            .fetchSemanticsNode()
            .boundsInRoot
            .let { if (it.left > 0f) it.left else it.right - width() }

    private fun width() =
        compose
            .onNodeWithTag("row")
            .fetchSemanticsNode()
            .boundsInRoot.width

    private fun action(name: String) = RowAction(name, R.drawable.ic_pencil) { fired += name }

    private fun show(start: RowAction? = RowAction("Remplacer", R.drawable.ic_pencil) { fired += "start" }) {
        compose.setContent {
            LowCalcTheme(darkTheme = false) {
                Column {
                    SwipeableRow(
                        modifier = Modifier.testTag("row"),
                        startAction = start,
                        endAction = RowAction("Retirer", R.drawable.ic_x, destructive = true) { fired += "end" },
                    ) {
                        Text("Pain complet")
                    }
                }
            }
        }
    }
}
