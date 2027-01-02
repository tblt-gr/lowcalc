package io.github.tbltgr.lowcalc.feature.meals

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.semantics
import io.github.tbltgr.lowcalc.core.designsystem.component.Figure
import io.github.tbltgr.lowcalc.core.designsystem.component.FormButton
import io.github.tbltgr.lowcalc.core.designsystem.component.FormButtonKind
import io.github.tbltgr.lowcalc.core.designsystem.component.FormFocus
import io.github.tbltgr.lowcalc.core.designsystem.component.Macros
import io.github.tbltgr.lowcalc.core.designsystem.component.RowAction
import io.github.tbltgr.lowcalc.core.designsystem.component.SwipeableRow
import io.github.tbltgr.lowcalc.core.designsystem.component.formPlace
import io.github.tbltgr.lowcalc.core.designsystem.component.formatFigure
import io.github.tbltgr.lowcalc.core.designsystem.component.spokenMacros
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient
import io.github.tbltgr.lowcalc.core.designsystem.R as DesignR

/**
 * An ingredient: its name and energy, its quantity and the steps. A tap shows its values, a swipe to the left
 * removes it. [next] is the line whose quantity the keyboard goes to, none after the last.
 */
@Composable
internal fun IngredientLine(
    ingredient: LineContent,
    error: String?,
    focus: FormFocus<ComposerTarget>,
    next: Long?,
    actions: LineActions,
    modifier: Modifier = Modifier,
) {
    val key = ingredient.line.key
    val name = ingredient.food.name
    SwipeableRow(
        modifier = modifier,
        onClick = { actions.onToggle(key) },
        endAction =
            RowAction(
                label = stringResource(R.string.composer_remove),
                icon = DesignR.drawable.ic_x,
                destructive = true,
                onAction = { actions.onRemove(key) },
            ),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = LowCalcTheme.spacing.md, vertical = LowCalcTheme.spacing.sm),
            verticalArrangement = Arrangement.spacedBy(LowCalcTheme.spacing.xs),
        ) {
            LineName(ingredient, onToggle = { actions.onToggle(key) })
            QuantityLine(ingredient, error, focus, next, actions)
            if (ingredient.line.expanded) LineValues(ingredient, onRemove = { actions.onRemove(key) })
        }
    }
}

/** Brings the line it is set on into view once, then calls [onReveal]. */
@Composable
internal fun Modifier.revealedOnce(
    reveal: Boolean,
    onReveal: () -> Unit,
): Modifier {
    val view = remember { BringIntoViewRequester() }
    val revealed by rememberUpdatedState(onReveal)
    LaunchedEffect(reveal) {
        if (!reveal) return@LaunchedEffect
        // Laid out first.
        withFrameNanos {}
        view.bringIntoView()
        revealed()
    }
    return bringIntoViewRequester(view)
}

@Composable
private fun LineName(
    ingredient: LineContent,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val energy = ingredient.figures?.get(Nutrient.ENERGY)
    val spoken =
        listOf(
            ingredient.food.name,
            spokenMacros(Macros(energy, null, null, null), MealMacroTexts).first(),
        ).joinToString()
    val expanded = ingredient.line.expanded
    // The energy stays whole: a long name wraps beside it.
    Row(
        modifier =
            modifier.fillMaxWidth().clearAndSetSemantics {
                contentDescription = spoken
                val toggle = {
                    onToggle()
                    true
                }
                if (expanded) collapse(action = toggle) else expand(action = toggle)
            },
        horizontalArrangement = Arrangement.spacedBy(LowCalcTheme.spacing.sm),
    ) {
        Text(
            text = ingredient.food.name,
            modifier = Modifier.weight(1f).alignByBaseline(),
            color = LowCalcTheme.colors.textPrimary,
            style = LowCalcTheme.typography.body,
        )
        Figure(
            text = stringResource(R.string.meals_energy, formatFigure(energy)),
            modifier = Modifier.alignByBaseline(),
        )
    }
}

@Composable
private fun LineValues(
    ingredient: LineContent,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(LowCalcTheme.spacing.sm)) {
        // With no quantity there is nothing to know: a dash, not "inconnu".
        NutrientLines(
            figures = ingredient.figures ?: COMPOSER_NUTRIENTS.associateWith { null },
            namesUnknown = ingredient.figures != null,
        )
        LineButton(
            label = stringResource(R.string.composer_remove),
            name = ingredient.food.name,
            onClick = onRemove,
            kind = FormButtonKind.DESTRUCTIVE,
        )
    }
}
