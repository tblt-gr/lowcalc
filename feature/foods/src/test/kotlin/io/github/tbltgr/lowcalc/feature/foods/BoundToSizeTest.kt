package io.github.tbltgr.lowcalc.feature.foods

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_QUALIFIERS
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_SDK
import kotlinx.coroutines.awaitCancellation
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

// Longer than a size has to stay to be taken.
private const val STILL_ENOUGH = 1_000L

/** What is bound to the size of a view, as the camera is, whose crop is that of the view when it is bound. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [SCREENSHOT_SDK], qualifiers = SCREENSHOT_QUALIFIERS)
class BoundToSizeTest {
    @get:Rule
    val compose = createComposeRule()

    private var height by mutableStateOf(300.dp)
    private var bound = 0
    private var unbound = 0

    private fun show() {
        compose.setContent {
            BoundToSize(
                key = Unit,
                bind = {
                    bound++
                    try {
                        awaitCancellation()
                    } finally {
                        unbound++
                    }
                },
            ) { Box(it.size(100.dp, height)) }
        }
        pass(STILL_ENOUGH)
    }

    private fun pass(millis: Long) {
        compose.mainClock.advanceTimeBy(millis)
        compose.waitForIdle()
    }

    private fun resize(height: Dp) {
        this.height = height
        compose.waitForIdle()
    }

    @Test
    fun itIsBoundOnceTheViewHasItsSize() {
        show()

        assertEquals(1, bound)
        assertEquals(0, unbound)
    }

    @Test
    fun anotherSizeBindsAgain() {
        show()

        resize(500.dp)
        pass(STILL_ENOUGH)

        assertEquals(2, bound)
        assertEquals(1, unbound)
    }

    // As while a keyboard leaves.
    @Test
    fun aSizeThatKeepsChangingIsBoundOnce() {
        show()
        compose.mainClock.autoAdvance = false

        listOf(320, 360, 420, 480).forEach {
            compose.runOnUiThread {
                height = it.dp
                Snapshot.sendApplyNotifications()
            }
            compose.mainClock.advanceTimeBy(50)
        }
        compose.mainClock.autoAdvance = true
        pass(STILL_ENOUGH)

        assertEquals(2, bound)
        assertEquals(1, unbound)
    }
}
