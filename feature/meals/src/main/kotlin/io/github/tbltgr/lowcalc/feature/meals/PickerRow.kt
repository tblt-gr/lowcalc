package io.github.tbltgr.lowcalc.feature.meals

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import io.github.tbltgr.lowcalc.core.designsystem.component.Figure
import io.github.tbltgr.lowcalc.core.designsystem.component.MacroRow
import io.github.tbltgr.lowcalc.core.designsystem.component.Macros
import io.github.tbltgr.lowcalc.core.designsystem.component.RowFigure
import io.github.tbltgr.lowcalc.core.designsystem.component.spokenMacros
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme
import io.github.tbltgr.lowcalc.core.domain.food.Food
import io.github.tbltgr.lowcalc.core.domain.nutrition.FoodBase
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient
import io.github.tbltgr.lowcalc.core.domain.nutrition.rounded

// The figures of a row, in the order of the composer.
private val PICKER_FIGURES = COMPOSER_NUTRIENTS.mapNotNull { it.rowFigure }

/** A food of the picker, chosen by a tap. An incomplete one says what to do and cannot be chosen. */
@Composable
internal fun PickerRow(
    food: Food,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val base =
        when (food.base) {
            FoodBase.G100 -> null
            FoodBase.ML100 -> stringResource(R.string.picker_base_millilitres)
            FoodBase.PIECE -> stringResource(R.string.picker_base_piece)
        }
    val incomplete = if (food.isIncomplete) stringResource(R.string.picker_incomplete) else null
    val macros =
        Macros(
            energy = food.shownValue(Nutrient.ENERGY),
            protein = food.shownValue(Nutrient.PROTEIN),
            carbs = food.shownValue(Nutrient.CARBS),
            fat = food.shownValue(Nutrient.FAT),
        )
    val sentence =
        (listOf(food.name) + spokenMacros(macros, MealMacroTexts, PICKER_FIGURES) + listOfNotNull(base, incomplete))
            .joinToString()
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .clickable(enabled = incomplete == null, role = Role.Button, onClick = onClick)
                .clearAndSetSemantics { contentDescription = sentence }
                .padding(horizontal = LowCalcTheme.spacing.md, vertical = LowCalcTheme.spacing.sm),
        verticalArrangement = Arrangement.spacedBy(LowCalcTheme.spacing.xxs),
    ) {
        val colors = LowCalcTheme.colors
        Text(
            text = food.name,
            color = if (incomplete == null) colors.textPrimary else colors.textSecondary,
            style = LowCalcTheme.typography.body,
        )
        MacroRow(macros, MealMacroTexts, order = PICKER_FIGURES)
        base?.let { Figure(it) }
        incomplete?.let { Figure(it) }
    }
}

private val Nutrient.rowFigure: RowFigure?
    get() =
        when (this) {
            Nutrient.ENERGY -> RowFigure.ENERGY

            Nutrient.PROTEIN -> RowFigure.PROTEIN

            Nutrient.CARBS -> RowFigure.CARBS

            Nutrient.FAT -> RowFigure.FAT

            Nutrient.FIBER,
            Nutrient.SALT,
            Nutrient.SUGAR,
            Nutrient.FREE_SUGAR,
            -> null
        }

/** The value of [nutrient] as the domain rounds it, or null when it is unknown. */
private fun Food.shownValue(nutrient: Nutrient): Double? = nutrients[nutrient]?.let(nutrient::rounded)
