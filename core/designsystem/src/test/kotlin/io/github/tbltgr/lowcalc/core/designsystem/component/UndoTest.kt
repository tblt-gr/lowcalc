package io.github.tbltgr.lowcalc.core.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.AccessibilityManager
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import io.github.tbltgr.lowcalc.core.designsystem.R
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_QUALIFIERS
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_SDK
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [SCREENSHOT_SDK], qualifiers = SCREENSHOT_QUALIFIERS)
class UndoTest {
    @get:Rule
    val compose = createComposeRule()

    private val state = SnackbarHostState()
    private val answers = mutableListOf<Pair<String, Boolean>>()
    private lateinit var scope: CoroutineScope

    @Test
    fun aSecondMessageReplacesTheFirstAndOnlyItsUndoAnswersTrue() {
        show()
        ask("Pomme retirée")
        ask("Poire retirée")

        compose.onNodeWithText("Poire retirée").assertIsDisplayed()
        compose.onNodeWithText("Pomme retirée").assertDoesNotExist()
        assertEquals(listOf("Pomme retirée" to false), answers)

        compose.onNodeWithText("Annuler").performClick()
        frames()

        assertEquals(listOf("Pomme retirée" to false, "Poire retirée" to true), answers)
        compose.onNodeWithText("Poire retirée").assertDoesNotExist()
    }

    @Test
    fun ofSeveralMessagesAskedAtOnceOnlyTheLastIsShown() {
        show()
        compose.runOnIdle {
            listOf("Pomme retirée", "Poire retirée", "Prune retirée").forEach { message ->
                scope.launch { answers += message to state.showUndo(message, "Annuler") }
            }
        }
        frames()

        compose.onNodeWithText("Prune retirée").assertIsDisplayed()
        assertEquals(listOf("Pomme retirée" to false, "Poire retirée" to false), answers)
    }

    @Test
    fun theMessageStaysFiveSeconds() {
        show()
        ask("Pomme retirée")

        compose.mainClock.advanceTimeBy(4_800)
        compose.onNodeWithText("Pomme retirée").assertIsDisplayed()
        compose.mainClock.advanceTimeBy(300)

        compose.onNodeWithText("Pomme retirée").assertDoesNotExist()
        assertEquals(listOf("Pomme retirée" to false), answers)
    }

    @Test
    fun aReplacementStaysFiveSecondsOfItsOwn() {
        show()
        ask("Pomme retirée")
        compose.mainClock.advanceTimeBy(4_000)
        ask("Poire retirée")

        compose.mainClock.advanceTimeBy(4_800)

        compose.onNodeWithText("Poire retirée").assertIsDisplayed()
    }

    @Test
    fun theAccessibilitySettingsMakeItStayLonger() {
        val asked = mutableListOf<List<Any>>()
        val slow =
            object : AccessibilityManager {
                override fun calculateRecommendedTimeoutMillis(
                    originalTimeoutMillis: Long,
                    containsIcons: Boolean,
                    containsText: Boolean,
                    containsControls: Boolean,
                ): Long {
                    asked += listOf(originalTimeoutMillis, containsIcons, containsText, containsControls)
                    return 20_000
                }
            }
        show(slow)
        ask("Pomme retirée")

        compose.mainClock.advanceTimeBy(19_000)
        compose.onNodeWithText("Pomme retirée").assertIsDisplayed()
        compose.mainClock.advanceTimeBy(1_200)

        compose.onNodeWithText("Pomme retirée").assertDoesNotExist()
        assertEquals(listOf<Any>(5_000L, false, true, true), asked.first())
    }

    @Test
    fun aCallerThatIsCancelledTakesItsMessageAway() {
        show()
        var job: Job? = null
        compose.runOnIdle { job = scope.launch { answers += "x" to state.showUndo("Pomme retirée", "Annuler") } }
        frames()

        compose.runOnIdle { job?.cancel() }
        frames()

        compose.onNodeWithText("Pomme retirée").assertDoesNotExist()
        assertEquals(emptyList<Pair<String, Boolean>>(), answers)
    }

    @Test
    fun theUndoButtonIsATouchTarget() {
        show()
        ask("Pomme retirée")

        compose.onNodeWithText("Annuler").assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun aTouchOnTheMessageDoesNotReachTheRowUnderIt() {
        val touched = mutableListOf<String>()
        compose.setContent {
            scope = rememberCoroutineScope()
            LowCalcTheme(darkTheme = false) {
                Box {
                    // Tall enough to lie under the whole message.
                    SwipeableRow(
                        onClick = { touched += "tap" },
                        endAction = RowAction("Archiver", R.drawable.ic_archive) { touched += "archive" },
                    ) { Box(Modifier.fillMaxWidth().height(200.dp)) }
                    UndoHost(state)
                }
            }
        }
        compose.mainClock.autoAdvance = false
        ask("Pomme retirée")

        compose.onNodeWithText("Pomme retirée").performTouchInput { click() }
        compose.onNodeWithText("Pomme retirée").performTouchInput {
            down(centerRight)
            repeat(60) { moveBy(Offset(-8f, 0f)) }
            up()
        }
        frames()
        assertEquals(emptyList<String>(), touched)

        compose.onNodeWithText("Annuler").performTouchInput { click() }
        frames()
        assertEquals(listOf("Pomme retirée" to true), answers)
    }

    private fun ask(message: String) {
        compose.runOnIdle { scope.launch { answers += message to state.showUndo(message, "Annuler") } }
        frames()
    }

    private fun frames() = repeat(3) { compose.mainClock.advanceTimeByFrame() }

    private fun show(accessibility: AccessibilityManager? = null) {
        compose.setContent {
            scope = rememberCoroutineScope()
            LowCalcTheme(darkTheme = false) {
                CompositionLocalProvider(
                    LocalAccessibilityManager provides (accessibility ?: LocalAccessibilityManager.current),
                ) {
                    UndoHost(state)
                }
            }
        }
        compose.mainClock.autoAdvance = false
    }
}
