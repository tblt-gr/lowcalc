package io.github.tbltgr.lowcalc.feature.meals

import io.github.tbltgr.lowcalc.core.designsystem.component.FigureTexts
import io.github.tbltgr.lowcalc.core.designsystem.component.MacroTexts

/** How the rows of the meals, and of the foods of the picker, write and say their figures. */
internal val MealMacroTexts =
    MacroTexts(
        energy = FigureTexts(R.string.meals_energy, R.plurals.meals_energy_spoken, R.string.meals_energy_unknown),
        protein = FigureTexts(R.string.meals_grams, R.plurals.meals_protein, R.string.meals_protein_unknown),
        carbs = FigureTexts(R.string.meals_grams, R.plurals.meals_carbs, R.string.meals_carbs_unknown),
        fat = FigureTexts(R.string.meals_grams, R.plurals.meals_fat, R.string.meals_fat_unknown),
    )
