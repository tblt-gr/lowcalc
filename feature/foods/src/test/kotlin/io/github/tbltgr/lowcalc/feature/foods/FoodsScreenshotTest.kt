package io.github.tbltgr.lowcalc.feature.foods

import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.lifecycle.SavedStateHandle
import com.dropbox.differ.SimpleImageComparator
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureScreenRoboImage
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme
import io.github.tbltgr.lowcalc.core.domain.nutrition.FoodBase
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_QUALIFIERS
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_SDK
import io.github.tbltgr.lowcalc.screenshot.captureScreenshot
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private val Foods =
    listOf(
        food(1, "Compote de pommes et de poires sans sucres ajoutés de la maison", 68.0, 0.4, 15.0, 0.2),
        food(2, "Flocons d’avoine", 362.0, 13.0, 60.0, 7.0),
        food(3, "Lait demi-écrémé", 46.0, 3.3, 4.8, 1.6, FoodBase.ML100),
        food(4, "Œuf", 72.0, 6.3, 0.4, 5.0, FoodBase.PIECE),
        food(5, "Soupe de grand-mère", null, null, null, null),
        food(6, "Terrine importée", 1234.0, 12.0, 2.0, null),
    )

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [SCREENSHOT_SDK], qualifiers = SCREENSHOT_QUALIFIERS)
class FoodsScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun listLight() = screen("foods_light", dark = false)

    @Test
    fun listDark() = screen("foods_dark", dark = true)

    @Test
    fun listLightAtTwiceTheTextSize() = screen("foods_light_200", dark = false, fontScale = 2f)

    @Test
    fun listDarkAtTwiceTheTextSize() = screen("foods_dark_200", dark = true, fontScale = 2f)

    // What the first screen at this size does not reach: the other bases and the unknown values.
    @Test
    fun lastRowsLightAtTwiceTheTextSize() =
        screen("foods_last_rows_light_200", dark = false, fontScale = 2f, list = FoodList.Read("", Foods.drop(3)))

    @Test
    fun lastRowsDarkAtTwiceTheTextSize() =
        screen("foods_last_rows_dark_200", dark = true, fontScale = 2f, list = FoodList.Read("", Foods.drop(3)))

    @Test
    fun emptyAtTwiceTheTextSize() =
        screen("foods_empty_light_200", dark = false, fontScale = 2f, list = FoodList.Read("", emptyList()))

    @Test
    fun noResultDark() = screen("foods_no_result_dark", dark = true, list = FoodList.Read("quinoa", emptyList()))

    @Test
    fun failures() = screen("foods_failures_light", dark = false, list = FoodList.Unreadable, failures = 1)

    @Test
    fun sheetLight() = sheet("foods_sheet_light", dark = false)

    @Test
    fun sheetDarkAtTwiceTheTextSize() = sheet("foods_sheet_dark_200", dark = true, fontScale = 2f)

    @Test
    fun undoLightAtTwiceTheTextSize() = sheet("foods_undo_light_200", dark = false, fontScale = 2f, confirmed = true)

    @Test
    fun undoDark() = sheet("foods_undo_dark", dark = true, confirmed = true)

    private fun screen(
        name: String,
        dark: Boolean,
        fontScale: Float = 1f,
        list: FoodList = FoodList.Read("", Foods),
        failures: Int = 0,
    ) {
        val query = (list as? FoodList.Read)?.query.orEmpty()
        captureScreenshot(name, fontScale) { Shown(dark, FoodsUiState(query, list, failures = failures)) }
    }

    @Composable
    private fun Shown(
        dark: Boolean,
        state: FoodsUiState,
    ) {
        LowCalcTheme(dark) {
            FoodsScreen(
                state = state,
                onQueryChange = {},
                onAdd = {},
                onOpen = {},
                onAskToArchive = {},
                onConfirmArchive = {},
                onDismissArchive = {},
                onUndo = {},
                onForget = {},
                onReveal = {},
                modifier = Modifier.background(LowCalcTheme.colors.background),
            )
        }
    }

    // A sheet has a window of its own: the whole screen is captured.
    @OptIn(ExperimentalRoborazziApi::class)
    private fun sheet(
        name: String,
        dark: Boolean,
        fontScale: Float = 1f,
        confirmed: Boolean = false,
    ) {
        RuntimeEnvironment.setFontScale(fontScale)
        val viewModel = FoodsViewModel(FakeFoodRepository(*Foods.toTypedArray()), SavedStateHandle())
        compose.setContent {
            LowCalcTheme(dark) {
                FoodsRoute(Modifier.background(LowCalcTheme.colors.background), viewModel)
            }
        }
        compose
            .onNodeWithContentDescription("Compote de pommes", substring = true)
            .performTouchInput { swipeLeft() }
        if (confirmed) compose.onNodeWithText("Archiver").performClick()
        compose.waitForIdle()
        captureScreenRoboImage("$name.png", roborazziOptions = Strict)
    }

    private companion object {
        // As strict as captureScreenshot: no pixel may differ.
        val Strict =
            RoborazziOptions(
                compareOptions =
                    RoborazziOptions.CompareOptions(
                        changeThreshold = 0f,
                        imageComparator = SimpleImageComparator(maxDistance = 0f),
                    ),
            )
    }
}
