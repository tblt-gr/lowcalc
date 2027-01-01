package io.github.tbltgr.lowcalc.feature.foods

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme
import io.github.tbltgr.lowcalc.core.domain.food.Food
import io.github.tbltgr.lowcalc.core.domain.food.FoodOrigin
import io.github.tbltgr.lowcalc.core.domain.nutrition.FoodBase
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrients
import java.time.Instant

@Preview(widthDp = 360, heightDp = 640)
@Preview(widthDp = 360, heightDp = 640, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun FoodsScreenPreview() {
    LowCalcTheme(darkTheme = isSystemInDarkTheme()) {
        FoodsScreen(
            state = FoodsUiState(list = FoodList.Read("", listOf(sample(1, "Flocons d’avoine", 362.0, 7.0)))),
            onQueryChange = {},
            onAdd = {},
            onOpen = {},
            onAskToArchive = {},
            onConfirmArchive = {},
            onDismissArchive = {},
            onUndo = {},
            onForget = {},
            onReveal = {},
            modifier = Modifier.background(LowCalcTheme.colors.background),
        )
    }
}

private fun sample(
    id: Long,
    name: String,
    energy: Double,
    fat: Double,
) = Food(
    id = id,
    name = name,
    base = FoodBase.G100,
    barcode = null,
    nutrients = Nutrients(mapOf(Nutrient.ENERGY to energy, Nutrient.FAT to fat)),
    origin = FoodOrigin.MANUAL,
    createdAt = Instant.EPOCH,
    updatedAt = Instant.EPOCH,
    archivedAt = null,
)
