package io.github.tbltgr.lowcalc.feature.foods

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.SavedStateHandle
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_QUALIFIERS
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_SDK
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

internal const val SCAN = "Scanner le code-barres"
internal const val SEARCHING = "Recherche du produit…"

// Longer than a double tap.
private const val SETTLE_MILLIS = 1_000L

/** The form with a fake camera and a fake catalog, on screen. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [SCREENSHOT_SDK], qualifiers = SCREENSHOT_QUALIFIERS)
abstract class FoodScanScreenSupport {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    internal val scanner = FakeScanner()
    internal val catalog = FakeCatalog()
    internal val calls = FormCalls()

    internal fun show(
        repository: FakeFormRepository = FakeFormRepository(),
        arguments: Map<String, Any> = emptyMap(),
    ): FoodFormViewModel {
        val viewModel = FoodFormViewModel(repository, catalog, SavedStateHandle(arguments))
        compose.setContent(foodForm({ viewModel }, calls, scanner = scanner, returnsFood = "scan" in arguments))
        return viewModel
    }

    /** What the route shows changed: touches are ignored for a while. */
    internal fun settle() {
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(SETTLE_MILLIS)
        compose.waitForIdle()
    }

    internal fun openCamera() {
        compose.onNodeWithText(SCAN).performScrollTo().performClick()
        settle()
    }

    internal fun answer(result: ScanResult) {
        compose.runOnUiThread { scanner.answer(result) }
        settle()
    }

    internal fun scan(code: String = SCANNED) {
        openCamera()
        answer(ScanResult.Code(code))
    }

    internal fun assertShown(text: String) {
        compose.onNodeWithText(text).assertIsDisplayed()
    }

    internal fun back() {
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
    }
}
