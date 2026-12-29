package io.github.tbltgr.lowcalc

import android.content.ComponentName
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.ContextThemeWrapper
import androidx.activity.ComponentActivity
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.toArgb
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowCompat
import androidx.test.core.app.ApplicationProvider
import io.github.tbltgr.lowcalc.core.designsystem.theme.DarkColors
import io.github.tbltgr.lowcalc.core.designsystem.theme.LightColors
import io.github.tbltgr.lowcalc.core.domain.settings.ThemeMode
import io.github.tbltgr.lowcalc.feature.settings.SettingsViewModel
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

    private fun launch(
        state: MutableStateFlow<MainUiState>,
        saved: Bundle? = null,
        content: @Composable () -> Unit = { Text("contenu") },
    ) {
        controller = Robolectric.buildActivity(ComponentActivity::class.java).create(saved)
        activity.setThemedContent(activity.installSplashScreen(), state, content)
        // Frames keep coming while they are held: this fails rather than loops for ever if the
        // splash screen never gives way.
        val giveUp = Runnable { error("The splash screen never gave way") }
        main.postDelayed(giveUp, GIVE_UP_MILLIS)
        controller.start().resume().visible()
        await("released") { state.value != MainUiState.Loading && !activity.holdsFrames() }
        main.removeCallbacks(giveUp)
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
        launch(state)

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

        assertNotNull(activity.node("Lecture impossible"))
        assertNull(activity.node("contenu"))
        assertFalse(activity.holdsFrames())
    }

    @Test
    fun theActivityStartsOnTheSplashThemeWithTheBackgroundOfTheAppTheme() {
        val context = ApplicationProvider.getApplicationContext<android.app.Application>()
        val activityInfo =
            context.packageManager.getActivityInfo(ComponentName(context, MainActivity::class.java), 0)
        assertEquals(R.style.Theme_LowCalc_Splash, activityInfo.themeResource)
        // The system reads its own attribute from Android 12, the library's before.
        val attributes =
            listOfNotNull(
                androidx.core.splashscreen.R.attr.windowSplashScreenBackground,
                android.R.attr.windowSplashScreenBackground
                    .takeIf { Build.VERSION.SDK_INT >= Build.VERSION_CODES.S },
            )

        listOf("+notnight" to LightColors, "+night" to DarkColors).forEach { (night, colors) ->
            RuntimeEnvironment.setQualifiers(night)
            val theme = ContextThemeWrapper(context, activityInfo.themeResource).theme
            attributes.forEach { attribute ->
                val value = TypedValue()
                assertTrue(theme.resolveAttribute(attribute, value, true))
                assertEquals(night, colors.background.toArgb(), value.data)
            }
        }
    }

    @Test
    fun theTabSurvivesAProcessDeathWhenTheDatabaseAnswersLate() {
        val pages = fakedPages(SettingsViewModel(FakeProfileRepository()))
        val shell: @Composable () -> Unit = { AppShell(page = pages) }
        launch(MutableStateFlow(MainUiState.Ready(ThemeMode.SYSTEM)), content = shell)
        activity.tap("Aliments")
        val saved = Bundle()
        controller.saveInstanceState(saved)
        controller.closeAndDrain()

        val state = MutableStateFlow<MainUiState>(MainUiState.Loading)
        main.postDelayed({ state.value = MainUiState.Ready(ThemeMode.SYSTEM) }, ANSWER_MILLIS)
        launch(state, saved, shell)

        assertTrue(activity.isSelected("Aliments"))
        assertNotNull(activity.node("Tes aliments seront ici."))
    }

    private companion object {
        const val ANSWER_MILLIS = 500L
        const val GIVE_UP_MILLIS = 5_000L
    }
}
