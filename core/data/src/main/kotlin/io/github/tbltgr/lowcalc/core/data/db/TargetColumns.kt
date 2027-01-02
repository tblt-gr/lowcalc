package io.github.tbltgr.lowcalc.core.data.db

import androidx.room3.ColumnInfo
import io.github.tbltgr.lowcalc.core.domain.goal.EnergyRule

/** The goal and the targets that a day copies: energy in kcal, the rest in grams. */
internal data class TargetColumns(
    @ColumnInfo(name = "goal_name") val goalName: String,
    @ColumnInfo(name = "energy_rule") val energyRule: EnergyRule,
    val energy: Int,
    val protein: Int,
    val carbs: Int,
    val fat: Int,
    val fiber: Int,
    val salt: Int,
    @ColumnInfo(name = "free_sugar") val freeSugar: Int,
)
