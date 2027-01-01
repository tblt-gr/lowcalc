package io.github.tbltgr.lowcalc.feature.meals

import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.SavedStateHandle
import com.dropbox.differ.SimpleImageComparator
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureScreenRoboImage
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme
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

private val rows =
    listOf(
        MealRow(1, "Porridge aux fruits", 412.0, 18.0, 55.0, 12.0),
        MealRow(
            2,
            "Salade de lentilles, feta et légumes rôtis du dimanche",
            1280.0,
            42.0,
            null,
            31.0,
        ),
        MealRow(3, "Encas sans étiquette", null, null, null, null),
        MealRow(4, "Anticonstitutionnellement", 9999.0, 999.0, 999.0, 999.0),
    )

private val list = MealsUiState(list = MealList.Loaded("", rows))
private val empty = MealsUiState(list = MealList.Loaded("", emptyList()))
private val noResult =
    MealsUiState(query = "gratin dauphinois", list = MealList.Loaded("gratin dauphinois", emptyList()))
private val unreadable = MealsUiState(list = MealList.Unreadable)
private val notSaved = list.copy(failures = 1)

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [SCREENSHOT_SDK], qualifiers = SCREENSHOT_QUALIFIERS)
class MealsScreenshotTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun listLight() = screen("list_light", list)

    @Test
    fun listDark() = screen("list_dark", list, dark = true)

    @Test
    fun listAtTwiceTheTextSize() = screen("list_light_200", list, fontScale = 2f)

    @Test
    fun listAtTwiceTheTextSizeDark() = screen("list_dark_200", list, dark = true, fontScale = 2f)

    @Test
    fun emptyLight() = screen("empty_light", empty)

    @Test
    fun emptyAtTwiceTheTextSizeDark() = screen("empty_dark_200", empty, dark = true, fontScale = 2f)

    @Test
    fun noResultDark() = screen("no_result_dark", noResult, dark = true)

    @Test
    fun noResultAtTwiceTheTextSize() = screen("no_result_light_200", noResult, fontScale = 2f)

    @Test
    fun unreadableAtTwiceTheTextSize() = screen("unreadable_light_200", unreadable, fontScale = 2f)

    @Test
    fun failedWriteLight() = screen("failed_light", notSaved)

    @Test
    fun failedWriteAtTwiceTheTextSizeDark() = screen("failed_dark_200", notSaved, dark = true, fontScale = 2f)

    @Test
    fun sheetLight() = sheet("sheet_light", dark = false)

    @Test
    fun sheetDark() = sheet("sheet_dark", dark = true)

    @Test
    fun sheetAtTwiceTheTextSize() = sheet("sheet_light_200", dark = false, fontScale = 2f)

    @Test
    fun undoLight() = undo("undo_light", dark = false)

    @Test
    fun undoAtTwiceTheTextSizeDark() = undo("undo_dark_200", dark = true, fontScale = 2f)

    private fun screen(
        name: String,
        state: MealsUiState,
        dark: Boolean = false,
        fontScale: Float = 1f,
    ) = captureScreenshot(name, fontScale) {
        LowCalcTheme(dark) { Screen(state) }
    }

    @Composable
    private fun Screen(state: MealsUiState) {
        MealsScreen(state, {}, { _, _ -> }, {}, {}, {}, {}, {}, Modifier.background(LowCalcTheme.colors.background))
    }

    // A sheet has a window of its own: the whole screen is captured.
    private fun sheet(
        name: String,
        dark: Boolean,
        fontScale: Float = 1f,
    ) {
        show(dark, fontScale)
        askToArchive()
        capture(name)
    }

    private fun undo(
        name: String,
        dark: Boolean,
        fontScale: Float = 1f,
    ) {
        show(dark, fontScale)
        askToArchive()
        compose.onNodeWithText("Archiver").performClick()
        compose.waitForIdle()
        capture(name)
    }

    private fun show(
        dark: Boolean,
        fontScale: Float,
    ) {
        RuntimeEnvironment.setFontScale(fontScale)
        val repository =
            FakeSavedMealRepository(
                meal(1, "Porridge aux fruits"),
                meal(2, "Salade de lentilles, feta et légumes rôtis du dimanche"),
            )
        val viewModel = MealsViewModel(repository, SavedStateHandle())
        compose.setContent {
            LowCalcTheme(dark) {
                MealsRoute(Modifier.background(LowCalcTheme.colors.background), viewModel)
            }
        }
    }

    private fun askToArchive() {
        val row = compose.onNodeWithContentDescription("Salade", substring = true)
        val action = row.fetchSemanticsNode().config[SemanticsActions.CustomActions].single { it.label == "Archiver" }
        compose.runOnUiThread { check(action.action()) }
        compose.waitForIdle()
    }

    @OptIn(ExperimentalRoborazziApi::class)
    private fun capture(name: String) =
        captureScreenRoboImage(
            "$name.png",
            roborazziOptions =
                RoborazziOptions(
                    compareOptions =
                        RoborazziOptions.CompareOptions(
                            changeThreshold = 0f,
                            imageComparator = SimpleImageComparator(maxDistance = 0f),
                        ),
                ),
        )
}
