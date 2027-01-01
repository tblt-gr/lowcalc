# Backup format

A backup is one file that holds the profile, the foods and the saved meals. It is what is left after a phone is lost, so every later version of the app reads it. This document is version 1. The file is not encrypted.

## The file

- One [JSON](https://www.rfc-editor.org/rfc/rfc8259) object, encoded in UTF-8. The app writes no byte order mark and no spaces between values. A reader skips one byte order mark and accepts any white space that JSON allows.
- At most 20,971,520 bytes (20 MiB).
- Keys come in any order. The order of the items of an array is kept.
- Every field below is present, with `null` where the table allows it. No other field, and no key twice in an object.
- A number is written as a JSON number, never as a text. `version`, `id` and `foodId` are whole numbers, written without a fraction or an exponent.
- Any other number may have both. It is read as the nearest IEEE 754 64-bit double and must be finite: `1e400` is refused, `1e-400` is 0.

## Version

A reader judges `version` before anything else, `format` included: a file with a greater version than the reader knows is too recent, whatever else it holds. It only has to be a JSON object in UTF-8, within the size above, with one `version` that is a whole number above 0. A reader of version 1 also refuses, as invalid, a file with a value nested more than 64 levels below the root object, or with an object of more than 10,000 keys.

Any change to the content of the file raises `version`: a field, a value of a list, a meaning, a limit. A rule below is never made stricter for version 1, so that no file written by a released app is refused. The files of [`v0.2.0`](../core/data/src/test/resources/backups) are tested unchanged by every version.

## Fields

### Root

| Field | Type | Content |
|---|---|---|
| `format` | text | `lowcalc-backup` |
| `version` | whole number | `1` |
| `appVersion` | text | Version of the app that wrote the file, for information. It holds no half of a surrogate pair |
| `createdAt` | time | When the file was written |
| `profile` | object | [Profile](#profile) |
| `foods` | array | [Foods](#food), archived ones included. The app writes them by id |
| `meals` | array | [Saved meals](#meal), archived ones included. The app writes them by id |

### Time

An instant in UTC, precise to the millisecond, in the proleptic Gregorian calendar: `2027-01-05T09:00:00Z`, or with three decimals when the milliseconds are not zero, `2027-01-05T09:00:00.120Z`. Hours go from 00 to 23 and there is no leap second.

A year from 0000 to 9999 has four digits and no sign. A later one has a `+` and no leading zero (`+10000`), an earlier one a `-` and at least four digits (`-0001`). The times are those that a signed 64-bit count of milliseconds since 1970 holds, from `-292275055-05-16T16:47:04.192Z` to `+292278994-08-17T07:12:55.807Z`.

No other spelling is read: no offset, no lower case, no `.000`, no more or fewer than three decimals, no `+010000` and no `-0000`.

No order is required between two times: the clock of a phone can go back.

### Id

A whole number from 1 to 9,007,199,254,740,991, unique among the foods, and among the meals. A restore keeps it.

### Name

A text that:

- is not blank: it holds at least one character that is neither white space nor a byte order mark (U+FEFF). White space here is U+0009 to U+000D, U+001C to U+0020, U+00A0, U+1680, U+2000 to U+200A, U+2028, U+2029, U+202F, U+205F and U+3000, and nothing else: U+0085, U+180E and U+200B are not;
- has at most 200 UTF-16 code units: a character above U+FFFF counts for two;
- does not start with U+FEFF, and holds no U+FFFE, no U+FFFF and no half of a surrogate pair, which the database would change.

Nothing else is required: it may hold line breaks or other control characters. Two foods or two meals may have the same name. The app writes names without any U+FEFF and with no white space at either end; a reader accepts both where the rules above do.

The normalized form used to search is not in the file: a restore computes it again.

### Profile

| Field | Type | Content |
|---|---|---|
| `weightKg` | number or `null` | Weight in kg |
| `bodyFat` | number or `null` | Body fat, as a fraction: `0.2` for 20 % |
| `targetBodyFat` | number or `null` | Target body fat, as a fraction |
| `activity` | number or `null` | Activity factor |
| `themeMode` | text | `SYSTEM` (the theme of the phone), `LIGHT` or `DARK` |

The four body values are all `null` (not entered) or all numbers within these bounds, bounds included and with no tolerance:

| Field | Minimum | Maximum |
|---|---|---|
| `weightKg` | 35 | 250 |
| `bodyFat` | 0.05 | 0.6 |
| `targetBodyFat` | 0.05 | 0.4 |
| `activity` | 1.15 | 1.8 |

### Food

| Field | Type | Content |
|---|---|---|
| `id` | id | |
| `name` | name | |
| `base` | text | What the nutrients are given for: `G100` (100 g), `ML100` (100 ml) or `PIECE` (one piece) |
| `barcode` | text or `null` | 8 to 14 digits, `0` to `9`. Unique among all foods |
| `nutrients` | object | [Nutrients](#nutrients) |
| `origin` | text | `MANUAL` (typed), `IMPORT` (from a file) or `OFF` (from Open Food Facts) |
| `createdAt` | time | |
| `updatedAt` | time | |
| `archivedAt` | time or `null` | `null` for a food that is not archived |

### Nutrients

Energy in kcal, everything else in grams, for the quantity that `base` names. The keys are `energy`, `protein`, `carbs`, `fat`, `fiber`, `salt`, `sugar` and `freeSugar`.

**An unknown value has no key. It is not zero**, and `null` is not accepted. `"nutrients": {}` is a food of which nothing is known.

Each value is finite, not negative (`-0.0` is accepted) and within the limit of its base:

| `base` | `energy` | Every other nutrient |
|---|---|---|
| `G100`, `ML100` | 900 | 100 |
| `PIECE` | 100,000 | 100,000 |

When `sugar` and `freeSugar` are both known, `freeSugar` is not above `sugar`. For these two rules a value is above its limit when `value > limit + 1e-9`, computed in 64-bit doubles: 100.0000000009 is not above 100.

Energy, protein, carbs or fat may be unknown, whatever the origin: such a food is incomplete, and no meal may use it. Nothing else is required: the energy need not match the macronutrients, and their sum is not limited.

### Meal

| Field | Type | Content |
|---|---|---|
| `id` | id | |
| `name` | name | |
| `createdAt` | time | |
| `updatedAt` | time | |
| `archivedAt` | time or `null` | `null` for a meal that is not archived |
| `items` | array | The [ingredients](#item), in their order. At least one |

### Item

| Field | Type | Content |
|---|---|---|
| `foodId` | id | A food of `foods`, archived or not, with its energy, protein, carbs and fat |
| `quantity` | number | In g, ml or pieces, as the `base` of the food says. Above 0 and at most 100,000, with no tolerance |

The same food may appear twice. A meal holds no copy of the values of its foods.

## Restore

A file is judged whole before anything is written: one value that breaks a rule refuses all of it. A restore then replaces the profile, the foods and the saved meals in one transaction. Nothing of the former data is merged with the file, and a failure or the death of the app leaves the former data as it was.

## What the app writes

- Every table as it is at one moment.
- Names [as they are stored](calculations.md#names).
- `-0` is never written, as the database does not keep its sign.
- A stored profile that the app does not show, such as a weight out of bounds, is written as the app reads it: no body data, or the theme of the phone.
- The app reads the file back before it writes it. Data that would give a file it refuses, or one above the size limit, fails the export, and nothing is written.

## Example

```json
{ "format": "lowcalc-backup", "version": 1, "appVersion": "0.2.0", "createdAt": "2027-01-05T09:00:00Z",
  "profile": { "weightKg": null, "bodyFat": null, "targetBodyFat": null, "activity": null,
               "themeMode": "SYSTEM" },
  "foods": [ { "id": 1, "name": "Flocons", "base": "G100", "barcode": null,
               "nutrients": { "energy": 370.0, "protein": 13.0, "carbs": 60.0, "fat": 7.0 },
               "origin": "MANUAL", "createdAt": "2027-01-01T08:00:00Z",
               "updatedAt": "2027-01-01T08:00:00Z", "archivedAt": null } ],
  "meals": [ { "id": 1, "name": "Porridge", "createdAt": "2027-01-02T08:00:00Z",
               "updatedAt": "2027-01-02T08:00:00Z", "archivedAt": null,
               "items": [ { "foodId": 1, "quantity": 80.0 } ] } ] }
```
