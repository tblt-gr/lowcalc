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

If `carbs` is negative (judged before rounding), the carbs target is 0, the screen explains why and the goal cannot be followed.

## Input bounds

A value outside these bounds is rejected. The bounds themselves are accepted; a value that is not a finite number is rejected.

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

## Quantities, unknown values and totals

- A quantity must be greater than zero, otherwise it is rejected.
- A quantity or a nutrient value that is not a finite number is rejected, and so is a negative nutrient value.
- An ingredient is worth `base_value × quantity / 100` for a food given per 100 g or 100 ml, and `base_value × quantity` for a food given per piece.
- An unknown value does not count in a total and is never shown as 0.
- Each total carries the number of foods whose value is unknown. The day view shows no mark; the nutrient's detail sheet says, for example, "Total partiel : 3 aliments sans valeur". The composer marks "inconnu" on the expanded ingredient.
- If every food is unknown for a nutrient, the total shows "–", not 0. With no food at all, the total is 0.

## Food form checks

- Free sugar is none (0), all (equal to total sugar) or a value. With no choice it is unknown. It cannot exceed total sugar.
- A non-blocking warning appears when `4 × protein + 4 × carbs + 9 × fat + 2 × fibre` differs from the stated energy by more than 20 % and by more than 40 kcal. Alcohol can explain it.
