package io.github.tbltgr.lowcalc.feature.foods

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import io.github.tbltgr.lowcalc.core.designsystem.component.formatFigure
import io.github.tbltgr.lowcalc.core.domain.nutrition.FoodBase
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient
import io.github.tbltgr.lowcalc.core.domain.text.MAX_NAME_LENGTH

@Composable
internal fun FormError.text(): String =
    when (this) {
        FormError.Required -> {
            stringResource(R.string.food_form_required)
        }

        FormError.NameTooLong -> {
            pluralStringResource(R.plurals.food_form_name_too_long, MAX_NAME_LENGTH, MAX_NAME_LENGTH)
        }

        FormError.NotANumber -> {
            stringResource(R.string.food_form_not_a_number)
        }

        is FormError.AboveLimit -> {
            stringResource(above, formatFigure(limit))
        }

        FormError.FreeSugarAboveSugar -> {
            stringResource(R.string.food_form_free_sugar_above)
        }

        FormError.AllNeedsSugar -> {
            stringResource(R.string.food_form_free_sugar_all_needs_sugar)
        }
    }

@get:StringRes
private val FormError.AboveLimit.above: Int
    get() {
        val energy = nutrient == Nutrient.ENERGY
        return when (base) {
            FoodBase.G100 -> {
                if (energy) R.string.food_form_energy_above_per_grams else R.string.food_form_grams_above_per_grams
            }

            FoodBase.ML100 -> {
                if (energy) {
                    R.string.food_form_energy_above_per_millilitres
                } else {
                    R.string.food_form_grams_above_per_millilitres
                }
            }

            FoodBase.PIECE -> {
                if (energy) R.string.food_form_energy_above_per_piece else R.string.food_form_grams_above_per_piece
            }
        }
    }
