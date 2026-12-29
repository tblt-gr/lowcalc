package io.github.tbltgr.lowcalc

import android.graphics.Color
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.drawable.toDrawable
import androidx.core.splashscreen.SplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme
import io.github.tbltgr.lowcalc.core.domain.settings.ThemeMode
import kotlinx.coroutines.flow.StateFlow

/**
 * Sets [content] in the chosen theme. Nothing is composed while [state] is loading, and the splash
 * screen stays until a themed frame is ready, so that no other theme ever shows. When the data
 * cannot be read, [content] is never composed: nothing can then be written over it.
 */
internal fun ComponentActivity.setThemedContent(
    splashScreen: SplashScreen,
    state: StateFlow<MainUiState>,
    content: @Composable () -> Unit,
) {
    var themed = false
    splashScreen.setKeepOnScreenCondition { !themed }
    setContent {
        val current by state.collectAsStateWithLifecycle()
        val mode =
            when (val known = current) {
                MainUiState.Loading -> return@setContent

                is MainUiState.Ready -> known.themeMode

                // The chosen theme is part of what cannot be read.
                MainUiState.Unreadable -> ThemeMode.SYSTEM
            }
        val darkTheme =
            when (mode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
        LowCalcTheme(darkTheme) {
            SystemWindow(activity = this, darkTheme = darkTheme)
            if (current == MainUiState.Unreadable) ReadFailureScreen() else content()
        }
        SideEffect { themed = true }
    }
}

/** The system bars and the window behind the content follow the theme of the app, not of the phone. */
@Composable
private fun SystemWindow(
    activity: ComponentActivity,
    darkTheme: Boolean,
) {
    val background = LowCalcTheme.colors.background.toArgb()
    DisposableEffect(activity, darkTheme) {
        // Transparent, with no scrim of the system: the app draws behind the bars.
        val style =
            if (darkTheme) {
                SystemBarStyle.dark(Color.TRANSPARENT)
            } else {
                SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
            }
        activity.enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
        activity.window.setBackgroundDrawable(background.toDrawable())
        onDispose {}
    }
}
