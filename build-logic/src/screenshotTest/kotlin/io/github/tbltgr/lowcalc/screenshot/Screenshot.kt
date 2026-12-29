package io.github.tbltgr.lowcalc.screenshot

import androidx.compose.runtime.Composable
import com.dropbox.differ.SimpleImageComparator
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import org.robolectric.RuntimeEnvironment

// A screenshot test runs on Robolectric with native graphics, on this SDK and this screen, so that
// a developer's Linux x86_64 and CI render the same pixels.
const val SCREENSHOT_SDK = 37
const val SCREENSHOT_QUALIFIERS = "fr-rFR-w360dp-h800dp-notlong-notround-port-notnight-xhdpi"

private val Options =
    RoborazziOptions(
        compareOptions =
            RoborazziOptions.CompareOptions(
                // No pixel may differ: a thin line or a lighter weight changes very few of them.
                changeThreshold = 0f,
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
    // The convention plugin makes this path relative to the folder of the images.
    captureRoboImage("$name.png", roborazziOptions = Options, content = content)
}
