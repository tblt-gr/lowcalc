package io.github.tbltgr.lowcalc.core.designsystem.theme

import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28, 37])
class LowCalcThemeTest {
    @Test
    fun providesTheColoursOfTheRequestedTheme() {
        assertEquals(DarkColors, readInTheme(dark = true) { LowCalcTheme.colors })
        assertEquals(LightColors, readInTheme(dark = false) { LowCalcTheme.colors })
    }

    @Test
    fun readingAValueOutsideTheThemeFails() {
        val failure = assertThrows(IllegalStateException::class.java) { compose { LowCalcTheme.colors } }

        assertEquals("No LowCalcTheme above this composable", failure.message)
    }

    @Test
    fun contentTakesThePrimaryTextColour() {
        val colour = readInTheme(dark = true) { LocalContentColor.current }

        assertEquals(DarkColors.textPrimary, colour)
    }

    @Test
    fun noMaterialColourIsLeftAtItsDefault() {
        val palette = (DarkColors.all() + LightColors.all()).toSet()

        listOf(true, false).forEach { dark ->
            val scheme = readInTheme(dark) { MaterialTheme.colorScheme }

            assertEquals("dark=$dark", emptyMap<String, Color>(), scheme.colours().filterValues { it !in palette })
        }
    }

    @Test
    fun motionLastsAsSpecified() {
        val motion = readInTheme(dark = true) { LowCalcTheme.motion }

        assertEquals(listOf(160, 200, 240), motion.durations())
    }

    @Test
    fun motionStopsWhenSystemAnimationsAreOff() {
        val resolver =
            Robolectric
                .buildActivity(ComponentActivity::class.java)
                .get()
                .application.contentResolver
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)

        val motion = readInTheme(dark = true) { LowCalcTheme.motion }

        assertEquals(listOf(0, 0, 0), motion.durations())
    }

    private fun <T : Any> readInTheme(
        dark: Boolean,
        read: @Composable () -> T,
    ): T {
        var value: T? = null
        compose { LowCalcTheme(dark) { value = read() } }
        return checkNotNull(value)
    }

    // A real activity, so that the window recomposer reads the system settings as it does in the app.
    private fun compose(content: @Composable () -> Unit) {
        Robolectric.buildActivity(ComponentActivity::class.java).use { controller ->
            val activity = controller.setup().get()
            activity.setContent(content = content)
            shadowOf(activity.mainLooper).idle()
        }
    }

    private fun LowCalcMotion.durations() = listOf(shortMillis, mediumMillis, longMillis)

    private fun LowCalcColors.all() =
        listOf(
            background,
            surface,
            textPrimary,
            textSecondary,
            textMuted,
            hairline,
            track,
            accent,
            onAccent,
            surplus,
            destructive,
        ) + meals

    // By reflection, so that a role added by a Material update is checked too.
    private fun ColorScheme.colours(): Map<String, Color> =
        ColorScheme::class.java.methods
            .filter { it.name.startsWith("get") && it.returnType == Long::class.javaPrimitiveType }
            .associate { it.name.substringBefore('-') to Color((it.invoke(this) as Long).toULong()) }
            .also { check(it.size > 30) { "Only ${it.size} roles found" } }
}
