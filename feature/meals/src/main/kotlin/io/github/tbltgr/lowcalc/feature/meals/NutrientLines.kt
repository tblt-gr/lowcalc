package io.github.tbltgr.lowcalc.feature.meals

import androidx.annotation.DrawableRes
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import io.github.tbltgr.lowcalc.core.designsystem.component.formatFigure
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme
import io.github.tbltgr.lowcalc.core.designsystem.theme.tabularDigits
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient
import io.github.tbltgr.lowcalc.core.designsystem.R as DesignR

/**
 * The values of a meal or of an ingredient, one nutrient per line. With [namesUnknown], an unknown value is
 * written "inconnu", and otherwise as a dash.
 */
@Composable
internal fun NutrientLines(
    figures: Figures,
    modifier: Modifier = Modifier,
    namesUnknown: Boolean = false,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(LowCalcTheme.spacing.xxs)) {
        COMPOSER_NUTRIENTS.forEach { nutrient -> NutrientLine(nutrient, figures[nutrient], namesUnknown) }
    }
}

@Composable
private fun NutrientLine(
    nutrient: Nutrient,
    value: Double?,
    namesUnknown: Boolean,
    modifier: Modifier = Modifier,
) {
    val label = stringResource(nutrient.label)
    val energy = nutrient == Nutrient.ENERGY
    val figure = formatFigure(value, decimals = if (nutrient == Nutrient.SALT) 1 else 0)
    val written =
        when {
            value == null && namesUnknown -> stringResource(R.string.composer_unknown)
            else -> stringResource(if (energy) R.string.meals_energy else R.string.meals_grams, figure)
        }
    val spoken =
        if (value == null) {
            stringResource(R.string.composer_unknown_spoken, label)
        } else {
            val unit: Int =
                if (energy) R.plurals.composer_kilocalories_spoken else R.plurals.composer_grams_spoken
            spoken(unit, value, label, figure)
        }
    // At a large size, the value goes under the name that leaves it no room.
    FlowRow(
        modifier = modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = spoken },
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        NutrientName(label, nutrient.icon)
        Text(
            text = tabularDigits(written),
            color = LowCalcTheme.colors.textPrimary,
            style = LowCalcTheme.typography.body,
        )
    }
}

// The count only picks the singular or the plural: 1,5 is singular in French, as 1 is.
@Composable
private fun spoken(
    @PluralsRes unit: Int,
    value: Double,
    label: String,
    figure: String,
): String = pluralStringResource(unit, value.toInt(), label, figure)

@Composable
private fun NutrientName(
    label: String,
    @DrawableRes icon: Int,
    modifier: Modifier = Modifier,
) {
    val color = LowCalcTheme.colors.textSecondary
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(LowCalcTheme.spacing.xxs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = null,
            modifier = Modifier.size(with(LocalDensity.current) { LowCalcTheme.sizes.figureIcon.toDp() }),
            tint = color,
        )
        Text(text = label, color = color, style = LowCalcTheme.typography.bodyRegular)
    }
}

@get:StringRes
private val Nutrient.label: Int
    get() =
        when (this) {
            Nutrient.ENERGY -> R.string.composer_energy
            Nutrient.PROTEIN -> R.string.composer_protein
            Nutrient.CARBS -> R.string.composer_carbs
            Nutrient.FAT -> R.string.composer_fat
            Nutrient.SALT -> R.string.composer_salt
            Nutrient.FREE_SUGAR, Nutrient.SUGAR -> R.string.composer_free_sugar
            Nutrient.FIBER -> R.string.composer_fibre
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
