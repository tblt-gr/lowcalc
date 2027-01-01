# Food import

A list of foods kept elsewhere, in a spreadsheet for instance, is brought into the app as a CSV file, from "Réglages", "Données", "Importer des aliments". The app shows what it would add, and writes nothing before you confirm. An import only adds foods: it changes none.

## Prepare the file

1. Put one food per line, and the [column names](#columns) in the first line.
2. End with a column that is always filled, such as `base`: where the last cells are empty, Excel leaves out the separators of some rows, which are then rejected for their number of cells.
3. Format the barcode column as text **before** you type or paste the codes. As a number, a code loses its leading zeros, or becomes something like `3,01E+12`.
4. Save the sheet as CSV in UTF-8. In Excel, that format is "CSV UTF-8": the plain "CSV" is not UTF-8. In LibreOffice, choose the character set "Unicode (UTF-8)" when saving.

## Columns

| Column | Content |
|---|---|
| `nom` | The name of the food. Required |
| `energie_kcal` | Energy, in kcal |
| `proteines_g` | Protein, in grams |
| `glucides_g` | Carbs, in grams |
| `lipides_g` | Fat, in grams |
| `fibres_g` | Fibre, in grams |
| `sel_g` | Salt, in grams |
| `sucre_g` | Total sugar, in grams |
| `sucre_libre_g` | Free sugar, in grams, no more than `sucre_g` |
| `code_barres` | 8 to 14 digits |
| `base` | What the values are given for: `100g`, `100ml` or `piece` (or `pièce`). Required, on every line |

- The app takes the columns in any order. Keep one that is always filled for the last. Capitals and spaces around a name do not matter, accents do: `énergie_kcal` is not recognised.
- Only `nom` and `base` must be there. A column that is absent is unknown for every food.
- Any other column name, or a column given twice, refuses the whole file. Remove the columns of your own before you save.
- A column with no name must be empty.

## Cells

- **An empty cell is unknown, not zero.** Write `0` when there is none.
- A number takes a comma or a point for the decimals, and may have a space between thousands: `1 234,5`. A comma or a point is always the decimal mark: `1,234` is a little more than 1, not 1234. Anything else rejects the line: a unit, a sign, `-`, `<0,5`, `#N/A`. Spreadsheets often show a zero as `-`: format the cells as plain numbers.
- The limits are those of the [food form](calculations.md#food-form-checks), and the names follow the [rule of names](calculations.md#names).
- A barcode is read as it is written. One that a spreadsheet turned into `3,01E+12` rejects the line, as its last digits are lost. One that lost its leading zeros is rejected when fewer than 8 digits remain; with 8 digits or more the app cannot see it, and keeps the shorter code.

## The file

- UTF-8, with or without a byte order mark. UTF-16, Windows-1252 and spreadsheet files such as `.xlsx` are not read.
- The separator is `;` or `,`, as the first line uses it. A line `sep=;` above the column names is allowed.
- Prefer `;` when the decimals have a comma. With `,` as the separator, such a number must be between quotes, as spreadsheets write it. Without them, its two halves are read as two columns, which the app does not always see.
- With `;`, extra separators at the end of a line change nothing. With `,`, a line with more cells than the first one is rejected, even if they are empty: it is how a comma without quotes shows.
- A cell between quotes may hold separators and line breaks, with `""` for a quote. Nothing, not even a space, may stand between a quote and its separator.
- Lines end with LF, CRLF or CR. A line that is empty, or holds separators only, is ignored.
- At most 5 MB and 5,000 lines of food.

## What happens to each line

Lines are numbered as a text editor numbers them. A cell with a line break takes more than one, so the number can then differ from the row of the spreadsheet.

| Line | What happens |
|---|---|
| New food | Imported |
| Duplicate: the [same name](calculations.md#name-normalisation) as a food of the app, archived or not, or as an earlier line | Skipped, unless you choose to import the duplicates too |
| Rejected | Not imported. The app gives its number and the reason |
| Empty | Ignored |

A line is rejected when it does not have one cell per column, when a name, a base, a number or a barcode cannot be taken, or when its barcode is already that of a food of the app, archived or not, or of an earlier line. Choosing to import the duplicates does not change that.

A food without energy, protein, carbs or fat is imported and marked "À compléter": it cannot be used in a meal until you complete it. A food whose energy does not match its protein, carbs and fat is pointed out, and imported as it is.

The import is all or nothing: if it fails, no food is added. Importing the same file again adds nothing, unless you then choose to import the duplicates: the foods without a barcode come a second time.

## Example

Made-up foods, as a text editor shows the file. The last one has its values to be completed.

```csv
nom;energie_kcal;proteines_g;glucides_g;lipides_g;fibres_g;sel_g;sucre_g;sucre_libre_g;code_barres;base
Flocons d'avoine inventés;372;13,5;58,7;7;10;0,02;1,1;0;0200000000011;100g
Compote imaginaire;68;0,4;15,5;0,2;1,8;0;12;0;;100g
"Boisson ""maison""; citron";19;0;4,6;0;;;4,5;4,5;;100ml
Cookie fictif;230;3;28;11,5;;0,3;14;;;pièce
Soupe à compléter;;;;;;;;;;100ml
```
