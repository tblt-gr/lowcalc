# Calculations

These rules belong to `core/domain` only. Values are `Double`, with no intermediate rounding except where stated.

## Targets

```text
lean_mass     = weight × (1 − body_fat)
target_weight = lean_mass / (1 − target_body_fat)
basal         = 370 + 21.6 × lean_mass
maintenance   = basal × activity
energy_target = round(maintenance × (1 + adjustment), 25)
protein       = protein_per_kg × lean_mass
fat           = fat_per_kg × lean_mass
carbs         = (energy_target − 4 × protein − 9 × fat) / 4
fibre_minimum = 14 × energy_target / 1000
```

`round(x, step)` is the nearest multiple of `step`, halves rounded up: `floor(x / step + 0.5 + 1e-9) * step`. Protein, carbs and fat targets are rounded to 5 g after all of the above, fibre to 1 g.

The `1e-9` rounds up an exact half that binary floating point holds just below it: 2.0 × 116.25 kg of lean mass is 232.5 g of protein, hence a target of 235 g.

If `carbs` is negative (judged before rounding), the carbs target is 0, the screen explains why and the goal cannot be followed. New body data or a new setting can make the followed goal so: it stays followed, with a carbs target of 0.

## Body data

The activity levels offered are the factors 1.15, 1.25, 1.40, 1.55 and 1.70. Any factor within the bounds below stays possible.

Body metrics are displayed with weights (lean mass, target weight) to 0.1 kg and energies (basal rate, maintenance) to 1 kcal, with `round(x, step)`. The targets are computed from the values before this rounding.

Body fat rates and the energy adjustment are fractions, 0.29 for 29 %. They are turned into percentages, and back, by moving the point in decimal: in binary, 0.29 × 100 is 28.999999999999996.

## Goals

| Setting | Step |
|---|---|
| Energy adjustment | 1 % |
| Protein and fat | 0.1 g per kg of lean mass |

A step is computed in decimal, and none goes past a bound below.

The goals proposed at the first setup have adjustments of −13 %, 0 % and +10 %, each with 2.0 g of protein and 1.0 g of fat per kg of lean mass.

## Input bounds

A value outside these bounds is rejected. The bounds themselves are accepted; a value that is not a finite number is rejected.

[Backups of version 1](backup-format.md) depend on the body bounds, the food form checks, the quantity bounds and the `1e-9` tolerance of this document: each may be loosened, never made stricter.

| Input | Minimum | Maximum |
|---|---|---|
| Weight (kg) | 35 | 250 |
| Body fat | 5 % | 60 % |
| Target body fat | 5 % | 40 % |
| Activity factor | 1.15 | 1.80 |
| Energy adjustment | −25 % | +15 % |
| Protein (g per kg of lean mass) | 1.5 | 2.3 |
| Fat (g per kg of lean mass) | 0.7 | 1.5 |

## Reference data set

Fictional profile used by the tests: 80 kg, 20 % body fat, 15 % target, activity 1.40, protein 2.0, fat 1.0. It gives a lean mass of 64 kg, a target weight of 75.29 kg, a basal rate of 1752.4 kcal and a maintenance of 2453.36 kcal.

| Adjustment | kcal | Protein (g) | Carbs (g) | Fat (g) | Fibre (g) |
|---|---|---|---|---|---|
| −15 % | 2075 | 130 | 245 | 65 | 29 |
| 0 % | 2450 | 130 | 340 | 65 | 34 |
| +10 % | 2700 | 130 | 405 | 65 | 38 |

## Nutrient rules

| Nutrient | Rule | Excess signalled |
|---|---|---|
| Energy, negative adjustment | maximum | yes |
| Energy, positive adjustment | minimum | no |
| Energy, no adjustment | target ± 5 % | above +5 % |
| Protein, fat, fibre | minimum | no |
| Carbs | reference | no |
| Salt | maximum 5 g | yes |
| Free sugar | maximum 50 g | yes |

Comparisons use values rounded as displayed.

## Energy status

The domain returns a state, not just a signed number. The same French text is used in the day view and the meal picker.

| Goal | Below target | Target reached | Above |
|---|---|---|---|
| Negative adjustment | "320 restantes" | "Cible atteinte" | "414 de trop" |
| No adjustment | "320 restantes", below −5 % | "Dans la cible", from −5 to +5 % | "180 de trop", above +5 % |
| Positive adjustment | "encore 320" | "Cible atteinte" | "Cible atteinte, +150" |

The energy eaten is rounded to the kcal before comparison, and must be finite and not negative. Remaining and excess energy are counted from the target.

