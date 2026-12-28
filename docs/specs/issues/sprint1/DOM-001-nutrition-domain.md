---
id: DOM-001
title: Nutrition targets and totals
sprint: 1
release: v0.1.0
order: 6
area: domain
depends_on: [QLT-002]
---

## Problem and scope

Every figure shown by the app must come from one tested place. This ticket implements `docs/calculations.md` (targets, energy status, quantities and totals) in `core/domain`. The food form checks belong to sprint 2.

Files: `core/domain` (`goal/`, `nutrition/` and their tests), `docs/calculations.md`.

Interface:

```kotlin
data class BodyProfile(val weightKg: Double, val bodyFat: Double, val targetBodyFat: Double, val activity: Double)
data class BodyMetrics(val leanMassKg: Double, val targetWeightKg: Double, val basalKcal: Double, val maintenanceKcal: Double)
fun BodyProfile.metrics(): BodyMetrics

enum class EnergyRule { MAXIMUM, RANGE, MINIMUM }
data class GoalSettings(val adjustment: Double, val proteinPerKg: Double, val fatPerKg: Double) { val energyRule: EnergyRule }
data class Targets(val energyKcal: Int, val proteinG: Int, val carbsG: Int, val fatG: Int, val fiberG: Int, val saltG: Int, val freeSugarG: Int, val isFeasible: Boolean)
fun GoalSettings.targetsFor(metrics: BodyMetrics): Targets

sealed interface EnergyStatus {
    data class Remaining(val kcal: Int) : EnergyStatus
    data object Within : EnergyStatus
    data class Reached(val surplusKcal: Int) : EnergyStatus
    data class Over(val kcal: Int) : EnergyStatus
}
fun energyStatus(rule: EnergyRule, targetKcal: Int, eatenKcal: Double): EnergyStatus

enum class Nutrient { ENERGY, PROTEIN, CARBS, FAT, FIBER, SALT, SUGAR, FREE_SUGAR }
enum class FoodBase { G100, ML100, PIECE }
data class Nutrients(val values: Map<Nutrient, Double>) { operator fun get(n: Nutrient): Double? }
fun Nutrients.forQuantity(base: FoodBase, quantity: Double): Nutrients
data class NutrientTotal(val value: Double?, val unknownCount: Int)
fun Iterable<Nutrients>.total(nutrient: Nutrient): NutrientTotal
```

## Dependencies

QLT-002, for the checks and the CI gate.

## Acceptance criteria

- [ ] Tests were written first and `./gradlew :core:domain:test` failed; it now passes.
- [ ] The reference data set of `docs/calculations.md` gives its metrics (target weight within 0.01) and its three rows, with rules `MAXIMUM`, `RANGE` and `MINIMUM`, salt 5, free sugar 50 and `isFeasible` true.
- [ ] `BodyProfile(120.0, 0.05, 0.05, 1.15)` with `GoalSettings(-0.25, 2.3, 1.5)` gives `carbsG == 0` and `isFeasible == false`.
- [ ] Every input bound is enforced with `IllegalArgumentException`, and `NaN` is refused.
- [ ] Energy eaten is rounded to the kcal before comparison. `MAXIMUM`, target 1950: 1630 gives `Remaining(320)`, 1950 `Reached(0)`, 2364 `Over(414)`.
- [ ] `RANGE`, target 2000: 1899 gives `Remaining(101)`, 1900 and 2100 `Within`, 2101 `Over(101)`.
- [ ] `MINIMUM`, target 2475: 2155 gives `Remaining(320)`, 2625 `Reached(150)`.
- [ ] 150 g of a `G100` food with 20 g protein gives 30 g; 2 pieces of 10 kcal give 20 kcal; a missing fibre value is still `null` after `forQuantity`.
- [ ] Salt total of [1.0, unknown, 0.5] is `NutrientTotal(1.5, 1)`; two unknowns give `NutrientTotal(null, 2)`; an empty list gives `NutrientTotal(0.0, 0)`.
- [ ] A negative, zero or `NaN` quantity throws `IllegalArgumentException`.
- [ ] Rounding is one internal function, `floor(x / step + 0.5 + 1e-9) * step`, so that an exact half held just below by floating point goes up.
- [ ] `docs/calculations.md` carries the same figures as the tests.
- [ ] `sh scripts/check.sh` passes.

## Business invariants

- An unknown value is never zero.
- `core/domain` has no Android dependency.

## Definition of Done

`.github/DEFINITION_OF_DONE.md` applies.
