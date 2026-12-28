---
id: UI-003
title: Four tabs and theme choice
sprint: 1
release: v0.1.0
order: 9
area: ui
status: todo
depends_on: [UI-002, DAT-001, QLT-002]
---

## Problem and scope

This ticket assembles the app: four tabs, three empty screens and a settings screen where the theme is chosen and remembered. No navigation library: there is no sub-screen yet, the tabs are a `HorizontalPager`.

Files: `app` (`LowCalcApp`, `BottomBar`, `MainViewModel`, `Tab`, `MainActivity`, tests), the screens of the four features, `SettingsViewModel` and its test, one `strings.xml` per module, `gradle/libs.versions.toml` (`core-splashscreen`), and `CONTRIBUTING.md` if reference images must be recorded from CI.

Interface: `enum class Tab { DAY, MEALS, FOODS, SETTINGS }`, `@Composable fun LowCalcApp(modifier: Modifier = Modifier)`, `MainViewModel.themeMode: StateFlow<ThemeMode?>` (`null` until the database answers), `SettingsUiState(val themeMode: ThemeMode)`.

## Dependencies

UI-002 for the components, DAT-001 for `ProfileRepository`, QLT-002 for the CI gate and the APK.

## Acceptance criteria

Tests are written first and fail.

- [ ] `LowCalcAppTest`: the app starts on Journée; tapping "Repas" then swiping left reaches Aliments; Back from Aliments returns to Journée, and Back again leaves; `StateRestorationTester` keeps the tab; at 200 % on 360 dp none of the 4 labels is truncated, nor any label of the theme choice.
- [ ] `SettingsViewModelTest`: choosing `DARK` writes it to a fake repository and the state reflects it.
- [ ] `MainActivityTest`: the splash screen stays while `themeMode` is `null`; on a light phone with `DARK` chosen, `isAppearanceLightStatusBars` is `false`, and conversely.
- [ ] Bottom bar: 64 dp plus the system inset, 4 equal columns with icon and label (Journée, Repas, Aliments, Réglages), active in `accent`, one 2 dp line that follows the pager, no pill, role `Tab`.
- [ ] Edge to edge, with `enableEdgeToEdge` called again when the theme changes.
- [ ] Splash screen with the latest stable `core-splashscreen` in the catalog, on the system theme background; no light flash before a stored dark theme applies.
- [ ] Journée, Repas and Aliments show a `ScreenHeader` and an `EmptyState` ("Le suivi de la journée arrive bientôt.", "Tes repas enregistrés seront ici.", "Tes aliments seront ici."). No fake figure, no button without effect.
- [ ] Réglages shows a "Thème" section with `IconChoice` Appareil, Clair, Sombre, then the app version.
- [ ] Screenshots of Journée and Réglages in light and dark are recorded and reviewed against `docs/design.md`.
- [ ] `sh scripts/check.sh` passes.
- [ ] CI renders the same screenshots as the workstation, shared components included, or the references are recorded from CI and `CONTRIBUTING.md` says so.
- [ ] On a phone with the pull request APK: tabs by swipe and tap, the 3 themes, the choice kept after closing and reopening, TalkBack on the bottom bar.

## Business invariants

- The chosen theme holds even when it differs from the phone's, and the status bar icons stay readable.
- Rotation or process death keeps the current tab.

## Definition of Done

`.github/DEFINITION_OF_DONE.md` applies.
