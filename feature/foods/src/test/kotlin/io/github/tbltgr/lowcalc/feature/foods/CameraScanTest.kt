package io.github.tbltgr.lowcalc.feature.foods

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityOptionsCompat
import androidx.test.core.app.ApplicationProvider
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_QUALIFIERS
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_SDK
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val PREVIEW = "Image de la caméra"

/** The permission and the camera screen, with a fake preview in place of the camera. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [SCREENSHOT_SDK], qualifiers = SCREENSHOT_QUALIFIERS)
class CameraScanTest {
    @get:Rule
    val compose = createComposeRule()

    private val application = ApplicationProvider.getApplicationContext<Application>()
    private val results = mutableListOf<ScanResult>()
    private val asked = mutableListOf<Any?>()

    /** The code of the request, to answer it. */
    private var request = 0

    private val registry =
        object : ActivityResultRegistry() {
            override fun <I, O> onLaunch(
                requestCode: Int,
                contract: ActivityResultContract<I, O>,
                input: I,
                options: ActivityOptionsCompat?,
            ) {
                request = requestCode
                asked += input
            }
        }

    private val owner =
        object : ActivityResultRegistryOwner {
            override val activityResultRegistry = registry
        }

    @Before
    fun aPhoneWithACamera() = camera(true)

    private fun camera(present: Boolean) =
        shadowOf(application.packageManager).setSystemFeature(PackageManager.FEATURE_CAMERA_ANY, present)

    private fun grant() = shadowOf(application).grantPermissions(Manifest.permission.CAMERA)

    private val restoration by lazy { StateRestorationTester(compose) }

    private fun show() {
        restoration.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides owner) {
                LowCalcTheme(darkTheme = false) {
                    CameraScan(onResult = { results += it }, preview = { Text(PREVIEW, it) })
                }
            }
        }
        compose.waitForIdle()
    }

    private fun answer(granted: Boolean) {
        compose.runOnUiThread { registry.dispatchResult(request, granted) }
        compose.waitForIdle()
    }

    private fun assertPreviewShown(shown: Boolean) {
        val node = compose.onNodeWithText(PREVIEW)
        if (shown) node.assertIsDisplayed() else node.assertDoesNotExist()
    }

    @Test
    fun thePermissionIsAskedAtTheScanAndTheCameraShowsOnceGiven() {
        show()

        assertEquals(listOf(Manifest.permission.CAMERA), asked)
        assertPreviewShown(false)
        answer(granted = true)

        assertPreviewShown(true)
        assertEquals(emptyList<ScanResult>(), results)
    }

    @Test
    fun aRefusalIsTheAnswerOfTheScan() {
        show()

        answer(granted = false)

        assertEquals(listOf(ScanResult.Refused), results)
        assertPreviewShown(false)
    }

    // From the settings, for instance.
    @Test
    fun aPermissionAlreadyGivenIsNotAskedAgain() {
        grant()

        show()

        assertEquals(emptyList<Any?>(), asked)
        assertPreviewShown(true)
    }

    @Test
    fun aRecreationDoesNotAskTwice() {
        show()

        restoration.emulateSavedInstanceStateRestore()
        compose.waitForIdle()

        assertEquals(1, asked.size)
        answer(granted = true)
        assertPreviewShown(true)
    }

    // Android then shows its question again, as long as it allows it.
    @Test
    fun aLaterScanAsksAgainAfterARefusal() {
        var scanning by mutableStateOf(true)
        compose.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides owner) {
                LowCalcTheme(darkTheme = false) {
                    if (scanning) CameraScan(onResult = { results += it }, preview = { Text(PREVIEW, it) })
                }
            }
        }
        answer(granted = false)

        scanning = false
        compose.waitForIdle()
        scanning = true
        compose.waitForIdle()

        assertEquals(2, asked.size)
    }

    // "Only this time": Android takes the permission back in the background and ends the process.
    @Test
    fun aPermissionTakenBackIsAskedAgain() {
        show()
        answer(granted = true)

        restoration.emulateSavedInstanceStateRestore()
        compose.waitForIdle()

        assertEquals(2, asked.size)
    }

    @Test
    fun aPhoneWithoutACameraIsNotAskedAnything() {
        camera(false)

        show()

        assertEquals(listOf(ScanResult.Unavailable), results)
        assertEquals(emptyList<Any?>(), asked)
        assertPreviewShown(false)
    }

    @Test
    fun theScreenSaysWhatToDoAndCanBeClosed() {
        grant()
        show()

        compose.onNodeWithText("Scanner").assertIsDisplayed()
        compose.onNodeWithText("Place le code-barres dans le cadre.").assertIsDisplayed()
        compose
            .onNodeWithContentDescription("Fermer")
            .assertWidthIsAtLeast(44.dp)
            .assertHeightIsAtLeast(44.dp)
            .performClick()

        assertEquals(listOf(ScanResult.Cancelled), results)
    }
}
