package io.github.tbltgr.lowcalc.feature.foods

import androidx.annotation.DrawableRes
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import io.github.tbltgr.lowcalc.core.designsystem.component.RowAction
import io.github.tbltgr.lowcalc.core.designsystem.component.SwipeableRow
import io.github.tbltgr.lowcalc.core.designsystem.component.formatFigure
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme
import io.github.tbltgr.lowcalc.core.designsystem.theme.tabularDigits
import io.github.tbltgr.lowcalc.core.domain.food.Food
import io.github.tbltgr.lowcalc.core.domain.nutrition.FoodBase
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient
import io.github.tbltgr.lowcalc.core.domain.nutrition.rounded
import io.github.tbltgr.lowcalc.core.designsystem.R as DesignR

/** A food of the list, swiped left to archive it. */
@Composable
internal fun FoodRow(
    food: Food,
    onArchive: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SwipeableRow(
        modifier = modifier,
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
    val sentence =
        listOfNotNull(
            food.name,
            spoken(food, Nutrient.ENERGY, R.plurals.foods_spoken_energy, R.string.foods_unknown_energy),
            spoken(food, Nutrient.PROTEIN, R.plurals.foods_spoken_protein, R.string.foods_unknown_protein),
            spoken(food, Nutrient.CARBS, R.plurals.foods_spoken_carbs, R.string.foods_unknown_carbs),
            spoken(food, Nutrient.FAT, R.plurals.foods_spoken_fat, R.string.foods_unknown_fat),
            base,
            incomplete,
        ).joinToString()
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .clearAndSetSemantics { contentDescription = sentence }
                .padding(horizontal = LowCalcTheme.spacing.md, vertical = LowCalcTheme.spacing.sm),
        verticalArrangement = Arrangement.spacedBy(LowCalcTheme.spacing.xxs),
    ) {
        Text(text = food.name, color = LowCalcTheme.colors.textPrimary, style = LowCalcTheme.typography.body)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(LowCalcTheme.spacing.sm),
            verticalArrangement = Arrangement.spacedBy(LowCalcTheme.spacing.xxs),
        ) {
            Figure(stringResource(R.string.foods_energy, figure(food, Nutrient.ENERGY)))
            Figure(grams(food, Nutrient.PROTEIN), icon = DesignR.drawable.ic_drumstick)
            Figure(grams(food, Nutrient.CARBS), icon = DesignR.drawable.ic_wheat)
            Figure(grams(food, Nutrient.FAT), icon = DesignR.drawable.ic_droplet)
        }
        if (base != null || incomplete != null) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(LowCalcTheme.spacing.sm)) {
                base?.let { Figure(it) }
                incomplete?.let { Figure(it) }
            }
        }
    }
}

@Composable
private fun Figure(
    text: String,
    modifier: Modifier = Modifier,
    @DrawableRes icon: Int? = null,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(LowCalcTheme.spacing.xxs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(
                painter = painterResource(icon),
                // The sentence of the row names it.
                contentDescription = null,
                modifier = Modifier.size(LowCalcTheme.sizes.iconSmall),
                tint = LowCalcTheme.colors.textSecondary,
            )
        }
        Text(
            text = tabularDigits(text),
            color = LowCalcTheme.colors.textSecondary,
            style = LowCalcTheme.typography.label,
        )
    }
}

/** The value of [nutrient] as the domain rounds it, or null when it is unknown. */
private fun Food.shownValue(nutrient: Nutrient): Double? = nutrients[nutrient]?.let(nutrient::rounded)

private fun figure(
    food: Food,
    nutrient: Nutrient,
): String = formatFigure(food.shownValue(nutrient))

@Composable
private fun grams(
    food: Food,
    nutrient: Nutrient,
): String = stringResource(R.string.foods_grams, figure(food, nutrient))

@Composable
private fun spoken(
    food: Food,
    nutrient: Nutrient,
    @PluralsRes known: Int,
    @StringRes unknown: Int,
): String {
    val value = food.shownValue(nutrient) ?: return stringResource(unknown)
    // Already a whole number: the count only picks the singular or the plural.
    return pluralStringResource(known, value.toInt(), formatFigure(value))
}
