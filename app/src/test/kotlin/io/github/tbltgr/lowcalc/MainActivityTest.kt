package io.github.tbltgr.lowcalc

import android.graphics.drawable.ColorDrawable
import androidx.compose.ui.graphics.toArgb
import androidx.core.view.WindowCompat
import io.github.tbltgr.lowcalc.core.designsystem.theme.DarkColors
import io.github.tbltgr.lowcalc.core.designsystem.theme.LightColors
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The real app, with its database. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MainActivityTest {
    @get:Rule
    val giveUp = GiveUpRule()

    private lateinit var controller: ActivityController<MainActivity>

    private val activity get() = controller.get()

    private fun launch() {
        controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        await("showing the tabs") { activity.node("Réglages") != null }
    }

    @After
    fun close() {
        controller.closeAndDrain()
    }

    private fun choose(theme: String) {
        activity.tap("Réglages")
        activity.tap(theme)
    }

    private fun assertBars(light: Boolean) {
        val window = activity.window
        val bars = WindowCompat.getInsetsController(window, window.decorView)
        await("light bars: $light") { bars.isAppearanceLightStatusBars == light }
        assertEquals(light, bars.isAppearanceLightNavigationBars)
        val background = if (light) LightColors.background else DarkColors.background
        assertEquals(background.toArgb(), (window.decorView.background as ColorDrawable).color)
    }

    @Test
    @Config(qualifiers = "notnight")
    fun darkChosenOnALightPhoneGivesLightBarIcons() {
        launch()
        assertBars(light = true)

        choose("Sombre")

        assertBars(light = false)
    }

    @Test
    @Config(qualifiers = "night")
    fun lightChosenOnADarkPhoneGivesDarkBarIcons() {
        launch()
        assertBars(light = false)

        choose("Clair")

        assertBars(light = true)
    }

    @Test
    @Config(qualifiers = "notnight")
    fun theChoiceAndTheTabSurviveARecreation() {
        launch()
        choose("Sombre")
        assertBars(light = false)

        controller.recreate()
        await("back on the settings") { activity.isSelected("Sombre") }

        assertTrue(activity.isSelected("Réglages"))
        assertNotNull(activity.node("Version ${BuildConfig.VERSION_NAME}"))
        assertBars(light = false)
    }
}
