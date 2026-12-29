package io.github.tbltgr.lowcalc

import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme
import io.github.tbltgr.lowcalc.feature.settings.SettingsViewModel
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
class AppScreenshotTest {
    @Test
    fun dayLight() = app("day_light", Tab.DAY, dark = false)

    @Test
    fun dayDark() = app("day_dark", Tab.DAY, dark = true)

    @Test
    fun settingsLight() = app("settings_light", Tab.SETTINGS, dark = false)

    @Test
    fun settingsDark() = app("settings_dark", Tab.SETTINGS, dark = true)

    // The one size where the bottom bar changes shape.
    @Test
    fun settingsAtTwiceTheTextSize() = app("settings_light_200", Tab.SETTINGS, dark = false, fontScale = 2f)

    private fun app(
        name: String,
        tab: Tab,
        dark: Boolean,
        fontScale: Float = 1f,
    ) {
        // The images are also shown in the README, so they carry a released version.
        val pages = fakedPages(SettingsViewModel(FakeProfileRepository()), versionName = "0.1.0")
        captureScreenshot(name, fontScale) {
            LowCalcTheme(dark) {
                AppShell(initialTab = tab, page = pages)
            }
        }
    }
}
