package io.github.tbltgr.lowcalc

import android.graphics.Insets
import android.view.View
import android.view.WindowInsets
import androidx.activity.ComponentActivity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.lifecycle.SavedStateHandle
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme
import io.github.tbltgr.lowcalc.core.domain.food.Food
import io.github.tbltgr.lowcalc.core.domain.food.FoodOrigin
import io.github.tbltgr.lowcalc.core.domain.nutrition.FoodBase
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrients
import io.github.tbltgr.lowcalc.feature.foods.FoodsViewModel
import io.github.tbltgr.lowcalc.feature.settings.SettingsViewModel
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
import java.time.Instant

private fun food(id: Long) =
    Food(
        id = id,
        name = "Aliment $id",
        base = FoodBase.G100,
        barcode = null,
        nutrients = Nutrients(emptyMap()),
        origin = FoodOrigin.MANUAL,
        createdAt = Instant.EPOCH,
        updatedAt = Instant.EPOCH,
        archivedAt = null,
    )

/** The tabs while a keyboard takes the bottom of the window: the page ends above it, the bar waits under it. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [SCREENSHOT_SDK], qualifiers = SCREENSHOT_QUALIFIERS)
class TabsWithKeyboardTest {
    @get:Rule(order = 0)
    val bareActivity = BareActivityRule()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<ComponentActivity>()

    private lateinit var view: View

    private fun show(vararg foods: Food) {
        val pages =
            fakedPages(
                settings = SettingsViewModel(FakeProfileRepository()),
                foods = FoodsViewModel(FakeFoodRepository(*foods), SavedStateHandle()),
            )
        compose.setContent {
            view = LocalView.current
            LowCalcTheme(darkTheme = false) { AppShell(initialTab = Tab.FOODS, page = pages) }
        }
    }

    private fun keyboard(pixels: Int) {
        compose.runOnUiThread {
            val insets =
                WindowInsets
                    .Builder()
                    .setInsets(WindowInsets.Type.ime(), Insets.of(0, 0, 0, pixels))
                    .setVisible(WindowInsets.Type.ime(), pixels > 0)
                    .build()
            view.dispatchApplyWindowInsets(insets)
        }
        compose.waitForIdle()
    }

    private fun assertTheSearchShowsAbove(pixels: Int) {
        keyboard(pixels)
        val top = compose.onRoot().getBoundsInRoot().bottom - with(compose.density) { pixels.toDp() }
        val search = compose.onNode(hasSetTextAction())
        search.assertIsDisplayed()
        val bounds = search.getBoundsInRoot()
        assertEquals(
            "the search field is cut",
            search.fetchSemanticsNode().size.height,
            search
                .fetchSemanticsNode()
                .boundsInRoot.height
                .toInt(),
        )
        assertTrue("the search field ends at ${bounds.bottom}, the keyboard starts at $top", bounds.bottom <= top)
        // Over the keyboard, the bar would cover the page.
        compose.tab("Aliments").assertDoesNotExist()
    }

    @Test
    fun theBarWaitsUnderTheKeyboardAndComesBack() {
        show()
        val resting = compose.tab("Aliments").getBoundsInRoot()

        assertTheSearchShowsAbove(600)

        keyboard(0)
        compose.tab("Aliments").assertIsDisplayed()
        assertEquals(resting, compose.tab("Aliments").getBoundsInRoot())
    }

    @Test
    fun theEndOfAListIsReachedAboveTheKeyboard() {
        show(*Array(30) { food(it + 1L) })
        keyboard(600)
        val top = compose.onRoot().getBoundsInRoot().bottom - with(compose.density) { 600.toDp() }

        // With fingers, above the keyboard, and well past the end.
        repeat(10) {
            compose.onRoot().performTouchInput { swipeUp(startY = height - 700f, endY = height - 1100f) }
        }

        val last = compose.onNodeWithContentDescription("Aliment 30, ", substring = true)
        last.assertIsDisplayed()
        val bottom = last.getBoundsInRoot().bottom
        assertTrue("the last food ends at $bottom, the keyboard starts at $top", bottom <= top)
    }

    @Test
    fun inLandscapeTheSearchFieldStaysAboveTheKeyboard() {
        RuntimeEnvironment.setQualifiers("w800dp-h360dp-land-xhdpi")
        show()

        assertTheSearchShowsAbove(400)
    }

    @Test
    fun atTwiceTheTextSizeToo() {
        RuntimeEnvironment.setFontScale(2f)
        show()

        assertTheSearchShowsAbove(600)
    }
}
