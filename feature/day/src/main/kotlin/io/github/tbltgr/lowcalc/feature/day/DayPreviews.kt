package io.github.tbltgr.lowcalc.feature.day

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme

@Preview(widthDp = 360, heightDp = 640)
@Preview(widthDp = 360, heightDp = 640, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun DayScreenPreview() {
    LowCalcTheme(darkTheme = isSystemInDarkTheme()) {
        DayScreen(Modifier.background(LowCalcTheme.colors.background))
    }
}
