---
id: FOOD-001
title: Food model, checks and repository contract
sprint: 2
release: v0.2.0
order: 1
area: food
depends_on: []
---

## Problem and scope

Foods are what meals, scan, import and backup are made of. This ticket defines them and their rules in `core/domain`: no storage, no screen.

Files: `core/domain` (`food/`, `nutrition/`, `text/`, their tests), `docs/calculations.md`.

Interface, under `io.github.tbltgr.lowcalc.core.domain` (`Nutrient`, `FoodBase` and `Nutrients` exist):

```kotlin
// food/
enum class FoodOrigin { MANUAL, IMPORT, OFF }
data class Food(
    val id: Long, val name: String, val base: FoodBase, val barcode: String?,
    val nutrients: Nutrients, val origin: FoodOrigin,
    val createdAt: Instant, val updatedAt: Instant, val archivedAt: Instant?,
) { val isIncomplete: Boolean } // energy, protein, carbs or fat unknown
data class FoodDraft(
    val name: String, val base: FoodBase, val barcode: String?,
    val nutrients: Nutrients, val origin: FoodOrigin,
)
sealed interface FoodProblem {
    data object BlankName : FoodProblem
    data class Missing(val nutrient: Nutrient) : FoodProblem
    data class AboveLimit(val nutrient: Nutrient, val limit: Double) : FoodProblem
    data object FreeSugarAboveSugar : FoodProblem
    data object InvalidBarcode : FoodProblem
}
fun FoodDraft.problems(): Set<FoodProblem>
fun FoodBase.limitFor(nutrient: Nutrient): Double? // null: no upper limit
fun energyMismatch(nutrients: Nutrients): Double? // the energy the macros give, when it disagrees
sealed interface FreeSugar {
    data object None : FreeSugar
    data object All : FreeSugar
    data class Value(val grams: Double) : FreeSugar
}
fun Nutrients.freeSugarChoice(): FreeSugar?

sealed interface SaveFoodResult {
    data class Saved(val id: Long) : SaveFoodResult
    data class BarcodeTaken(val food: Food) : SaveFoodResult
    data object BaseLocked : SaveFoodResult
}
interface FoodRepository {
    fun foods(query: String = ""): Flow<List<Food>> // not archived
    fun archivedFoods(): Flow<List<Food>>
    suspend fun food(id: Long): Food?
    suspend fun foodByBarcode(barcode: String): Food? // archived included
    suspend fun isBaseLocked(id: Long): Boolean
    suspend fun save(id: Long?, draft: FoodDraft): SaveFoodResult // null creates
    suspend fun archive(id: Long)
    suspend fun restore(id: Long)
}

// nutrition/
fun Nutrient.rounded(value: Double): Double // as displayed

// text/
fun normalizeName(name: String): String
sealed interface DecimalInput {
    data object Empty : DecimalInput
    data class Number(val value: Double) : DecimalInput
    data object Invalid : DecimalInput
}
fun parseDecimal(text: String): DecimalInput
fun editableDecimal(value: Double): String
```

## Rules

Values are per 100 g (`G100`), per 100 ml (`ML100`) or per piece (`PIECE`). Energy in kcal, the rest in grams.

| Rule | Detail |
|---|---|
| Required | Name (not blank once trimmed), energy, protein, carbs, fat. Fibre, salt, sugar and free sugar may stay unknown |
| Limits | For `G100` and `ML100`: every weight at most 100, energy at most 900. For `PIECE`: none. A negative or non-finite value is already refused by `Nutrients` |
| Free sugar | None (0), all (equal to total sugar) or a value; no choice is unknown. Never above total sugar when both are known |
| Reading back the choice | 0 is `None`; equal to a known sugar is `All`; another value is `Value`; unknown is no choice |
| Energy mismatch | `4 × protein + 4 × carbs + 9 × fat + 2 × fibre` differs from the stated energy by more than 20 % of it **and** by more than 40 kcal. No result if energy or a macro is unknown; an unknown fibre leaves its term out |
| Barcode | Null, or 8 to 14 digits |
| Rounding for display | Salt to 0.1 g, everything else to a whole number, halves up, with the rounding of the domain |
| Name normalisation | Trimmed, lower case, accents removed, `œ` as `oe`, `æ` as `ae`, `’` as `'`, runs of spaces as one |
| Decimal input | Comma or point; surrounding spaces ignored; empty is `Empty`; a sign, a letter or two separators are `Invalid` |
| Editable form | Comma, no grouping, no trailing zero, no loss: `parseDecimal(editableDecimal(x))` gives `x` |

`BarcodeTaken` covers archived foods too: a barcode is unique over all foods. `BaseLocked` means the base cannot change because a saved meal uses the food.

Left out: storage (DAT-002), screens, meals (MEAL-001).

## Dependencies

None.

## Acceptance criteria

Tests are written first and fail. `./gradlew :core:domain:test` runs them.

- [ ] Each rule of the table has a test, bounds included: 100 g and 900 kcal pass, 100.01 and 900.01 do not; a piece of 1200 kcal passes.
- [ ] `FoodProblem` is reported per missing required value, all at once.
- [ ] An empty input is `Empty`, never `Number(0.0)`; "0" is `Number(0.0)`; "0,3" and "0.3" are equal.
- [ ] `energyMismatch`: no result at exactly 40 kcal or exactly 20 %, a result just above both; none with an unknown macro.
- [ ] `normalizeName("  Œufs   Brouillés ")` is `"oeufs brouilles"`.
- [ ] Salt 0.2 + 4.4 + 0.4 g rounds to 5.0; 0.05 rounds to 0.1.
- [ ] The public limits are the only copy of the bounds.
- [ ] `docs/calculations.md` owns the limits, display rounding and name normalisation.
- [ ] `sh scripts/check.sh` passes.

## Business invariants

- An unknown value is absent, never 0.
- `core/domain` has no Android dependency.

## Definition of Done

`.github/DEFINITION_OF_DONE.md` applies.
