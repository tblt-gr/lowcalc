package io.github.tbltgr.lowcalc.feature.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import com.dropbox.differ.SimpleImageComparator
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.robolectric.RuntimeEnvironment

// As strict as captureScreenshot: no pixel may differ.
private val Strict =
    RoborazziOptions(
        compareOptions =
            RoborazziOptions.CompareOptions(
                changeThreshold = 0f,
                imageComparator = SimpleImageComparator(maxDistance = 0f),
            ),
    )

// Long enough for a sheet to have risen.
private const val SETTLED_MILLIS = 2_000L

/**
 * Records or verifies the whole screen, sheets included, which have a window of their own. [then]
 * acts on the screen before it is captured. A spinner never ends: [spinning] moves the clock by hand,
 * so that it is always drawn at the same point of its turn.
 */
@OptIn(ExperimentalRoborazziApi::class)
internal fun ComposeContentTestRule.captureWholeScreen(
    name: String,
    fontScale: Float,
    spinning: Boolean = false,
    then: () -> Unit = {},
    content: @Composable () -> Unit,
) {
    RuntimeEnvironment.setFontScale(fontScale)
    mainClock.autoAdvance = !spinning
    setContent(content)
    if (spinning) mainClock.advanceTimeBy(SETTLED_MILLIS)
    then()
    if (!spinning) waitForIdle()
    captureScreenRoboImage("$name.png", roborazziOptions = Strict)
}
