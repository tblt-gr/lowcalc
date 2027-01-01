package io.github.tbltgr.lowcalc.feature.foods

import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.UseCaseGroup
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_QUALIFIERS
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_SDK
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** What the camera is asked to show and to read. That the frames are then cropped is seen on a phone only. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [SCREENSHOT_SDK], qualifiers = SCREENSHOT_QUALIFIERS)
class VisibleFramesTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun theFramesReadAreThoseTheViewShows() {
        val view = PreviewView(compose.activity)
        compose.setContent { AndroidView(factory = { view }, modifier = Modifier.size(300.dp, 100.dp)) }
        compose.waitForIdle()
        lateinit var group: UseCaseGroup

        compose.runOnUiThread {
            group = visibleUseCases(view, Preview.Builder().build(), ImageAnalysis.Builder().build())
        }

        assertEquals(Rational(3, 1), group.viewPort?.aspectRatio)
        assertEquals(2, group.useCases.size)
    }
}
