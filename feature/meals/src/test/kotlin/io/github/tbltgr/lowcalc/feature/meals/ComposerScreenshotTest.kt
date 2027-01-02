package io.github.tbltgr.lowcalc.feature.meals

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import com.dropbox.differ.SimpleImageComparator
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureScreenRoboImage
import io.github.tbltgr.lowcalc.core.domain.nutrition.FoodBase
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient
import org.junit.Test
import org.robolectric.RuntimeEnvironment

private const val LARGE = 2f
private const val ADD = "Aliment"
private const val ARCHIVE = "Archiver"

/** The composer and its picker, as recorded images. The whole screen is taken, sheets included. */
internal class ComposerScreenshotTest : ComposerRouteTest() {
    @OptIn(ExperimentalRoborazziApi::class)
    private fun capture(name: String) {
        compose.waitForIdle()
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

    private fun open(
        id: Long? = null,
        dark: Boolean = false,
        fontScale: Float = 1f,
    ) {
        RuntimeEnvironment.setFontScale(fontScale)
        show(id, dark)
    }

    // Without a touch, whose ripple would be caught half way, never twice the same.
    private fun click(text: String) {
        compose.onNodeWithText(text).performSemanticsAction(SemanticsActions.OnClick)
        rest()
    }

    private fun scrollTo(text: String) {
        compose.onNodeWithText(text).performScrollTo()
        compose.waitForIdle()
    }

    private fun composer(
        name: String,
        id: Long? = null,
        dark: Boolean = false,
        fontScale: Float = 1f,
    ) {
        open(id, dark, fontScale)
        capture(name)
    }

    private fun lines(
        name: String,
        dark: Boolean = false,
        fontScale: Float = 1f,
    ) {
        open(1, dark, fontScale)
        // The widest quantity a line shows whole.
        if (!dark) type(MILK_QUANTITY, "1250,5")
        scrollTo(ARCHIVE)
        capture(name)
    }

    private fun expanded(
        name: String,
        dark: Boolean = false,
        fontScale: Float = 1f,
    ) {
        open(1, dark, fontScale)
        line("Œuf").performSemanticsAction(SemanticsActions.Expand)
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Retirer, Œuf").performScrollTo()
        capture(name)
    }

    private fun errors(
        name: String,
        dark: Boolean = false,
        fontScale: Float = 1f,
    ) {
        open(1, dark, fontScale)
        type(MEAL_NAME, "")
        type(OATS_QUANTITY, "")
        click(SAVE_MEAL)
        // At a large text size the error of the quantity is under what is in sight.
        compose.onNodeWithText("Entre une quantité supérieure à 0.", useUnmergedTree = true).performScrollTo()
        capture(name)
    }

    private fun picker(
        name: String,
        dark: Boolean = false,
        fontScale: Float = 1f,
    ) {
        foods.put(food(4, "Soupe de légumes du jardin aux lentilles", Nutrient.ENERGY to 40.0, base = FoodBase.ML100))
        open(dark = dark, fontScale = fontScale)
        click(ADD)
        capture(name)
    }

    @Test
    fun newLight() = composer("composer_new_light")

    @Test
    fun newAtTwiceTheTextSizeDark() = composer("composer_new_dark_200", dark = true, fontScale = LARGE)

    @Test
    fun totalsLight() = composer("composer_light", id = 1)

    @Test
    fun totalsDark() = composer("composer_dark", id = 1, dark = true)

    @Test
    fun totalsAtTwiceTheTextSize() = composer("composer_light_200", id = 1, fontScale = LARGE)

    @Test
    fun totalsAtTwiceTheTextSizeDark() = composer("composer_dark_200", id = 1, dark = true, fontScale = LARGE)

    @Test
    fun linesLight() = lines("composer_lines_light")

    @Test
    fun linesDark() = lines("composer_lines_dark", dark = true)

    @Test
    fun linesAtTwiceTheTextSize() = lines("composer_lines_light_200", fontScale = LARGE)

    @Test
    fun linesAtTwiceTheTextSizeDark() = lines("composer_lines_dark_200", dark = true, fontScale = LARGE)

    @Test
    fun expandedLight() = expanded("composer_expanded_light")

    @Test
    fun expandedAtTwiceTheTextSizeDark() = expanded("composer_expanded_dark_200", dark = true, fontScale = LARGE)

    @Test
    fun errorsDark() = errors("composer_errors_dark", dark = true)

    @Test
    fun errorsAtTwiceTheTextSize() = errors("composer_errors_light_200", fontScale = LARGE)

    @Test
    fun pickerLight() = picker("picker_light")

    @Test
    fun pickerDark() = picker("picker_dark", dark = true)

    @Test
    fun pickerAtTwiceTheTextSize() = picker("picker_light_200", fontScale = LARGE)

    @Test
    fun pickerAtTwiceTheTextSizeDark() = picker("picker_dark_200", dark = true, fontScale = LARGE)

    @Test
    fun noFoodAtTwiceTheTextSize() {
        foods.clear()
        open(fontScale = LARGE)
        click(ADD)
        capture("picker_empty_light_200")
    }

    @Test
    fun leaveSheetLight() {
        open()
        type(MEAL_NAME, "Goûter")
        compose.onNodeWithContentDescription("Fermer").performSemanticsAction(SemanticsActions.OnClick)
        capture("composer_leave_light")
    }

    @Test
    fun archiveSheetAtTwiceTheTextSizeDark() {
        open(1, dark = true, fontScale = LARGE)
        type(MEAL_NAME, "Goûter")
        click(ARCHIVE)
        capture("composer_archive_dark_200")
    }
}
