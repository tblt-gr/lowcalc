package io.github.tbltgr.lowcalc.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_QUALIFIERS
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_SDK
import io.github.tbltgr.lowcalc.screenshot.captureScreenshot
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [SCREENSHOT_SDK], qualifiers = SCREENSHOT_QUALIFIERS)
class ComponentScreenshotTest {
    @Test
    fun light() = board("components_light", dark = false)

    @Test
    fun dark() = board("components_dark", dark = true)

    @Test
    fun lightAtTwiceTheTextSize() = board("components_light_200", dark = false, fontScale = 2f)

    // On a board, the chosen option is too few pixels to exceed the tolerance: a change of the
    // accent colour would pass. In these two narrow images it is about 1 % of the pixels.
    @Test
    fun choiceLight() = choice("icon_choice_light", dark = false)

    @Test
    fun choiceDark() = choice("icon_choice_dark", dark = true)

    private fun board(
        name: String,
        dark: Boolean,
        fontScale: Float = 1f,
    ) = captureScreenshot(name, fontScale) {
        LowCalcTheme(dark) { ComponentBoard() }
    }

    private fun choice(
        name: String,
        dark: Boolean,
    ) = captureScreenshot(name) {
        LowCalcTheme(dark) {
            // The background shows in the corners of the card.
            ThemeChoiceSample(Modifier.width(216.dp).background(LowCalcTheme.colors.background))
        }
    }
}
