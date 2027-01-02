package io.github.tbltgr.lowcalc.feature.meals

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import io.github.tbltgr.lowcalc.core.designsystem.component.FieldUnit
import io.github.tbltgr.lowcalc.core.designsystem.component.formatFigure
import io.github.tbltgr.lowcalc.core.domain.meal.MAX_QUANTITY
import io.github.tbltgr.lowcalc.core.domain.nutrition.FoodBase
import io.github.tbltgr.lowcalc.core.domain.text.MAX_NAME_LENGTH

@Composable
internal fun NameError.text(): String =
    when (this) {
        NameError.BLANK -> {
            stringResource(R.string.composer_name_required)
        }

        NameError.TOO_LONG -> {
            pluralStringResource(R.plurals.composer_name_too_long, MAX_NAME_LENGTH, MAX_NAME_LENGTH)
        }
    }

@Composable
internal fun LineError.text(): String =
    when (this) {
        LineError.NOT_ABOVE_ZERO -> {
            stringResource(R.string.composer_quantity_not_positive)
        }

        LineError.ABOVE_MAXIMUM -> {
            stringResource(R.string.composer_quantity_above, formatFigure(MAX_QUANTITY))
        }

        LineError.INCOMPLETE_FOOD -> {
            stringResource(R.string.composer_incomplete_food)
        }
    }

/** The unit of the quantity of this line: a piece agrees with what is typed. */
@Composable
internal fun LineContent.unit(): FieldUnit =
    when (food.base) {
        FoodBase.G100 -> {
            FieldUnit(
                stringResource(R.string.composer_grams),
                stringResource(R.string.composer_grams_unit_spoken),
            )
        }

        FoodBase.ML100 -> {
            FieldUnit(
                stringResource(R.string.composer_millilitres),
                stringResource(R.string.composer_millilitres_unit_spoken),
            )
        }

        FoodBase.PIECE -> {
            // The count only picks the singular or the plural: 1,5 is singular in French, as 1 is.
            val count =
                line.quantity
                    .toQuantity()
                    .takeIf { it.isFinite() }
                    ?.toInt() ?: 1
            val pieces = pluralStringResource(R.plurals.composer_pieces, count)
            FieldUnit(pieces, pieces)
        }
    }

/** A step both ways: what is written on its buttons, and what TalkBack says they do. */
internal data class StepTexts(
    val less: String,
    val more: String,
    val lessSaid: String,
    val moreSaid: String,
)

@Composable
internal fun FoodBase.stepTexts(step: Double): StepTexts {
    val (less, more) =
        when (this) {
            FoodBase.G100 -> R.string.composer_less_grams to R.string.composer_more_grams
            FoodBase.ML100 -> R.string.composer_less_millilitres to R.string.composer_more_millilitres
            FoodBase.PIECE -> R.string.composer_less_piece to R.string.composer_more_piece
        }
    val figure = formatFigure(step)
    return StepTexts(
        less = stringResource(R.string.composer_step_less, figure),
        more = stringResource(R.string.composer_step_more, figure),
        lessSaid = stringResource(less, figure),
        moreSaid = stringResource(more, figure),
    )
}
