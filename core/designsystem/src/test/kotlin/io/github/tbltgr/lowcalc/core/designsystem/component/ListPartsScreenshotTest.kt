package io.github.tbltgr.lowcalc.core.designsystem.component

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
class ListPartsScreenshotTest {
    @Test
    fun light() = board("list_parts_light", dark = false)

    @Test
    fun dark() = board("list_parts_dark", dark = true)

    @Test
    fun lightAtTwiceTheTextSize() = board("list_parts_light_200", dark = false, fontScale = 2f)

    @Test
    fun darkAtTwiceTheTextSize() = board("list_parts_dark_200", dark = true, fontScale = 2f)

    private fun board(
        name: String,
        dark: Boolean,
        fontScale: Float = 1f,
    ) = captureScreenshot(name, fontScale) {
        LowCalcTheme(dark) { ListPartsBoard() }
    }
}
