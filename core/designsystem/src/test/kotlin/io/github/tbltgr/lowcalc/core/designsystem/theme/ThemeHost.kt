package io.github.tbltgr.lowcalc.core.designsystem.theme

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf

// A real activity, so that the window recomposer reads the system settings as it does in the app.
internal fun compose(content: @Composable () -> Unit) {
    Robolectric.buildActivity(ComponentActivity::class.java).use { controller ->
        val activity = controller.setup().get()
        activity.setContent(content = content)
        shadowOf(activity.mainLooper).idle()
    }
}

internal fun <T : Any> readInTheme(
    dark: Boolean,
    read: @Composable () -> T,
): T {
    var value: T? = null
    compose { LowCalcTheme(dark) { value = read() } }
    return checkNotNull(value)
}
