package io.github.tbltgr.lowcalc

import android.database.SQLException
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme
import io.github.tbltgr.lowcalc.core.domain.settings.ThemeMode
import io.github.tbltgr.lowcalc.feature.settings.SettingsViewModel
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_QUALIFIERS
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_SDK
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val DAY = "Le suivi de la journée arrive bientôt."
private const val MEALS = "Tes repas enregistrés seront ici."
private const val FOODS = "Ajoute ton premier aliment avec le bouton plus."

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [SCREENSHOT_SDK], qualifiers = SCREENSHOT_QUALIFIERS)
class LowCalcAppTest {
    @get:Rule(order = 0)
    val bareActivity = BareActivityRule()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val composed = mutableSetOf<Tab>()

    private fun show(mode: ThemeMode? = ThemeMode.SYSTEM) {
        val settings = SettingsViewModel(FakeProfileRepository(mode))
        val pages = fakedPages(settings)
        compose.setContent { App(pages) }
    }

    @Composable
    private fun App(pages: @Composable (Tab) -> Unit) {
        LowCalcTheme(darkTheme = false) {
            AppShell { tab ->
                composed += tab
                pages(tab)
            }
        }
    }

    private fun swipeLeft() = compose.onRoot().performTouchInput { swipeLeft() }

    private fun back() {
        // The tap before it has to be composed, as it has been for anyone pressing Back.
        compose.waitForIdle()
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
    }

    @Test
    fun theAppStartsOnTheDay() {
        show()

        compose.onNodeWithText(DAY).assertIsDisplayed()
        compose.tab("Journée").assertIsSelected()
        listOf("Repas", "Aliments", "Réglages").forEach { compose.tab(it).assertIsNotSelected() }
    }

    @Test
    fun tappingMealsThenSwipingLeftReachesFoods() {
        show()

        compose.tab("Repas").performClick()
        compose.onNodeWithText(MEALS).assertIsDisplayed()
        swipeLeft()

        compose.onNodeWithText(FOODS).assertIsDisplayed()
        compose.tab("Aliments").assertIsSelected()
    }

    @Test
    fun swipingRightGoesBackOneTab() {
        show()
        compose.tab("Repas").performClick()

        compose.onRoot().performTouchInput { swipeRight() }

        compose.onNodeWithText(DAY).assertIsDisplayed()
    }

    @Test
    fun backFromAnotherTabReturnsToTheDayThenLeaves() {
        show()
        compose.tab("Aliments").performClick()

        back()

        compose.onNodeWithText(DAY).assertIsDisplayed()
        compose.tab("Journée").assertIsSelected()
        assertFalse(compose.activity.isFinishing)

        back()

        assertTrue(compose.activity.isFinishing)
    }

    @Test
    fun onTheDayBackIsLeftToTheSystem() {
        show()

        compose.runOnUiThread {
            // Nothing intercepts it, so the system can show its predictive animation.
            assertFalse(compose.activity.onBackPressedDispatcher.hasEnabledCallbacks())
        }
        compose.tab("Repas").performClick()
        compose.waitForIdle()
        compose.runOnUiThread {
            assertTrue(compose.activity.onBackPressedDispatcher.hasEnabledCallbacks())
        }
    }

    @Test
    fun theTabSurvivesStateRestoration() {
        val restoration = StateRestorationTester(compose)
        val pages = fakedPages(SettingsViewModel(FakeProfileRepository()))
        restoration.setContent { App(pages) }
        compose.tab("Aliments").performClick()

        restoration.emulateSavedInstanceStateRestore()

        compose.onNodeWithText(FOODS).assertIsDisplayed()
        compose.tab("Aliments").assertIsSelected()
    }

    @Test
    fun tappingAFarTabComposesNoPageInBetween() {
        show()

        compose.tab("Réglages").performClick()
        compose.waitForIdle()

        assertEquals(setOf(Tab.DAY, Tab.SETTINGS), composed)
        compose.onNodeWithText("Thème").assertIsDisplayed()
    }

    @Test
    fun theSettingsShowTheThemeChoiceAndTheVersion() {
        show(ThemeMode.LIGHT)
        compose.tab("Réglages").performClick()

        compose.onNodeWithText("Appareil").assertIsNotSelected()
        compose.onNodeWithText("Clair").assertIsSelected()
        compose.onNodeWithText("Sombre").performClick()
        compose.onNodeWithText("Sombre").assertIsSelected()
        compose.onNodeWithText("Version $TEST_VERSION").assertIsDisplayed()
    }

    @Test
    fun aThemeThatCannotBeSavedIsSaidUnderTheChoiceUntilOneIsSaved() {
        val repository = FakeProfileRepository()
        val pages = fakedPages(SettingsViewModel(repository))
        compose.setContent { App(pages) }
        compose.tab("Réglages").performClick()
        val message = compose.onNodeWithText("Le thème n’a pas pu être enregistré.")
        repository.writeFailure = SQLException("disk is full")

        compose.onNodeWithText("Sombre").performClick()

        message.assertIsDisplayed()
        message.assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
        compose.onNodeWithText("Appareil").assertIsSelected()
        // A screen reader announces the message when its node appears: each failure needs a new one.
        val first = message.fetchSemanticsNode().id
        compose.onNodeWithText("Sombre").performClick()
        assertNotEquals(first, message.fetchSemanticsNode().id)
        repository.writeFailure = null
        compose.onNodeWithText("Sombre").performClick()
        message.assertDoesNotExist()
        compose.onNodeWithText("Sombre").assertIsSelected()
    }

    // A swipe cut short by the recreation of the activity.
    @Test
    fun aRestorationInTheMiddleOfASwipeSettlesOnTheCurrentPage() {
        val restoration = StateRestorationTester(compose)
        val pages = fakedPages(SettingsViewModel(FakeProfileRepository()))
        restoration.setContent { App(pages) }
        compose.onRoot().performTouchInput {
            down(centerRight.copy(x = width * 0.9f))
            moveBy(Offset(-width * 0.3f, 0f))
        }
        compose.waitForIdle()

        restoration.emulateSavedInstanceStateRestore()

        val page = compose.onNodeWithText(DAY, substring = true).fetchSemanticsNode()
        assertEquals(0f, page.positionInRoot.x, 0f)
    }

    @Test
    fun noThemeIsShownAsChosenWhileItLoads() {
        show(mode = null)
        compose.tab("Réglages").performClick()

        listOf("Appareil", "Clair", "Sombre").forEach { compose.onNodeWithText(it).assertIsNotSelected() }
    }

    @Test
    fun eachTabIsAnnouncedOnce() {
        show()

        compose.onAllNodes(isTab).assertCountEquals(Tab.entries.size)
        listOf("Journée", "Repas", "Aliments", "Réglages").forEach { label ->
            val config = compose.tab(label).fetchSemanticsNode().config
            assertEquals(listOf(label), config[SemanticsProperties.Text].map { it.text })
            assertFalse(SemanticsProperties.ContentDescription in config)
        }
    }
}
