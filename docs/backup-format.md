# Backup format

A backup is one file that holds the profile, the foods and the saved meals. It is what is left after a phone is lost, so every later version of the app reads it. This document is version 1. The file is not encrypted.

## The file

- One [JSON](https://www.rfc-editor.org/rfc/rfc8259) object, encoded in UTF-8. The app writes no byte order mark and no spaces between values. A reader skips one byte order mark and accepts any white space that JSON allows.
- At most 20,971,520 bytes (20 MiB).
- Keys come in any order. The order of the items of an array is kept.
- Every field below is present, with `null` where the table allows it. No other field, and no key twice in an object.
- A number is written as a JSON number, never as a text. `version`, `id` and `foodId` are whole numbers, written without a fraction or an exponent. Any other number may have both.

## Version

A reader judges `version` before anything else, `format` included: a file with a greater version than the reader knows is too recent, whatever else it holds. It only has to be a JSON object in UTF-8, within the size above, with one `version` that is a whole number above 0. A reader of version 1 also refuses, as invalid, a file nested more than 64 values deep or with an object of more than 10,000 keys.

Any change to the content of the file raises `version`: a field, a value of a list, a meaning. A rule below is never made stricter for version 1, so that no file written by a released app is refused. The files of [`v0.2.0`](../core/data/src/test/resources/backups) are tested unchanged by every version.

## Fields

### Root

| Field | Type | Content |
|---|---|---|
| `format` | text | `lowcalc-backup` |
| `version` | whole number | `1` |
| `appVersion` | text | Version of the app that wrote the file, for information |
| `createdAt` | time | When the file was written |
| `profile` | object | [Profile](#profile) |
| `foods` | array | [Foods](#food), archived ones included. The app writes them by id |
| `meals` | array | [Saved meals](#meal), archived ones included. The app writes them by id |

### Time

An instant in UTC, precise to the millisecond, written as `2027-01-05T09:00:00Z`, or with three decimals when the milliseconds are not zero: `2027-01-05T09:00:00.120Z`. No other spelling is read: no offset, no `.000`, no more than three decimals. A year after 9999 starts with `+`, one before year 0 with `-`.

No order is required between two times: the clock of a phone can go back.

### Id

A whole number from 1 to 9,007,199,254,740,991, unique among the foods, and among the meals. A restore keeps it.

### Name

A text that is not blank. Blank means empty, or made of white space and byte order marks (U+FEFF) only, and a no-break space is white space. A name does not start with U+FFFE and holds no half of a surrogate pair. Nothing else is required: it may start or end with spaces, hold line breaks or other control characters, and has no maximum length of its own. Two foods or two meals may have the same name.

The normalized form used to search is not in the file: a restore computes it again.

### Profile

| Field | Type | Content |
|---|---|---|
| `weightKg` | number or `null` | Weight in kg |
| `bodyFat` | number or `null` | Body fat, as a fraction: `0.2` for 20 % |
| `targetBodyFat` | number or `null` | Target body fat, as a fraction |
| `activity` | number or `null` | Activity factor |
| `themeMode` | text | `SYSTEM` (the theme of the phone), `LIGHT` or `DARK` |

The four body values are all `null` (not entered) or all numbers within the [input bounds](calculations.md#input-bounds), bounds included.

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

Each value is finite and not negative, within the limits of the [food form checks](calculations.md#food-form-checks) for its base, and `freeSugar` is not above `sugar`, with the tolerance written there. Unlike in the form, energy, protein, carbs and fat may be unknown: such a food is incomplete, and no meal may use it.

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

A file is judged whole before anything is written: one value that breaks a rule refuses all of it. A restore then replaces the profile, the foods and the saved meals in one transaction. Nothing of the former data is merged with the file, and a failure or an interruption leaves the former data as it was.

## What the app writes

- Every table as it is at one moment.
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
