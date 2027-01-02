package io.github.tbltgr.lowcalc.feature.meals

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import io.github.tbltgr.lowcalc.core.designsystem.component.EntryField
import io.github.tbltgr.lowcalc.core.designsystem.component.EvenRowOrStack
import io.github.tbltgr.lowcalc.core.designsystem.component.FormButton
import io.github.tbltgr.lowcalc.core.designsystem.component.FormButtonKind
import io.github.tbltgr.lowcalc.core.designsystem.component.FormFocus
import io.github.tbltgr.lowcalc.core.designsystem.component.SaidText
import io.github.tbltgr.lowcalc.core.designsystem.component.SettledTouches
import io.github.tbltgr.lowcalc.core.designsystem.component.SurfaceCard
import io.github.tbltgr.lowcalc.core.designsystem.component.formPlace
import io.github.tbltgr.lowcalc.core.designsystem.component.rememberFormFocus
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme

/** Everything of the composer that scrolls, from the name to the button that archives. */
@Composable
internal fun ComposerFields(
    state: ComposerState,
    actions: ComposerActions,
    modifier: Modifier = Modifier,
) {
    val focus = rememberFormFocus(state.attention, actions.onAttend)
    val content = state.content
    Column(modifier, verticalArrangement = Arrangement.spacedBy(LowCalcTheme.spacing.md)) {
        val first =
            content.lines
                .firstOrNull()
                ?.line
                ?.key
        EntryField(
            value = state.name,
            onValueChange = actions.onName,
            label = stringResource(R.string.composer_name),
            modifier = Modifier.formPlace(focus, ComposerTarget.Name),
            error = content.nameError?.takeIf { state.tried }?.text(),
            onNext = first?.let { { focus.request(ComposerTarget.Quantity(it)) } },
        )
        SurfaceCard { NutrientLines(content.totals, Modifier.padding(LowCalcTheme.spacing.md)) }
        if (content.lines.isNotEmpty()) {
            // A line that goes brings the next one under the finger, its button where the other was.
            SettledTouches(content.lines.map { it.line.key }) {
                Ingredients(state, content.lines, focus, actions)
            }
        }
        AddButtons(state, content, focus, actions)
        if (state.id != null && !state.archived) {
            FormButton(
                label = stringResource(R.string.meals_archive),
                onClick = actions.onAskToArchive,
                kind = FormButtonKind.DESTRUCTIVE,
                enabled = !state.busy && state.done == null,
            )
        }
    }
}

@Composable
private fun Ingredients(
    state: ComposerState,
    lines: List<LineContent>,
    focus: FormFocus<ComposerTarget>,
    actions: ComposerActions,
    modifier: Modifier = Modifier,
) {
    SurfaceCard(modifier) {
        lines.forEachIndexed { index, ingredient ->
            // Its own swipe and focus, whatever goes above it.
            key(ingredient.line.key) {
                if (index > 0) {
                    HorizontalDivider(
                        thickness = LowCalcTheme.sizes.hairline,
                        color = LowCalcTheme.colors.hairline,
                    )
                }
                IngredientLine(
                    ingredient = ingredient,
                    error = ingredient.error?.takeIf { state.tried }?.text(),
                    focus = focus,
                    next = lines.getOrNull(index + 1)?.line?.key,
                    actions = actions.line,
                    modifier = Modifier.revealedOnce(state.reveal == ingredient.line.key, actions.onReveal),
                )
            }
        }
    }
}

@Composable
private fun AddButtons(
    state: ComposerState,
    content: ComposerContent,
    focus: FormFocus<ComposerTarget>,
    actions: ComposerActions,
    modifier: Modifier = Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(LowCalcTheme.spacing.xs)) {
        if (state.tried && content.hasNoIngredient) {
            SaidText(
                stringResource(R.string.composer_no_ingredient),
                Modifier.formPlace(focus, ComposerTarget.Add),
            )
        }
        EvenRowOrStack(spacing = LowCalcTheme.spacing.xs) {
            FoodButton(R.string.composer_add_food, state, actions.onAddFood)
            FoodButton(R.string.composer_scan, state, actions.onScan)
        }
    }
}

/** A way to add a food. It leaves the field typed in, or the keyboard would come back with the composer. */
@Composable
private fun FoodButton(
    @StringRes label: Int,
    state: ComposerState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val focused = LocalFocusManager.current
    FormButton(
        label = stringResource(label),
        onClick = {
            focused.clearFocus()
            onClick()
        },
        modifier = modifier,
        enabled = !state.busy && state.done == null,
    )
}
