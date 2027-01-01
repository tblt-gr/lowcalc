package io.github.tbltgr.lowcalc.feature.foods

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import com.dropbox.differ.SimpleImageComparator
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureScreenRoboImage
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme
import io.github.tbltgr.lowcalc.core.domain.nutrition.FoodBase
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient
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
import java.time.Instant

private val Yoghurt =
    stored(
        name = "Yaourt à la vanille",
        barcode = "3000000000017",
        values =
            arrayOf(
                Nutrient.ENERGY to 94.0,
                Nutrient.PROTEIN to 3.6,
                Nutrient.CARBS to 14.5,
                Nutrient.FAT to 2.4,
                Nutrient.SALT to 0.13,
                Nutrient.SUGAR to 13.9,
                Nutrient.FREE_SUGAR to 9.5,
            ),
    )

private val Stored = formOf(Yoghurt, locked = false)

private val New = FoodFormState(status = FormStatus.READY)

private val Errors =
    New.copy(
        tried = true,
        input =
            FoodInput(
                name = "Compote de pommes et de poires sans sucres ajoutés, ".repeat(4),
                base = FoodBase.ML100,
                numbers =
                    mapOf(
                        Nutrient.ENERGY to "901",
                        Nutrient.PROTEIN to "101",
                        Nutrient.CARBS to "1,2,3",
                        Nutrient.SALT to "-1",
                    ),
                freeSugar = FreeSugarKind.ALL,
            ),
    )

private val FreeSugarAbove =
    Stored.copy(
        tried = true,
        input = Stored.input.copy(numbers = Stored.input.numbers + (Nutrient.FREE_SUGAR to "15")),
    )

private val Warned = Stored.copy(input = Stored.input.copy(numbers = Stored.input.numbers + (Nutrient.ENERGY to "300")))

private val Locked = Stored.copy(locked = true)

private val Holder = stored(id = 2, name = "Compote de pommes de la maison", barcode = "3000000000017")

private val Taken =
    New.copy(
        barcode = "3000000000017",
        barcodeTaken = Holder,
        input = Stored.input.copy(freeSugar = null),
    )

private val TakenArchived = Taken.copy(barcodeTaken = Holder.copy(archivedAt = Instant.EPOCH))

private val Failed = Stored.copy(failure = FormFailure.SAVE, failures = 1)

/** Every state of the form. The tall images show the whole of it; the others, what a phone shows. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [SCREENSHOT_SDK], qualifiers = SCREENSHOT_QUALIFIERS)
class FoodFormScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun newLight() = screen("food_form_new_light", New)

    @Test
    fun newDark() = screen("food_form_new_dark", New, dark = true)

    @Test
    fun newLightAtTwiceTheTextSize() = screen("food_form_new_light_200", New, fontScale = 2f)

    @Test
    fun newDarkAtTwiceTheTextSize() = screen("food_form_new_dark_200", New, dark = true, fontScale = 2f)

    @Test
    fun wholeLight() = screen("food_form_whole_light", Stored, height = 1200)

    @Test
    fun wholeDark() = screen("food_form_whole_dark", Stored, dark = true, height = 1200)

    @Test
    fun wholeLightAtTwiceTheTextSize() = screen("food_form_whole_light_200", Stored, fontScale = 2f, height = 1650)

    @Test
    fun errorsLight() = screen("food_form_errors_light", Errors, height = 1310)

    @Test
    fun errorsDark() = screen("food_form_errors_dark", Errors, dark = true, height = 1310)

    @Test
    fun errorsDarkAtTwiceTheTextSize() =
        screen("food_form_errors_dark_200", Errors, dark = true, fontScale = 2f, height = 2060)

    @Test
    fun freeSugarAboveLight() = screen("food_form_free_sugar_above_light", FreeSugarAbove, height = 1220)

    @Test
    fun warningLight() = screen("food_form_warning_light", Warned)

    @Test
    fun warningDarkAtTwiceTheTextSize() =
        screen("food_form_warning_dark_200", Warned, dark = true, fontScale = 2f, height = 1300)

    @Test
    fun lockedDark() = screen("food_form_locked_dark", Locked, dark = true)

    @Test
    fun lockedLightAtTwiceTheTextSize() = screen("food_form_locked_light_200", Locked, fontScale = 2f, height = 1300)

    @Test
    fun barcodeTakenLight() = screen("food_form_barcode_taken_light", Taken)

    @Test
    fun barcodeArchivedDarkAtTwiceTheTextSize() =
        screen("food_form_barcode_archived_dark_200", TakenArchived, dark = true, fontScale = 2f)

    @Test
    fun saveFailedLightAtTwiceTheTextSize() = screen("food_form_failed_light_200", Failed, fontScale = 2f)

    @Test
    fun savingDark() = screen("food_form_saving_dark", Stored.copy(busy = true), dark = true)

    @Test
    fun loadingLight() = screen("food_form_loading_light", FoodFormState(id = 1))

    @Test
    fun goneLight() = screen("food_form_gone_light", FoodFormState(id = 1, status = FormStatus.GONE))

    @Test
    fun unreadableDarkAtTwiceTheTextSize() =
        screen(
            "food_form_unreadable_dark_200",
            FoodFormState(id = 1, status = FormStatus.UNREADABLE),
            dark = true,
            fontScale = 2f,
        )

    @Test
    fun sheetLight() = sheet("food_form_sheet_light", dark = false)

    @Test
    fun sheetDarkAtTwiceTheTextSize() = sheet("food_form_sheet_dark_200", dark = true, fontScale = 2f)

    @Test
    fun leaveSheetLight() = sheet("food_form_leave_light", dark = false, state = Warned.copy(asksLeave = true))

    @Test
    fun leaveSheetDarkAtTwiceTheTextSize() =
        sheet("food_form_leave_dark_200", dark = true, fontScale = 2f, state = Warned.copy(asksLeave = true))

    @Test
    fun archiveChangedSheetLight() =
        sheet("food_form_sheet_changed_light", dark = false, state = Warned.copy(asksArchive = true))

    @Test
    fun shortLandscape() {
        RuntimeEnvironment.setQualifiers("w800dp-h360dp-land-xhdpi")
        captureScreenshot("food_form_short_light", 1f) { Shown(Errors, dark = false) }
    }

    private fun screen(
        name: String,
        state: FoodFormState,
        dark: Boolean = false,
        fontScale: Float = 1f,
        height: Int? = null,
    ) {
        height?.let { RuntimeEnvironment.setQualifiers("+h${it}dp") }
        captureScreenshot(name, fontScale) { Shown(state, dark) }
    }

    @Composable
    private fun Shown(
        state: FoodFormState,
        dark: Boolean,
    ) {
        LowCalcTheme(dark) { FoodFormScreen(state, FoodFormActions()) }
    }

    // A sheet has a window of its own: the whole screen is captured.
    @OptIn(ExperimentalRoborazziApi::class)
    private fun sheet(
        name: String,
        dark: Boolean,
        fontScale: Float = 1f,
        state: FoodFormState = Stored.copy(asksArchive = true),
    ) {
        RuntimeEnvironment.setFontScale(fontScale)
        compose.setContent { Shown(state, dark) }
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
