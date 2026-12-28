package io.github.tbltgr.lowcalc.screenshot

import androidx.compose.runtime.Composable
import com.dropbox.differ.SimpleImageComparator
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import org.robolectric.RuntimeEnvironment

// A screenshot test runs on Robolectric with native graphics, on this SDK and this screen:
// the images then do not depend on the machine.
const val SCREENSHOT_SDK = 37
const val SCREENSHOT_QUALIFIERS = "fr-rFR-w360dp-h800dp-notlong-notround-port-notnight-xhdpi"

private val Options =
    RoborazziOptions(
        compareOptions =
            RoborazziOptions.CompareOptions(
                // Share of the pixels allowed to differ.
                changeThreshold = 0.005f,
                // Any change of a pixel counts, however slight: the default forgives a shade.
                imageComparator = SimpleImageComparator(maxDistance = 0f),
            ),
    )

/** Records or verifies `src/test/screenshots/<name>.png` of the module. */
fun captureScreenshot(
    name: String,
    fontScale: Float = 1f,
    content: @Composable () -> Unit,
) {
    RuntimeEnvironment.setFontScale(fontScale)
    captureRoboImage("src/test/screenshots/$name.png", roborazziOptions = Options, content = content)
}
