package io.github.tbltgr.lowcalc

import androidx.activity.ComponentActivity
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import io.github.tbltgr.lowcalc.core.designsystem.theme.LightColors
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme
import io.github.tbltgr.lowcalc.feature.settings.SettingsViewModel
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_QUALIFIERS
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_SDK
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val STATUS_BAR = 48
private const val NAVIGATION_BAR = 96
private const val CUTOUT = 80

// The test screen is xhdpi: 2 pixels for 1 dp.
private const val PX_PER_DP = 2

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [SCREENSHOT_SDK], qualifiers = SCREENSHOT_QUALIFIERS)
class BottomBarTest {
    @get:Rule(order = 0)
    val bareActivity = BareActivityRule()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val bar = SemanticsMatcher.keyIsDefined(SemanticsProperties.SelectableGroup)

    @Before
    fun show() {
        val pages = fakedPages(SettingsViewModel(FakeProfileRepository()))
        compose.setContent {
            LowCalcTheme(darkTheme = false) {
                AppShell(page = pages)
            }
        }
    }

    private fun tabs() = compose.onAllNodes(isTab).fetchSemanticsNodes().map { it.boundsInRoot }

    private fun applyInsets() {
        compose.runOnUiThread {
            val insets =
                WindowInsetsCompat
                    .Builder()
                    .setInsets(WindowInsetsCompat.Type.statusBars(), Insets.of(0, STATUS_BAR, 0, 0))
                    .setInsets(WindowInsetsCompat.Type.navigationBars(), Insets.of(0, 0, 0, NAVIGATION_BAR))
                    .setInsets(WindowInsetsCompat.Type.displayCutout(), Insets.of(CUTOUT, 0, 0, 0))
                    .build()
            ViewCompat.dispatchApplyWindowInsets(compose.activity.window.decorView, insets)
        }
        compose.waitForIdle()
    }

    @Test
    fun fourEqualColumnsOf64DpAtTheBottom() {
        val tabs = tabs()
        val screen = compose.onRoot().fetchSemanticsNode().boundsInRoot

        assertEquals(4, tabs.size)
        tabs.forEach {
            assertEquals(screen.width / 4, it.width, 1f)
            assertEquals(64f * PX_PER_DP, it.height, 1f)
            assertEquals(screen.bottom, it.bottom, 1f)
        }
        assertEquals(tabs, tabs.sortedBy { it.left })
    }

    @Test
    fun contentAndBarStayClearOfSystemBarsAndCutout() {
        applyInsets()

        val screen = compose.onRoot().fetchSemanticsNode().boundsInRoot
        val tabs = tabs()
        assertEquals(CUTOUT.toFloat(), tabs.first().left, 1f)
        tabs.forEach { assertEquals(screen.bottom - NAVIGATION_BAR, it.bottom, 1f) }
        // The bar itself goes on behind the navigation bar.
        val group = compose.onNode(bar).fetchSemanticsNode().boundsInRoot
        assertTrue(group.bottom <= screen.bottom - NAVIGATION_BAR + 1)
        val message = compose.onNodeWithText("Pas encore de suivi", substring = true).fetchSemanticsNode().boundsInRoot
        assertTrue(message.top >= STATUS_BAR)
        assertTrue(message.left >= CUTOUT)
    }

    @Test
    fun theLineSitsUnderTheActiveTab() {
        val (left, right) = line()

        val first = tabs().first()
        assertTrue(left > first.left && right < first.right)
        assertEquals(first.center.x, (left + right) / 2f, 2f)
    }

    @Test
    fun theLineFollowsAPageBeingDragged() {
        compose.onRoot().performTouchInput {
            down(centerRight.copy(x = width * 0.9f))
            moveBy(
                androidx.compose.ui.geometry
                    .Offset(-width * 0.4f, 0f),
            )
        }
        compose.waitForIdle()

        val (left, right) = line()

        val tabs = tabs()
        val center = (left + right) / 2f
        assertTrue("$center is under the first tab", center > tabs[0].center.x + 10)
        assertTrue("$center is already under the second", center < tabs[1].center.x - 10)
    }

    /** Ends of the accent line on the bottom row of the bar, in the bar's pixels. */
    private fun line(): Pair<Int, Int> {
        val image = compose.onNode(bar).captureToImage().asAndroidBitmap()
        val accent = LightColors.accent.toArgb()
        val painted = (0 until image.width).filter { image.getPixel(it, image.height - 1) == accent }
        assertTrue("No line", painted.isNotEmpty())
        assertEquals("One line", painted.last() - painted.first() + 1, painted.size)
        return painted.first() to painted.last()
    }

    @Test
    fun theLinePositionInterpolatesBetweenColumnsAndMirrorsRightToLeft() {
        val size = Size(400f, 100f)

        fun rect(
            position: Float,
            columns: Int = 4,
            rtl: Boolean = false,
        ) = indicatorRect(position, columns, size, inset = 20f, thickness = 4f, rtl = rtl)

        assertEquals(Rect(20f, 96f, 80f, 100f), rect(0f))
        assertEquals(Rect(70f, 96f, 130f, 100f), rect(0.5f))
        assertEquals(Rect(320f, 96f, 380f, 100f), rect(3f))
        assertEquals(Rect(320f, 96f, 380f, 100f), rect(0f, rtl = true))
        // Two rows of two: the third tab starts the second row.
        assertEquals(Rect(20f, 46f, 180f, 50f), rect(0f, columns = 2))
        assertEquals(Rect(20f, 96f, 180f, 100f), rect(2f, columns = 2))
        // Between the two rows it does not cross the labels: it is under the nearer tab.
        assertEquals(rect(1f, columns = 2), rect(1.4f, columns = 2))
        assertEquals(rect(2f, columns = 2), rect(1.6f, columns = 2))
    }
}
