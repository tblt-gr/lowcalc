package io.github.tbltgr.lowcalc.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.dropbox.differ.SimpleImageComparator
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_QUALIFIERS
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_SDK
import io.github.tbltgr.lowcalc.screenshot.captureScreenshot
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

// As strict as captureScreenshot, for what it cannot take: a gesture held, a message, a sheet.
private val Strict =
    RoborazziOptions(
        compareOptions =
            RoborazziOptions.CompareOptions(
                changeThreshold = 0f,
                imageComparator = SimpleImageComparator(maxDistance = 0f),
            ),
    )

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [SCREENSHOT_SDK], qualifiers = SCREENSHOT_QUALIFIERS)
class ListScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun light() = board("lists_light", dark = false)

    @Test
    fun dark() = board("lists_dark", dark = true)

    @Test
    fun lightAtTwiceTheTextSize() = board("lists_light_200", dark = false, fontScale = 2f)

    @Test
    fun swipedLight() = swiped("swiped_light", dark = false)

    @Test
    fun swipedDark() = swiped("swiped_dark", dark = true)

    @Test
    fun swipedAtTwiceTheTextSize() = swiped("swiped_light_200", dark = false, fontScale = 2f)

    @Test
    fun undoLight() = undo("undo_light", dark = false)

    @Test
    fun undoDark() = undo("undo_dark", dark = true)

    @Test
    fun undoAtTwiceTheTextSize() = undo("undo_light_200", dark = false, fontScale = 2f)

    @Test
    fun destructiveConfirmationLight() = confirmation("confirm_destructive_light", dark = false)

    @Test
    fun destructiveConfirmationDark() = confirmation("confirm_destructive_dark", dark = true)

    @Test
    fun accentConfirmationLight() = confirmation("confirm_accent_light", dark = false, destructive = false)

    @Test
    fun accentConfirmationDark() = confirmation("confirm_accent_dark", dark = true, destructive = false)

    @Test
    fun confirmationAtTwiceTheTextSize() =
        confirmation("confirm_destructive_light_200", dark = false, fontScale = 2f, label = "Archiver l’aliment")

    private fun board(
        name: String,
        dark: Boolean,
        fontScale: Float = 1f,
    ) = captureScreenshot(name, fontScale) {
        LowCalcTheme(dark) { ListBoard() }
    }

    // One row held to each side, by a finger each.
    private fun swiped(
        name: String,
        dark: Boolean,
        fontScale: Float = 1f,
    ) {
        show(dark, fontScale) {
            Column(Modifier.testTag("rows")) {
                // No tap: the trace of the press would be captured with the drag.
                SampleRow("Compote de pommes", "40,08 g", onClick = null)
                SampleRow("Pain complet", "111,11 g", onClick = null)
            }
        }
        val first = compose.onNodeWithTag("Compote de pommes").fetchSemanticsNode().boundsInRoot
        val second = compose.onNodeWithTag("Pain complet").fetchSemanticsNode().boundsInRoot
        compose.onRoot().performTouchInput {
            down(0, first.center)
            down(1, second.center)
            val step = Offset(70.dp.toPx(), 0f)
            repeat(2) {
                updatePointerBy(0, step)
                updatePointerBy(1, -step)
                move()
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag("rows").captureRoboImage("$name.png", roborazziOptions = Strict)
    }

    private fun undo(
        name: String,
        dark: Boolean,
        fontScale: Float = 1f,
    ) {
        show(dark, fontScale) {
            val state = remember { SnackbarHostState() }
            LaunchedEffect(state) { state.showUndo("Compote de pommes retirée du repas", "Annuler") }
            UndoHost(state, Modifier.testTag("undo"))
        }
        compose.onNodeWithTag("undo").captureRoboImage("$name.png", roborazziOptions = Strict)
    }

    // A sheet has a window of its own: the whole screen is captured.
    @OptIn(ExperimentalRoborazziApi::class)
    private fun confirmation(
        name: String,
        dark: Boolean,
        destructive: Boolean = true,
        fontScale: Float = 1f,
        label: String = if (destructive) "Archiver" else "Remplacer",
    ) {
        show(dark, fontScale) {
            ListBoard(Modifier.fillMaxHeight())
            ConfirmSheet(
                title = if (destructive) "Archiver l’aliment ?" else "Remplacer le repas ?",
                message =
                    if (destructive) {
                        "Il ne sera plus proposé. Les journées passées ne changent pas."
                    } else {
                        "Le repas choisi prend sa place."
                    },
                confirmLabel = label,
                dismissLabel = "Annuler",
                onConfirm = {},
                onDismiss = {},
                destructive = destructive,
            )
        }
        captureScreenRoboImage("$name.png", roborazziOptions = Strict)
    }

    private fun show(
        dark: Boolean,
        fontScale: Float,
        content: @Composable () -> Unit,
    ) {
        RuntimeEnvironment.setFontScale(fontScale)
        compose.setContent {
            LowCalcTheme(dark) {
                Column(Modifier.background(LowCalcTheme.colors.background)) { content() }
            }
        }
        compose.waitForIdle()
    }
}
