package io.github.tbltgr.lowcalc.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_QUALIFIERS
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_SDK
import io.github.tbltgr.lowcalc.screenshot.captureScreenshot
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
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

    // Too narrow for the words of the choice side by side: its options stack.
    @Test
    fun choiceStackedOnANarrowScreen() {
        RuntimeEnvironment.setQualifiers("+w320dp")
        captureScreenshot("icon_choice_stacked_320_200", fontScale = 2f) {
            LowCalcTheme(darkTheme = false) {
                ThemeChoiceSample(
                    Modifier
                        .background(LowCalcTheme.colors.background)
                        .padding(horizontal = LowCalcTheme.spacing.md),
                )
            }
        }
    }

    private fun board(
        name: String,
        dark: Boolean,
        fontScale: Float = 1f,
    ) = captureScreenshot(name, fontScale) {
        LowCalcTheme(dark) { ComponentBoard() }
    }
}
