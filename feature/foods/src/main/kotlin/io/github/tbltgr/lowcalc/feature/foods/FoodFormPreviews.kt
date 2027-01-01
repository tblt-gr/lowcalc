package io.github.tbltgr.lowcalc.feature.foods

import android.content.res.Configuration
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme

@Preview(widthDp = 360, heightDp = 640)
@Preview(widthDp = 360, heightDp = 640, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun FoodFormScreenPreview() {
    LowCalcTheme(darkTheme = isSystemInDarkTheme()) {
        FoodFormScreen(
            state = FoodFormState(status = FormStatus.READY, input = FoodInput(name = "Flocons d’avoine")),
            actions = FoodFormActions(),
        )
    }
}
