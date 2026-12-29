---
id: SCAN-003
title: Scan a product
sprint: 2
release: v0.2.0
order: 14
area: scan
depends_on: [SCAN-001, SCAN-002, FOOD-003]
---

## Problem and scope

Typing a packaged food is slow. This ticket adds the scan and what follows it.

Files: `feature/foods` (scan code, `strings_scan.xml`, the form screen, its manifest, `build.gradle.kts`, tests, screenshots), `app/.../navigation/FoodsNavigation.kt`, `app/src/test/.../InstalledPackageTest.kt`, `gradle/libs.versions.toml` (the library of ADR 0003), `docs/architecture.md`, `README.md` (privacy), `AGENTS.md` if ADR 0003 records that the scanner sends data, `CHANGELOG.md`.

The scanner is the one of ADR 0003. Formats: EAN-13, EAN-8, UPC-A, UPC-E. It is behind an interface answering a code, cancelled, not ready (module not downloaded yet) or unavailable (no Google Play services, or no camera).

Navigation, for MEAL-003, in `FoodsNavigation.kt`: route `SCAN_FOOD_ROUTE = "foods/scan"` runs the whole flow and, when it ends on a food, puts its id in the previous entry's `savedStateHandle` under `SCANNED_FOOD_ID_KEY = "scannedFoodId"`, then pops. Cancelling pops without a value.

## Flow

The new food form shows "Scanner le code-barres" first, above the name. Once a code is read:

| Case | Behaviour |
|---|---|
| A food has this barcode | It opens. No network |
| That food is archived | Sheet "« {nom} » est archivé", "Le restaurer ?", "Annuler" / "Restaurer" (`destructive = false`) |
| Unknown code | "Recherche du produit…" with "Annuler", which stops the request |
| Found | Form prefilled with name, base and values; nothing is saved before "Enregistrer"; no free sugar choice; saved with origin `OFF` |
| `NotFound` | Empty form with the code and "Ce produit n’est pas dans Open Food Facts. Remplis la fiche à la main." |
| `Offline` | the same, "Pas de réseau. Remplis la fiche à la main." |
| `TimedOut` | "Open Food Facts n’a pas répondu à temps. Remplis la fiche à la main." |
| `Unavailable` | "Open Food Facts est indisponible pour le moment. Remplis la fiche à la main." |
| `InvalidResponse` | "La réponse d’Open Food Facts est illisible. Remplis la fiche à la main." |
| Scanner not ready | "Le scanner n’est pas encore prêt. Connecte-toi à internet puis réessaie, ou remplis la fiche à la main." The download is requested |
| Scanner unavailable | "Le scanner n’est pas disponible sur ce téléphone. Remplis la fiche à la main." |

`Found` replaces the base and every nutrient field, unknown ones left empty, and clears the free sugar choice, so that no typed value stays under another base; a typed name is kept when the product has none. The other results change no typed value. On the form of an existing food, the button only attaches the scanned code to that food (same `BarcodeTaken` handling as FOOD-003), without lookup.

In the flow opened by `SCAN_FOOD_ROUTE`, a known complete food returns at once; a known incomplete one opens its form and returns after saving.

If ADR 0003 chose CameraX, the camera permission is asked at the first scan; refused, "Autorise l’appareil photo pour scanner, ou remplis la fiche à la main."

Left out: scanning from the food list.

## Dependencies

SCAN-001 for the decision, SCAN-002 for the lookup, FOOD-003 for the form.

## Acceptance criteria

`./gradlew :feature:foods:testDebugUnitTest` runs the tests, with a fake scanner and catalog.

- [ ] One test per row of the table; "Annuler" during the lookup cancels the coroutine.
- [ ] After values typed per piece, `Found` per 100 g leaves none of them and keeps the typed name if the product has none; a failed lookup changes no field.
- [ ] A known code makes no lookup; an archived one is restored only after "Restaurer".
- [ ] In every failure the form is usable and keeps the code, and saving it works.
- [ ] `InstalledPackageTest` lists exactly the permissions of ADR 0003, and only `MainActivity` is exported.
- [ ] `docs/architecture.md` and the README say what the scanner sends, as ADR 0003 records it.
- [ ] On a phone with the pull request APK: a product is scanned and saved; scanning it again opens it; in airplane mode a new code gives the offline message.

## Business invariants

- Nothing is saved without the user's confirmation.
- Free sugar is never deduced.
- Without scanner or network, foods can still be typed.

## Definition of Done

`.github/DEFINITION_OF_DONE.md` applies.
