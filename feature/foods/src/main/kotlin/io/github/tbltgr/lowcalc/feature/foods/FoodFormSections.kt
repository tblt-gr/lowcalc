package io.github.tbltgr.lowcalc.feature.foods

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import io.github.tbltgr.lowcalc.core.designsystem.component.FormButton
import io.github.tbltgr.lowcalc.core.designsystem.component.SaidText
import io.github.tbltgr.lowcalc.core.designsystem.component.TextChoice
import io.github.tbltgr.lowcalc.core.designsystem.component.TextOption
import io.github.tbltgr.lowcalc.core.designsystem.component.formatFigure
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme
import io.github.tbltgr.lowcalc.core.domain.nutrition.FoodBase

/** The barcode, which is not typed, and the food that already has it. */
@Composable
internal fun BarcodeSection(
    barcode: String,
    state: FoodFormState,
    actions: FoodFormActions,
    modifier: Modifier = Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(LowCalcTheme.spacing.xs)) {
        val taken = state.barcodeTaken
        Text(
            text = stringResource(R.string.food_form_barcode, barcode),
            // Read out when a scan brings it. A code that is taken leaves that to what says so, below.
            modifier =
                if (taken == null) {
                    Modifier.semantics { liveRegion = LiveRegionMode.Polite }.focusable()
                } else {
                    Modifier
                },
            color = LowCalcTheme.colors.textSecondary,
            style = LowCalcTheme.typography.bodyRegular,
        )
        if (taken == null) return@Column
        SaidText(stringResource(R.string.food_form_barcode_taken, taken.name))
        val archived = taken.archivedAt != null
        FormButton(
            label =
                stringResource(
                    if (archived) R.string.food_form_barcode_restore else R.string.food_form_barcode_open,
                ),
            onClick = if (archived) actions.onRestoreTaken else actions.onOpenTaken,
            enabled = !state.busy,
        )
    }
}

/** What the values are given for. Once a meal uses the food, only the stored base can be chosen. */
@Composable
internal fun BaseSection(
    state: FoodFormState,
    actions: FoodFormActions,
    modifier: Modifier = Modifier,
) {
    val resources = LocalResources.current
    Column(modifier, verticalArrangement = Arrangement.spacedBy(LowCalcTheme.spacing.xs)) {
        val chosen = state.input.base
        TextChoice(
            label = stringResource(R.string.food_form_base),
            options =
                listOf(
                    FoodBase.G100 to R.string.food_form_base_grams,
                    FoodBase.ML100 to R.string.food_form_base_millilitres,
                    FoodBase.PIECE to R.string.food_form_base_piece,
                ).map { (base, label) ->
                    // The stored one stays on while another is chosen: the way back from a lock found late.
                    val open = !state.locked || (base == state.storedBase && chosen != base)
                    TextOption(base, stringResource(label), enabled = open)
                },
            selected = chosen,
            onSelect = actions.onBase,
        )
        if (state.locked) {
            SaidText(stringResource(R.string.food_form_locked))
            FormButton(
                label = stringResource(R.string.food_form_copy),
                onClick = {
                    actions.onCopy(
                        copyName(state.input.name) { resources.getString(R.string.food_form_copy_name, it) },
                    )
                },
                enabled = !state.busy,
            )
        }
    }
}

/** The choice of the free sugar and what helps to make it. */
@Composable
internal fun FreeSugarSection(
    state: FoodFormState,
    actions: FoodFormActions,
    modifier: Modifier = Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(LowCalcTheme.spacing.xs)) {
        TextChoice(
            label = stringResource(R.string.food_form_free_sugar),
            options =
                listOf(
                    TextOption(FreeSugarKind.NONE, stringResource(R.string.food_form_free_sugar_none)),
                    TextOption(FreeSugarKind.ALL, stringResource(R.string.food_form_free_sugar_all)),
                    TextOption(FreeSugarKind.VALUE, stringResource(R.string.food_form_free_sugar_value)),
                ),
            selected = state.input.freeSugar,
            onSelect = actions.onFreeSugar,
            clearLabel = stringResource(R.string.food_form_free_sugar_clear),
            error = state.shownErrors[FormTarget.FREE_SUGAR]?.text(),
        )
        Text(
            text = stringResource(R.string.food_form_free_sugar_help),
            color = LowCalcTheme.colors.textSecondary,
            style = LowCalcTheme.typography.label,
        )
    }
}

/**
 * Under the energy, when it disagrees with the macros. It keeps nothing from being saved. Announced as it
 * appears, not again at each digit that changes the energy it gives.
 */
@Composable
internal fun EnergyWarning(
    macroEnergy: Double,
    modifier: Modifier = Modifier,
) {
    val first = remember { macroEnergy }
    Text(
        text = stringResource(R.string.food_form_energy_mismatch, formatFigure(macroEnergy)),
        modifier = modifier.semantics { if (macroEnergy == first) liveRegion = LiveRegionMode.Polite },
        color = LowCalcTheme.colors.textPrimary,
        style = LowCalcTheme.typography.label,
    )
}
