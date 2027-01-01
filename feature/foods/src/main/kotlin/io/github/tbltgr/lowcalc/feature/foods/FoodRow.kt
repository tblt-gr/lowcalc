package io.github.tbltgr.lowcalc.feature.foods

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import io.github.tbltgr.lowcalc.core.designsystem.component.Figure
import io.github.tbltgr.lowcalc.core.designsystem.component.FigureTexts
import io.github.tbltgr.lowcalc.core.designsystem.component.MacroRow
import io.github.tbltgr.lowcalc.core.designsystem.component.MacroTexts
import io.github.tbltgr.lowcalc.core.designsystem.component.Macros
import io.github.tbltgr.lowcalc.core.designsystem.component.RowAction
import io.github.tbltgr.lowcalc.core.designsystem.component.SwipeableRow
import io.github.tbltgr.lowcalc.core.designsystem.component.spokenMacros
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme
import io.github.tbltgr.lowcalc.core.domain.food.Food
import io.github.tbltgr.lowcalc.core.domain.nutrition.FoodBase
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient
import io.github.tbltgr.lowcalc.core.domain.nutrition.rounded
import io.github.tbltgr.lowcalc.core.designsystem.R as DesignR

private val FoodMacroTexts =
    MacroTexts(
        energy = FigureTexts(R.string.foods_energy, R.plurals.foods_spoken_energy, R.string.foods_unknown_energy),
        protein = FigureTexts(R.string.foods_grams, R.plurals.foods_spoken_protein, R.string.foods_unknown_protein),
        carbs = FigureTexts(R.string.foods_grams, R.plurals.foods_spoken_carbs, R.string.foods_unknown_carbs),
        fat = FigureTexts(R.string.foods_grams, R.plurals.foods_spoken_fat, R.string.foods_unknown_fat),
    )

/** A food of the list, tapped or swiped right to edit it, swiped left to archive it. */
@Composable
internal fun FoodRow(
    food: Food,
    onEdit: () -> Unit,
    onArchive: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SwipeableRow(
        modifier = modifier,
        onClick = onEdit,
        startAction =
            RowAction(
                label = stringResource(R.string.foods_edit),
                icon = DesignR.drawable.ic_pencil,
                onAction = onEdit,
            ),
        endAction =
            RowAction(
                label = stringResource(R.string.foods_archive),
                icon = DesignR.drawable.ic_archive,
                destructive = true,
                onAction = onArchive,
            ),
    ) {
        FoodSummary(food)
    }
}

@Composable
private fun FoodSummary(
    food: Food,
    modifier: Modifier = Modifier,
) {
    val base =
        when (food.base) {
            FoodBase.G100 -> null
            FoodBase.ML100 -> stringResource(R.string.foods_base_millilitres)
            FoodBase.PIECE -> stringResource(R.string.foods_base_piece)
        }
    val incomplete = if (food.isIncomplete) stringResource(R.string.foods_incomplete) else null
    val macros =
        Macros(
            energy = food.shownValue(Nutrient.ENERGY),
            protein = food.shownValue(Nutrient.PROTEIN),
            carbs = food.shownValue(Nutrient.CARBS),
            fat = food.shownValue(Nutrient.FAT),
        )
    val sentence =
        (listOf(food.name) + spokenMacros(macros, FoodMacroTexts) + listOfNotNull(base, incomplete)).joinToString()
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .clearAndSetSemantics { contentDescription = sentence }
                .padding(horizontal = LowCalcTheme.spacing.md, vertical = LowCalcTheme.spacing.sm),
        verticalArrangement = Arrangement.spacedBy(LowCalcTheme.spacing.xxs),
    ) {
        Text(text = food.name, color = LowCalcTheme.colors.textPrimary, style = LowCalcTheme.typography.body)
        MacroRow(macros, FoodMacroTexts)
        if (base != null || incomplete != null) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(LowCalcTheme.spacing.sm)) {
                base?.let { Figure(it) }
                incomplete?.let { Figure(it) }
            }
        }
    }
}

/** The value of [nutrient] as the domain rounds it, or null when it is unknown. */
private fun Food.shownValue(nutrient: Nutrient): Double? = nutrients[nutrient]?.let(nutrient::rounded)
