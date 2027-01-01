package io.github.tbltgr.lowcalc.feature.meals

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme

private val sample =
    MealsUiState(
        list =
            MealList.Loaded(
                query = "",
                rows =
                    listOf(
                        MealRow(1, "Porridge aux fruits", 412.0, 18.0, 55.0, 12.0),
                        MealRow(2, "Salade de lentilles, feta et légumes rôtis du dimanche", 1280.0, 42.0, null, 31.0),
                        MealRow(3, "Encas sans étiquette", null, null, null, null),
                    ),
            ),
    )

@Preview(widthDp = 360, heightDp = 640)
@Preview(widthDp = 360, heightDp = 640, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(widthDp = 360, heightDp = 640, fontScale = 2f)
@Composable
private fun MealsScreenPreview() {
    LowCalcTheme(darkTheme = isSystemInDarkTheme()) {
        MealsScreen(sample, {}, { _, _ -> }, {}, {}, {}, {}, {}, Modifier.background(LowCalcTheme.colors.background))
    }
}
