package io.github.tbltgr.lowcalc.feature.foods

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.test.junit4.v2.createComposeRule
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
import java.time.Instant

private const val LANDSCAPE = "w800dp-h360dp-land-xhdpi"

private val NewForm = FoodFormState(status = FormStatus.READY, returnsFood = true)

private val Searching = NewForm.copy(scanStep = ScanStep.Searching("3000000000017"))

private val Archived =
    NewForm.copy(
        scanStep = ScanStep.Archived(stored(name = "Yaourt à la vanille", barcode = "3000000000017")),
    )

private fun said(message: ScanMessage) = NewForm.copy(scanMessage = message)

/** The camera screen, with stripes in place of the image, and what the form shows after a scan. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [SCREENSHOT_SDK], qualifiers = SCREENSHOT_QUALIFIERS)
class ScanScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun cameraLight() = camera("scan_camera_light")

    @Test
    fun cameraDark() = camera("scan_camera_dark", dark = true)

    @Test
    fun cameraLightAtTwiceTheTextSize() = camera("scan_camera_light_200", fontScale = 2f)

    @Test
    fun cameraDarkAtTwiceTheTextSize() = camera("scan_camera_dark_200", dark = true, fontScale = 2f)

    @Test
    fun cameraInLandscapeAtTwiceTheTextSize() {
        RuntimeEnvironment.setQualifiers(LANDSCAPE)
        camera("scan_camera_land_light_200", fontScale = 2f)
    }

    @Test
    fun cameraInLandscape() {
        RuntimeEnvironment.setQualifiers(LANDSCAPE)
        camera("scan_camera_land_dark", dark = true)
    }

    @Test
    fun searchingLight() = form("scan_searching_light", Searching)

    @Test
    fun searchingDarkAtTwiceTheTextSize() = form("scan_searching_dark_200", Searching, dark = true, fontScale = 2f)

    @Test
    fun shopLabelLight() = form("scan_shop_label_light", said(ScanMessage.SHOP_LABEL))

    @Test
    fun offlineDarkAtTwiceTheTextSize() =
        form("scan_offline_dark_200", said(ScanMessage.OFFLINE), dark = true, fontScale = 2f)

    @Test
    fun refusedLightAtTwiceTheTextSize() =
        form("scan_refused_light_200", said(ScanMessage.CAMERA_REFUSED), fontScale = 2f)

    @Test
    fun archivedLight() = sheet("scan_archived_light", dark = false)

    @Test
    fun archivedDarkAtTwiceTheTextSize() = sheet("scan_archived_dark_200", dark = true, fontScale = 2f)

    private fun camera(
        name: String,
        dark: Boolean = false,
        fontScale: Float = 1f,
    ) = captureScreenshot(name, fontScale) {
        LowCalcTheme(dark) { CameraScreen(onClose = {}) { Stripes(it) } }
    }

    private fun form(
        name: String,
        state: FoodFormState,
        dark: Boolean = false,
        fontScale: Float = 1f,
    ) = captureScreenshot(name, fontScale) {
        LowCalcTheme(dark) { FoodFormScreen(state, FoodFormActions()) }
    }

    // A sheet has a window of its own: the whole screen is captured.
    @OptIn(ExperimentalRoborazziApi::class)
    private fun sheet(
        name: String,
        dark: Boolean,
        fontScale: Float = 1f,
    ) {
        RuntimeEnvironment.setFontScale(fontScale)
        compose.setContent { LowCalcTheme(dark) { FoodFormScreen(Archived, FoodFormActions()) } }
        compose.waitForIdle()
        captureScreenRoboImage("$name.png", roborazziOptions = Strict)
    }

    // The hardest image to read over: as dark and as light as the theme goes, side by side.
    @Composable
    private fun Stripes(modifier: Modifier = Modifier) {
        val colors = listOf(LowCalcTheme.colors.textPrimary, LowCalcTheme.colors.background)
        val width = LowCalcTheme.spacing.lg
        Canvas(modifier) {
            val stripe = width.toPx()
            var left = 0f
            var index = 0
            while (left < size.width) {
                drawRect(colors[index % 2], Offset(left, 0f), Size(stripe, size.height))
                left += stripe
                index++
            }
        }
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
