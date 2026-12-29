package io.github.tbltgr.lowcalc

import android.os.Handler
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.material3.Text
import androidx.compose.ui.graphics.toArgb
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowCompat
import androidx.test.core.app.ApplicationProvider
import io.github.tbltgr.lowcalc.core.designsystem.theme.DarkColors
import io.github.tbltgr.lowcalc.core.designsystem.theme.LightColors
import io.github.tbltgr.lowcalc.core.domain.settings.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SplashScreenTest {
    @get:Rule
    val bareActivity = BareActivityRule()

    private val main = Handler(Looper.getMainLooper())

    private lateinit var controller: ActivityController<ComponentActivity>

    private val activity get() = controller.get()

    private fun launch(state: MutableStateFlow<MainUiState>) {
        controller = Robolectric.buildActivity(ComponentActivity::class.java).create()
        activity.setThemedContent(activity.installSplashScreen(), state) { Text("contenu") }
        controller.start().resume().visible()
    }

    @After
    fun close() {
        if (::controller.isInitialized) controller.closeAndDrain()
    }

    @Test
    @Config(qualifiers = "notnight")
    fun theSplashScreenStaysWhileTheThemeIsUnknownThenGivesWayToTheChosenOne() {
        val state = MutableStateFlow<MainUiState>(MainUiState.Loading)
        var heldWhileUnknown = false
        var shownWhileUnknown = true
        // Frames keep coming while the splash screen holds them: the answer arrives after some.
        main.postDelayed({
            heldWhileUnknown = activity.holdsFrames()
            shownWhileUnknown = activity.node("contenu") != null
            state.value = MainUiState.Ready(ThemeMode.DARK)
        }, ANSWER_MILLIS)
        // Fails rather than loops for ever if the splash screen never gives way.
        val giveUp = Runnable { error("The splash screen never gave way") }
        main.postDelayed(giveUp, GIVE_UP_MILLIS)

        launch(state)
        await("released") { state.value != MainUiState.Loading && !activity.holdsFrames() }
        main.removeCallbacks(giveUp)

        assertTrue(heldWhileUnknown)
        assertFalse(shownWhileUnknown)
        assertNotNull(activity.node("contenu"))
        assertFalse(
            WindowCompat.getInsetsController(activity.window, activity.window.decorView).isAppearanceLightStatusBars,
        )
    }

    @Test
    fun aFailedReadLiftsTheSplashScreenOntoAnExplanation() {
        launch(MutableStateFlow(MainUiState.Unreadable))
        shadowOf(Looper.getMainLooper()).idle()

        assertNotNull(activity.node("Lecture impossible"))
        assertNull(activity.node("contenu"))
        assertFalse(activity.holdsFrames())
    }

    @Test
    fun theSplashBackgroundIsThatOfTheTheme() {
        val context = ApplicationProvider.getApplicationContext<android.app.Application>()
        RuntimeEnvironment.setQualifiers("+notnight")
        assertEquals(LightColors.background.toArgb(), context.getColor(R.color.app_background))
        RuntimeEnvironment.setQualifiers("+night")
        assertEquals(DarkColors.background.toArgb(), context.getColor(R.color.app_background))
    }

    private companion object {
        const val ANSWER_MILLIS = 500L
        const val GIVE_UP_MILLIS = 5_000L
    }
}
