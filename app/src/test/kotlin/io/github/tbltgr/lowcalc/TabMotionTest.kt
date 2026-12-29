package io.github.tbltgr.lowcalc

import androidx.activity.ComponentActivity
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.test.ComposeUiTestConfig
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme
import io.github.tbltgr.lowcalc.feature.settings.SettingsViewModel
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_QUALIFIERS
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_SDK
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** With system animations off. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [SCREENSHOT_SDK], qualifiers = SCREENSHOT_QUALIFIERS)
class TabMotionTest {
    private object AnimationsOff : MotionDurationScale {
        override val scaleFactor = 0f
    }

    @get:Rule(order = 0)
    val bareActivity = BareActivityRule()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<ComponentActivity>(ComposeUiTestConfig(effectContext = AnimationsOff))

    @Test
    fun aTappedTabIsThereAtOnce() {
        val pages = fakedPages(SettingsViewModel(FakeProfileRepository()))
        compose.setContent {
            LowCalcTheme(darkTheme = false) {
                AppShell(page = pages)
            }
        }
        compose.mainClock.autoAdvance = false

        compose.tab("Repas").performClick()
        repeat(3) { compose.mainClock.advanceTimeByFrame() }

        val page = compose.onNodeWithText("Tes repas enregistrés seront ici.", substring = true)
        assertEquals(0f, page.fetchSemanticsNode().boundsInRoot.left, 1f)
    }
}
