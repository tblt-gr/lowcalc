package io.github.tbltgr.lowcalc.feature.meals

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import io.github.tbltgr.lowcalc.core.designsystem.component.MacroRow
import io.github.tbltgr.lowcalc.core.designsystem.component.Macros
import io.github.tbltgr.lowcalc.core.designsystem.component.RowAction
import io.github.tbltgr.lowcalc.core.designsystem.component.SwipeableRow
import io.github.tbltgr.lowcalc.core.designsystem.component.spokenMacros
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme
import io.github.tbltgr.lowcalc.core.designsystem.R as DesignR

/**
 * A saved meal: its name, then its energy and macros. Tapped or swiped right to edit it, swiped left to
 * archive it.
 */
@Composable
internal fun MealListRow(
    meal: MealRow,
    onEdit: () -> Unit,
    onArchive: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val sentence = meal.sentence()
    SwipeableRow(
        modifier = modifier,
        onClick = onEdit,
        startAction =
            RowAction(
                label = stringResource(R.string.meals_edit),
                icon = DesignR.drawable.ic_pencil,
                onAction = onEdit,
            ),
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
                    // The figures alone would be read without saying what each one is.
                    .clearAndSetSemantics { contentDescription = sentence }
                    .padding(horizontal = LowCalcTheme.spacing.md, vertical = LowCalcTheme.spacing.sm),
            verticalArrangement = Arrangement.spacedBy(LowCalcTheme.spacing.xxs),
        ) {
            Text(text = meal.name, color = LowCalcTheme.colors.textPrimary, style = LowCalcTheme.typography.body)
            MacroRow(meal.macros, MealMacroTexts)
        }
    }
}

private val MealRow.macros get() = Macros(energy, protein, carbs, fat)

@Composable
private fun MealRow.sentence(): String = (listOf(name) + spokenMacros(macros, MealMacroTexts)).joinToString()
