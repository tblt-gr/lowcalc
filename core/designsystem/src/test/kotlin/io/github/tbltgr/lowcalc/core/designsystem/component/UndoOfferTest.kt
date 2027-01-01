package io.github.tbltgr.lowcalc.core.designsystem.component

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.AccessibilityManager
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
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
import org.robolectric.shadows.ShadowSystemClock
import java.time.Duration

private const val MESSAGE = "Pomme retirée"

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [SCREENSHOT_SDK], qualifiers = SCREENSHOT_QUALIFIERS)
class UndoOfferTest {
    @get:Rule
    val compose = createComposeRule()

    private var item by mutableStateOf<UndoableItem?>(null)
    private val calls = mutableListOf<String>()

    private fun content(accessibility: AccessibilityManager? = null): @Composable () -> Unit =
        {
            LowCalcTheme(darkTheme = false) {
                val manager = accessibility ?: LocalAccessibilityManager.current
                CompositionLocalProvider(LocalAccessibilityManager provides manager) {
                    Offer()
                }
            }
        }

    @Composable
    private fun Offer() {
        UndoOffer(
            item = item,
            message = item?.let { "${it.name} retirée" },
            undoLabel = "Annuler",
            onUndo = {
                calls += "undo ${it.id}"
                item = null
            },
            onClose = {
                calls += "close ${it.id}"
                item = null
            },
        )
    }

    private fun offer() {
        compose.runOnIdle { item = UndoableItem(1, "Pomme") }
        compose.waitForIdle()
    }

    @Test
    fun theButtonUndoesTheItemOfTheMessage() {
        compose.setContent(content())
        offer()

        compose.onNodeWithText("Annuler").performClick()
        compose.waitForIdle()

        assertEquals(listOf("undo 1"), calls)
        compose.onNodeWithText(MESSAGE).assertDoesNotExist()
    }

    @Test
    fun aMessageThatGoesByItselfCloses() {
        compose.setContent(content())
        offer()

        compose.mainClock.advanceTimeBy(5_100)

        compose.onNodeWithText(MESSAGE).assertDoesNotExist()
        assertEquals(listOf("close 1"), calls)
    }

    @Test
    fun aRotationSoonAfterShowsTheMessageAgain() {
        val restoration = StateRestorationTester(compose)
        restoration.setContent(content())
        offer()
        ShadowSystemClock.advanceBy(Duration.ofSeconds(9))

        restoration.emulateSavedInstanceStateRestore()

        compose.onNodeWithText(MESSAGE).assertIsDisplayed()
        assertEquals(emptyList<String>(), calls)
    }

    @Test
    fun theMessageIsNotShownAgainMoreThanTenSecondsAfter() {
        val restoration = StateRestorationTester(compose)
        restoration.setContent(content())
        offer()
        ShadowSystemClock.advanceBy(Duration.ofSeconds(11))

        restoration.emulateSavedInstanceStateRestore()

        compose.onNodeWithText(MESSAGE).assertDoesNotExist()
        assertEquals(listOf("close 1"), calls)
    }

    @Test
    fun theLimitFollowsALongerAccessibilityTimeout() {
        val restoration = StateRestorationTester(compose)
        restoration.setContent(content(timeout(30_000)))
        offer()
        ShadowSystemClock.advanceBy(Duration.ofSeconds(25))

        restoration.emulateSavedInstanceStateRestore()

        compose.onNodeWithText(MESSAGE).assertIsDisplayed()
        assertEquals(emptyList<String>(), calls)
    }

    @Test
    fun pastALongerAccessibilityTimeoutTheMessageIsNotShownAgain() {
        val restoration = StateRestorationTester(compose)
        restoration.setContent(content(timeout(30_000)))
        offer()
        ShadowSystemClock.advanceBy(Duration.ofSeconds(31))

        restoration.emulateSavedInstanceStateRestore()

        compose.onNodeWithText(MESSAGE).assertDoesNotExist()
        assertEquals(listOf("close 1"), calls)
    }

    private fun timeout(millis: Long) =
        object : AccessibilityManager {
            override fun calculateRecommendedTimeoutMillis(
                originalTimeoutMillis: Long,
                containsIcons: Boolean,
                containsText: Boolean,
                containsControls: Boolean,
            ): Long = maxOf(originalTimeoutMillis, millis)
        }
}
