package io.github.tbltgr.lowcalc.feature.foods

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import io.github.tbltgr.lowcalc.core.designsystem.component.EntryField
import io.github.tbltgr.lowcalc.core.designsystem.component.FieldUnit
import io.github.tbltgr.lowcalc.core.designsystem.component.FigureField
import io.github.tbltgr.lowcalc.core.designsystem.component.FormButton
import io.github.tbltgr.lowcalc.core.designsystem.component.FormButtonKind
import io.github.tbltgr.lowcalc.core.designsystem.component.formPlace
import io.github.tbltgr.lowcalc.core.designsystem.component.rememberFormFocus
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient
import io.github.tbltgr.lowcalc.core.designsystem.R as DesignR

/** Every field of the form, from the name to the button that archives. */
@Composable
internal fun FoodFields(
    state: FoodFormState,
    actions: FoodFormActions,
    modifier: Modifier = Modifier,
) {
    val focus = rememberFormFocus(state.attention, actions.onAttend)
    val errors = state.shownErrors
    Column(modifier, verticalArrangement = Arrangement.spacedBy(LowCalcTheme.spacing.md)) {
        ScanSection(state, actions.onScan, messageModifier = Modifier.formPlace(focus, FormTarget.SCAN))
        EntryField(
            value = state.input.name,
            onValueChange = actions.onName,
            label = stringResource(R.string.food_form_name),
            modifier = Modifier.formPlace(focus, FormTarget.NAME),
            error = errors[FormTarget.NAME]?.text(),
            onNext = { focus.request(FormTarget.ENERGY) },
        )
        state.barcode?.let { BarcodeSection(it, state, actions, Modifier.formPlace(focus, FormTarget.BARCODE)) }
        BaseSection(state, actions, Modifier.formPlace(focus, FormTarget.BASE))

        @Composable
        fun field(
            nutrient: Nutrient,
            next: FormTarget?,
        ) = NutrientField(
            nutrient = nutrient,
            value = state.input.number(nutrient),
            onValueChange = { actions.onNumber(nutrient, it) },
            modifier = Modifier.formPlace(focus, nutrient.target),
            error = errors[nutrient.target]?.text(),
            onNext = next?.let { target -> { focus.request(target) } },
        )
        field(Nutrient.ENERGY, FormTarget.FAT)
        state.macroEnergy()?.let { EnergyWarning(it) }
        field(Nutrient.FAT, FormTarget.CARBS)
        field(Nutrient.CARBS, FormTarget.SUGAR)
        val valued = state.input.freeSugar == FreeSugarKind.VALUE
        field(Nutrient.SUGAR, if (valued) FormTarget.FREE_SUGAR_VALUE else FormTarget.FIBER)
        FreeSugarSection(state, actions, Modifier.formPlace(focus, FormTarget.FREE_SUGAR))
        if (valued) field(Nutrient.FREE_SUGAR, FormTarget.FIBER)
        field(Nutrient.FIBER, FormTarget.PROTEIN)
        field(Nutrient.PROTEIN, FormTarget.SALT)
        field(Nutrient.SALT, next = null)
        if (state.archivable) {
            FormButton(
                label = stringResource(R.string.foods_archive),
                onClick = actions.onAskToArchive,
                kind = FormButtonKind.DESTRUCTIVE,
                enabled = !state.busy && state.done == null,
            )
        }
    }
}

@Composable
private fun NutrientField(
    nutrient: Nutrient,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    error: String? = null,
    onNext: (() -> Unit)? = null,
) {
    val energy = nutrient == Nutrient.ENERGY
    val label = stringResource(nutrient.label)
    val freeSugar = nutrient == Nutrient.FREE_SUGAR
    val shown = if (freeSugar) stringResource(R.string.food_form_free_sugar_value) else label
    FigureField(
        value = value,
        onValueChange = onValueChange,
        label = shown,
        // "Valeur" alone would not say of what.
        spokenLabel = if (freeSugar) "$label, $shown" else label,
        unit =
            FieldUnit(
                symbol = stringResource(if (energy) R.string.food_form_kilocalories else R.string.food_form_grams),
                spoken =
                    stringResource(
                        if (energy) R.string.food_form_kilocalories_spoken else R.string.food_form_grams_spoken,
                    ),
            ),
        placeholder = stringResource(R.string.food_form_unknown),
        modifier = modifier,
        icon = nutrient.icon,
        error = error,
        // With no field after it, the keyboard is done with.
        imeAction = if (onNext == null) ImeAction.Done else ImeAction.Next,
        onNext = onNext,
    )
}

@get:StringRes
private val Nutrient.label: Int
    get() =
        when (this) {
            Nutrient.ENERGY -> R.string.food_form_energy
            Nutrient.PROTEIN -> R.string.food_form_protein
            Nutrient.CARBS -> R.string.food_form_carbs
            Nutrient.FAT -> R.string.food_form_fat
            Nutrient.FIBER -> R.string.food_form_fiber
            Nutrient.SALT -> R.string.food_form_salt
            Nutrient.SUGAR -> R.string.food_form_sugar
            Nutrient.FREE_SUGAR -> R.string.food_form_free_sugar
        }

@get:DrawableRes
private val Nutrient.icon: Int
    get() =
        when (this) {
            Nutrient.ENERGY -> DesignR.drawable.ic_flame
            Nutrient.PROTEIN -> DesignR.drawable.ic_drumstick
            Nutrient.CARBS -> DesignR.drawable.ic_wheat
            Nutrient.FAT -> DesignR.drawable.ic_droplet
            Nutrient.SUGAR, Nutrient.FREE_SUGAR -> DesignR.drawable.ic_candy
            Nutrient.FIBER -> DesignR.drawable.ic_leaf
            Nutrient.SALT -> DesignR.drawable.ic_salt_shaker
        }
