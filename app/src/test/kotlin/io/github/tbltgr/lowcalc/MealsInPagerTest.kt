package io.github.tbltgr.lowcalc

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.lifecycle.SavedStateHandle
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme
import io.github.tbltgr.lowcalc.core.domain.meal.SavedMeal
import io.github.tbltgr.lowcalc.feature.meals.MealsViewModel
import io.github.tbltgr.lowcalc.feature.settings.SettingsViewModel
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_QUALIFIERS
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_SDK
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val SHEET_TITLE = "Archiver «\u00A0Porridge\u00A0»\u00A0?"
private const val ARCHIVED = "«\u00A0Porridge\u00A0» archivé"

/** The saved meals in the pager of the app, with real touches. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [SCREENSHOT_SDK], qualifiers = SCREENSHOT_QUALIFIERS)
class MealsInPagerTest {
    @get:Rule(order = 0)
    val bareActivity = BareActivityRule()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun showMeals() {
        val meals =
            MealsViewModel(FakeSavedMealRepository(SavedMeal(1, "Porridge", emptyList(), null)), SavedStateHandle())
        val pages = fakedPages(SettingsViewModel(FakeProfileRepository()), meals = meals)
        compose.setContent { LowCalcTheme(darkTheme = false) { AppShell(page = pages) } }
        compose.tab("Repas").performClick()
        compose.waitForIdle()
    }

    private fun row() = compose.onNodeWithContentDescription("Porridge,", substring = true)

    @Test
    fun aSwipeLeftOnAMealAsksToArchiveItAndKeepsTheTab() {
        showMeals()

        row().performTouchInput { swipeLeft() }

        compose.onNodeWithText(SHEET_TITLE).assertIsDisplayed()
        compose.tab("Repas").assertIsSelected()
    }

    @Test
    fun aSwipeRightOnAMealKeepsTheTabAndAsksNothing() {
        showMeals()

        row().performTouchInput { swipeRight() }

        row().assertIsDisplayed()
        compose.tab("Repas").assertIsSelected()
        compose.onNodeWithText(SHEET_TITLE).assertDoesNotExist()
    }

    @Test
    fun theUndoMessageStillRestoresItsMealAfterAnotherTab() {
        showMeals()
        row().performTouchInput { swipeLeft() }
        compose.onNodeWithText("Archiver").performClick()
        compose.onNodeWithText(ARCHIVED).assertIsDisplayed()

        compose.tab("Réglages").performClick()
        compose.onNodeWithText(ARCHIVED).assertDoesNotExist()
        compose.tab("Repas").performClick()

        compose.onNodeWithText(ARCHIVED).assertIsDisplayed()
        row().assertDoesNotExist()
        compose.onNodeWithText("Annuler").performClick()
        compose.waitForIdle()
        row().assertIsDisplayed()
    }
}