With no adjustment, the target is reached when the rounded energy eaten differs from it by at most 5 % of the target; this limit is not rounded. For a target of 2000 kcal that is 1900 to 2100 kcal. For 2025 kcal, where 5 % is 101.25, it is 1924 to 2126 kcal.

## Progress bar

A bar shows a value, rounded as displayed, against its target, with the [rule of the nutrient](#nutrient-rules). Total sugar has no target.

- Above a maximum, or more than 5 % above the target where the rule is a target ± 5 %, the whole bar is the value: it is filled up to `target / value`, and the rest, `1 − target / value`, is the surplus.
- Otherwise there is no surplus, and the bar is filled up to `value / target`, its whole length at most.
- An unknown value gives an empty bar. With a target of 0, any value above 0 fills the whole bar.

For the energy, there is a surplus exactly when the [status](#energy-status) says that there is too much.

## Quantities, unknown values and totals

- A quantity must be greater than zero and at most 100,000 g, ml or pieces, otherwise it is rejected.
- A quantity or a nutrient value that is not a finite number is rejected, and so is a negative nutrient value.
- An ingredient is worth `base_value × quantity / 100` for a food given per 100 g or 100 ml, and `base_value × quantity` for a food given per piece.
- An unknown value does not count in a total and is never shown as 0.
- Each total carries the number of foods whose value is unknown. The day view shows no mark; the nutrient's detail sheet says, for example, "Total partiel : 3 aliments sans valeur". The composer marks "inconnu" on the expanded ingredient.
- If every food is unknown for a nutrient, the total shows "–", not 0. With no food at all, the total is 0.

## Saved meals

| Food given per | Default quantity | Steps |
|---|---|---|
| 100 g | 100 g | 1 g and 10 g |
| 100 ml | 100 ml | 1 ml and 10 ml |
| Piece | 1 piece | 1 piece |

A step is computed in decimal: 70.1 g less 10 g is 60.1 g. No step goes to 0 or below, nor above the highest quantity; each is judged on its own.

- A meal needs a [name](#names) and at least one ingredient. An incomplete food cannot be in it, and a food may appear twice.
- A meal refers to its foods and copies nothing: editing a food changes the totals of the meals that use it, and an archived food stays in them and keeps counting.

## Food form checks

- A [name](#names), energy, protein, carbs and fat are required. Fibre, salt, sugar and free sugar may stay unknown. A food is incomplete when energy, protein, carbs or fat is unknown.
- For a food given per 100 g or 100 ml, each weight is at most 100 g and energy at most 900 kcal. For a food given per piece, each value is at most 100,000 (kcal or g).
- A barcode is absent or 8 to 14 digits, `0` to `9`.
- Free sugar is none (0), all (equal to total sugar) or a value. With no choice it is unknown. It cannot exceed total sugar. A stored 0 reads back as none, a value equal to a known total sugar as all, any other as a value.
- A non-blocking warning appears when `4 × protein + 4 × carbs + 9 × fat + 2 × fibre` differs from the stated energy by more than 20 % and by more than 40 kcal. Alcohol can explain it. Nothing is judged when energy, protein, carbs or fat is unknown; an unknown fibre leaves its term out.

A value equal to a limit is accepted. The limits, free sugar against total sugar and the two thresholds of the warning are compared with the `1e-9` tolerance of the rounding: 94.9 + 0.2 + 4.9 g is 100 g, not more.

## Names

The name of a food or of a meal is stored without U+FEFF, U+FFFE, U+FFFF and lone surrogates, which the database would change, then trimmed. It must not be blank once stored, and has at most 200 characters, counted in UTF-16 units.

The name of a goal follows the same rule, with at most 40 characters. Two goals may have the same name. A copy takes the name without its final number, one that a space separates from the rest, then the first free number from 2: "Sèche" gives "Sèche 2", and "Sèche 2" gives "Sèche 3". The part before the number is cut so that the whole keeps within 40 characters.

## Display rounding

Salt is displayed to 0.1 g, energy and every other nutrient to a whole number, with `round(x, step)`.

## Name normalisation

Names are compared and searched in one form: trimmed, lower case whatever the language of the phone, without accents, with `œ` as `oe`, `æ` as `ae` and `’` as `'`, and with each run of spaces, no-break spaces included, as one space.

## Number input

- A number is typed with the digits `0` to `9` and at most one separator, a comma or a point. A digit on one side of it is enough: "5," is 5 and ",5" is 0.5.
- Surrounding spaces are ignored. An empty field is no value, never 0.
- Anything else is invalid: a sign, a letter, a second separator, a space inside the number.
- A stored value is written back for editing with a comma, no grouping, no trailing zero and no loss.
