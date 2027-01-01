package io.github.tbltgr.lowcalc.feature.meals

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
import io.github.tbltgr.lowcalc.core.designsystem.R as DesignR

/** A saved meal: its name, then its energy and macros. A swipe to the left asks to archive it. */
@Composable
internal fun MealListRow(
    meal: MealRow,
    onArchive: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val sentence = meal.sentence()
    SwipeableRow(
        modifier = modifier,
        endAction =
            RowAction(
                label = stringResource(R.string.meals_archive),
                icon = DesignR.drawable.ic_archive,
                destructive = true,
                onAction = onArchive,
            ),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = LowCalcTheme.spacing.md, vertical = LowCalcTheme.spacing.sm)
                    // The figures alone would be read without saying what each one is.
                    .clearAndSetSemantics { contentDescription = sentence },
            verticalArrangement = Arrangement.spacedBy(LowCalcTheme.spacing.xxs),
        ) {
            Text(text = meal.name, color = LowCalcTheme.colors.textPrimary, style = LowCalcTheme.typography.body)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(LowCalcTheme.spacing.sm),
                verticalArrangement = Arrangement.spacedBy(LowCalcTheme.spacing.xxs),
            ) {
                Figure(stringResource(R.string.meals_energy, formatFigure(meal.energy)))
                Figure(
                    stringResource(R.string.meals_grams, formatFigure(meal.protein)),
                    icon = DesignR.drawable.ic_drumstick,
                )
                Figure(stringResource(R.string.meals_grams, formatFigure(meal.carbs)), icon = DesignR.drawable.ic_wheat)
                Figure(stringResource(R.string.meals_grams, formatFigure(meal.fat)), icon = DesignR.drawable.ic_droplet)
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
    val color = LowCalcTheme.colors.textSecondary
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(LowCalcTheme.spacing.xxs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(
                painter = painterResource(icon),
                // The sentence of the row names the value.
                contentDescription = null,
                modifier = Modifier.size(LowCalcTheme.sizes.iconSmall),
                tint = color,
            )
        }
        Text(text = tabularDigits(text), color = color, style = LowCalcTheme.typography.label)
    }
}

@Composable
private fun MealRow.sentence(): String =
    stringResource(
        R.string.meals_row_description,
        name,
        read(energy, R.plurals.meals_energy_spoken, R.string.meals_energy_unknown),
        read(protein, R.plurals.meals_protein, R.string.meals_protein_unknown),
        read(carbs, R.plurals.meals_carbs, R.string.meals_carbs_unknown),
        read(fat, R.plurals.meals_fat, R.string.meals_fat_unknown),
    )

@Composable
private fun read(
    value: Double?,
    @PluralsRes known: Int,
    @StringRes unknown: Int,
): String {
    if (value == null) return stringResource(unknown)
    // Already a whole number: the count only picks the singular or the plural.
    return pluralStringResource(known, value.toInt(), formatFigure(value))
}
