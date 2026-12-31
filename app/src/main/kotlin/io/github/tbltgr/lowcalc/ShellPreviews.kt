package io.github.tbltgr.lowcalc

import android.content.res.Configuration
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import androidx.navigation.compose.rememberNavController
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme

@Preview(widthDp = 360, heightDp = 640)
@Preview(widthDp = 360, heightDp = 640, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun AppShellPreview() {
    LowCalcTheme(darkTheme = isSystemInDarkTheme()) {
        // Réglages needs its view model: its screen has its own preview.
        AppShell { tab -> TabPage(tab, rememberNavController(), settings = {}) }
    }
}

@Preview(widthDp = 360)
@Preview(widthDp = 360, fontScale = 2f)
@Composable
private fun BottomBarPreview() {
    LowCalcTheme(darkTheme = isSystemInDarkTheme()) {
        BottomBar(selected = Tab.DAY, position = { 0f }, onSelect = {})
    }
}
