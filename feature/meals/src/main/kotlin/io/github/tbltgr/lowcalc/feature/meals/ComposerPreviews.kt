package io.github.tbltgr.lowcalc.feature.meals

import android.content.res.Configuration
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme
import io.github.tbltgr.lowcalc.core.domain.food.Food
import io.github.tbltgr.lowcalc.core.domain.food.FoodOrigin
import io.github.tbltgr.lowcalc.core.domain.nutrition.FoodBase
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrients
import java.time.Instant

private fun sampleFood(
    id: Long,
    name: String,
    base: FoodBase,
    vararg values: Pair<Nutrient, Double>,
) = Food(
    id = id,
    name = name,
    base = base,
    barcode = null,
    nutrients = Nutrients(values.toMap()),
    origin = FoodOrigin.MANUAL,
    createdAt = Instant.EPOCH,
    updatedAt = Instant.EPOCH,
    archivedAt = null,
)

private val oats =
    sampleFood(
        1,
        "Flocons d’avoine",
        FoodBase.G100,
        Nutrient.ENERGY to 372.0,
        Nutrient.PROTEIN to 13.5,
        Nutrient.CARBS to 58.7,
        Nutrient.FAT to 7.0,
    )
private val soup = sampleFood(2, "Soupe de légumes", FoodBase.ML100, Nutrient.ENERGY to 40.0)

private val sample =
    ComposerState(
        status = ComposerStatus.READY,
        name = "Petit-déjeuner",
        lines = listOf(ComposerLine(0, 1, FoodBase.G100, "60", expanded = true)),
        nextKey = 1,
        foods = mapOf(1L to oats),
    )

@Preview(widthDp = 360, heightDp = 640)
@Preview(widthDp = 360, heightDp = 640, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(widthDp = 360, heightDp = 640, fontScale = 2f)
@Composable
private fun ComposerScreenPreview() {
    LowCalcTheme(darkTheme = isSystemInDarkTheme()) {
        ComposerScreen(sample, ComposerActions())
    }
}

@Preview(widthDp = 360, heightDp = 640)
@Preview(widthDp = 360, heightDp = 640, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(widthDp = 360, heightDp = 640, fontScale = 2f)
@Composable
private fun FoodPickerPreview() {
    LowCalcTheme(darkTheme = isSystemInDarkTheme()) {
        FoodPicker(PickerState(list = PickerList.Read("", listOf(oats, soup))), {}, {}, {})
    }
}
