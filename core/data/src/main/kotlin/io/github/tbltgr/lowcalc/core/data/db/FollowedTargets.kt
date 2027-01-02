package io.github.tbltgr.lowcalc.core.data.db

import io.github.tbltgr.lowcalc.core.data.toBody
import io.github.tbltgr.lowcalc.core.domain.day.Today
import io.github.tbltgr.lowcalc.core.domain.goal.GoalSettings
import io.github.tbltgr.lowcalc.core.domain.goal.metrics
import io.github.tbltgr.lowcalc.core.domain.goal.targetsFor
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * What a day copies from the goal followed now: null without one, or without body data within their bounds.
 * Goal settings outside their bounds, which nothing in the app writes, throw.
 * This read is for a transaction that writes it.
 */
internal suspend fun GoalDao.followedTargets(): TargetColumns? = profileWithGoal()?.targets()

/**
 * Writes [followedTargets] into every stored day from today on, and nothing without them. For the transaction of a
 * change of them: [today] is read here, so inside it.
 */
internal suspend fun GoalDao.updateDaysFromToday(today: Today) {
    val targets = followedTargets() ?: return
    with(targets) {
        val from = today.date().toString()
        updateDayTargets(from, goalName, energyRule, energy, protein, carbs, fat, fiber, salt, freeSugar)
    }
}

internal val GoalEntity.settings: GoalSettings
    get() = GoalSettings(adjustment, proteinPerKg, fatPerKg)

/** [followedTargets], again each time that they change. */
internal fun GoalDao.followedTargetsChanges(): Flow<TargetColumns?> =
    profileWithGoalChanges().map { it?.targets() }.distinctUntilChanged()

private fun ProfileWithGoal.targets(): TargetColumns? {
    val body = profile.toBody()
    if (body == null || goal == null) return null
    val settings = goal.settings
    // A goal that cannot be met stays followed: its carbs target is 0.
    val targets = settings.targetsFor(body.metrics())
    return TargetColumns(
        goalName = goal.name,
        energyRule = settings.energyRule,
        energy = targets.energyKcal,
        protein = targets.proteinG,
        carbs = targets.carbsG,
        fat = targets.fatG,
        fiber = targets.fiberG,
        salt = targets.saltG,
        freeSugar = targets.freeSugarG,
    )
}
