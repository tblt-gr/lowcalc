package io.github.tbltgr.lowcalc

import androidx.activity.ComponentActivity
import androidx.compose.animation.core.TargetBasedAnimation
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.test.ComposeUiTestConfig
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcMotion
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

/** The same slide with system animations off. */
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

        val page = compose.onNodeWithText("Aucun repas", substring = true)
        assertEquals(0f, page.fetchSemanticsNode().boundsInRoot.left, 1f)
    }
}

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [SCREENSHOT_SDK], qualifiers = SCREENSHOT_QUALIFIERS)
class TabDurationTest {
    @get:Rule(order = 0)
    val bareActivity = BareActivityRule()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun aSlideFollowsTheMediumDurationAndTheEasingOfTheTheme() {
        val pages = fakedPages(SettingsViewModel(FakeProfileRepository()))
        lateinit var motion: LowCalcMotion
        compose.setContent {
            LowCalcTheme(darkTheme = false) {
                motion = LowCalcTheme.motion
                // A page to follow from its first frame: the meals come one frame after theirs.
                AppShell { tab -> if (tab == Tab.MEALS) Text(FOLLOWED, Modifier.fillMaxWidth()) else pages(tab) }
            }
        }
        val width =
            compose
                .onRoot()
                .fetchSemanticsNode()
                .size.width
                .toFloat()
        val message = hasText(FOLLOWED)
        compose.mainClock.autoAdvance = false

        compose.tab("Repas").performClick()
        // Where the page coming in is at each frame, once it has started to move.
        val seen =
            List(FRAMES) {
                compose.mainClock.advanceTimeByFrame()
                compose
                    .onAllNodes(message)
                    .fetchSemanticsNodes()
                    .firstOrNull()
                    ?.positionInRoot
                    ?.x ?: width
            }.dropWhile { it >= width }

        val slide =
            TargetBasedAnimation(
                animationSpec = tween(motion.mediumMillis, easing = motion.easing),
                typeConverter = Float.VectorConverter,
                initialValue = width,
                targetValue = 0f,
            )
        seen.forEachIndexed { index, position ->
            val time = (index + 1) * FRAME_NANOS
            assertEquals("Frame ${index + 1}", slide.getValueFromNanos(time), position, PIXELS)
        }
        assertEquals(0f, seen.last(), 0f)
    }

    private companion object {
        const val FOLLOWED = "Page suivie"
        const val FRAMES = 30
        const val FRAME_NANOS = 16_000_000L

        // The pager scrolls by whole pixels.
        const val PIXELS = 2f
    }
}
