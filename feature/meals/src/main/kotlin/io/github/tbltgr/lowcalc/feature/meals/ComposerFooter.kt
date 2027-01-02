package io.github.tbltgr.lowcalc.feature.meals

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import io.github.tbltgr.lowcalc.core.designsystem.component.EvenRowOrStack
import io.github.tbltgr.lowcalc.core.designsystem.component.FailureLine
import io.github.tbltgr.lowcalc.core.designsystem.component.FormButton
import io.github.tbltgr.lowcalc.core.designsystem.component.FormButtonKind
import io.github.tbltgr.lowcalc.core.designsystem.component.FormFocus
import io.github.tbltgr.lowcalc.core.designsystem.component.SaidText
import io.github.tbltgr.lowcalc.core.designsystem.component.formPlace
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme
import io.github.tbltgr.lowcalc.core.designsystem.R as DesignR

/**
 * What failed, the ways to add a food and the button that saves. In sight under the fields, unless the screen
 * is short.
 */
@Composable
internal fun ComposerFooter(
    state: ComposerState,
    actions: ComposerActions,
    focus: FormFocus<ComposerTarget>,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        val message =
            when (state.failure) {
                ComposerFailure.SAVE -> R.string.composer_save_failed
                ComposerFailure.OPERATION, null -> R.string.meals_operation_failed
            }
        FailureLine(stringResource(message), state.failures)
        Column(
            modifier =
                Modifier.padding(horizontal = LowCalcTheme.spacing.md, vertical = LowCalcTheme.spacing.xs),
            verticalArrangement = Arrangement.spacedBy(LowCalcTheme.spacing.xs),
        ) {
            if (state.tried && state.content.hasNoIngredient) {
                SaidText(
                    stringResource(R.string.composer_no_ingredient),
                    Modifier.formPlace(focus, ComposerTarget.Add),
                )
            }
            EvenRowOrStack(spacing = LowCalcTheme.spacing.xs) {
                FoodButton(R.string.composer_add_food, DesignR.drawable.ic_plus, state, actions.onAddFood)
                FoodButton(R.string.composer_scan, DesignR.drawable.ic_scan_barcode, state, actions.onScan)
            }
            FormButton(
                label = stringResource(R.string.composer_save),
                onClick = actions.onSave,
                kind = FormButtonKind.MAIN,
                // Off from the tap until the screen has left.
                enabled = !state.busy && state.done == null,
            )
        }
    }
}

/** A way to add a food. It leaves the field typed in, or the keyboard would come back with the composer. */
@Composable
private fun FoodButton(
    @StringRes label: Int,
    @DrawableRes icon: Int,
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
        icon = icon,
        // Side by side at twice the text size too.
        tight = true,
    )
}
