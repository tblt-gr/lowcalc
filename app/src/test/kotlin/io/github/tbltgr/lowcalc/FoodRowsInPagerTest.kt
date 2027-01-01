package io.github.tbltgr.lowcalc

import androidx.activity.ComponentActivity
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.lifecycle.SavedStateHandle
import androidx.navigation.compose.rememberNavController
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme
import io.github.tbltgr.lowcalc.core.domain.food.Food
import io.github.tbltgr.lowcalc.core.domain.food.FoodOrigin
import io.github.tbltgr.lowcalc.core.domain.nutrition.FoodBase
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrients
import io.github.tbltgr.lowcalc.feature.foods.FoodsViewModel
import io.github.tbltgr.lowcalc.feature.settings.SettingsViewModel
import io.github.tbltgr.lowcalc.navigation.AppNavHost
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_QUALIFIERS
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_SDK
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Instant

private const val ASK = "Archiver «\u00A0Riz\u00A0»\u00A0?"
private const val STEPS = 10

private val Rice =
    Food(
        id = 1,
        name = "Riz",
        base = FoodBase.G100,
        barcode = null,
        nutrients = Nutrients(emptyMap()),
        origin = FoodOrigin.MANUAL,
        createdAt = Instant.EPOCH,
        updatedAt = Instant.EPOCH,
        archivedAt = null,
    )

/** The list of the foods inside the pager of the app, with real touches. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [SCREENSHOT_SDK], qualifiers = SCREENSHOT_QUALIFIERS)
class FoodRowsInPagerTest {
    @get:Rule(order = 0)
    val bareActivity = BareActivityRule()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val foods = FakeFoodRepository(Rice)

    private fun row() = compose.onNodeWithContentDescription("Riz, ", substring = true)

    private fun showFoods() {
        val pages =
            fakedPages(
                settings = SettingsViewModel(FakeProfileRepository()),
                foods = FoodsViewModel(foods, SavedStateHandle()),
            )
        compose.setContent {
            LowCalcTheme(darkTheme = false) { AppNavHost(rememberNavController(), page = pages) }
        }
        compose.tab("Aliments").performClick()
        compose.waitForIdle()
    }

    /** A drag of a whole width, to the right when [direction] is 1, at the height of [from]. */
    private fun drag(
        from: Offset,
        direction: Float,
    ) {
        compose.onRoot().performTouchInput {
            down(Offset(centerX, from.y))
            repeat(STEPS) { moveBy(Offset(direction * width / STEPS, 0f)) }
            up()
        }
        compose.waitForIdle()
    }

    private fun centreOfRow() = row().fetchSemanticsNode().boundsInRoot.center

    @Test
    fun aSwipeLeftOnAFoodAsksToArchiveItAndStaysOnTheTab() {
        showFoods()

        drag(centreOfRow(), -1f)

        compose.onNodeWithText(ASK).assertIsDisplayed()
        compose.tab("Aliments").assertIsSelected()
    }

    @Test
    fun aSwipeRightOnAFoodDoesNothingAndStaysOnTheTab() {
        showFoods()

        drag(centreOfRow(), 1f)

        compose.onNodeWithText(ASK).assertDoesNotExist()
        compose.tab("Aliments").assertIsSelected()
        row().assertIsDisplayed()
    }

    // Proves that the drags above would have changed tab, had the row let them through.
    @Test
    fun theSameDragsAboveTheListChangeTab() {
        showFoods()
        val title =
            compose
                .onNodeWithText("Valeurs pour 100\u00A0g, sauf mention")
                .fetchSemanticsNode()
                .boundsInRoot.center

        drag(title, 1f)

        compose.tab("Repas").assertIsSelected()
    }

    // A lazy list keeps the item of a row that is gone, to use it again.
    @Test
    fun aFoodThatLeavesTheListUnderADragChangesNoTab() {
        showFoods()
        val from = centreOfRow()
        compose.onRoot().performTouchInput {
            down(from)
            moveBy(Offset(width * 0.1f, 0f))
        }
        compose.waitForIdle()

        runBlocking { foods.archive(Rice.id) }
        compose.waitForIdle()
        row().assertDoesNotExist()
        compose.onRoot().performTouchInput {
            repeat(STEPS) { moveBy(Offset(width / STEPS.toFloat(), 0f)) }
            up()
        }
        compose.waitForIdle()

        compose.tab("Aliments").assertIsSelected()
    }

    @Test
    fun theMessageStillRestoresItsFoodAfterAnotherTab() {
        showFoods()
        drag(centreOfRow(), -1f)
        compose.onNodeWithText("Archiver").performClick()
        row().assertDoesNotExist()

        compose.tab("Journée").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("«\u00A0Riz\u00A0» archivé").assertIsNotDisplayed()
        compose.tab("Aliments").performClick()
        compose.onNodeWithText("Annuler").performClick()

        row().assertIsDisplayed()
    }
}
