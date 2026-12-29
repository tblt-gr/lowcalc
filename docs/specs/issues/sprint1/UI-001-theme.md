---
id: UI-001
title: Theme, typeface, icons and app icon
sprint: 1
release: v0.1.0
order: 5
area: ui
depends_on: [QLT-002]
---

## Problem and scope

Screens need one source for every visual value. This ticket creates the theme, embeds the typeface and icons, and replaces the default app icon.

Files: `core/designsystem` (theme, font, drawables, licences, `ContrastTest`), the launcher icon in `app/src/main/res/`, `docs/design.md`, `CHANGELOG.md`.

The logo is 108 × 108: the dark and light versions are in `.github/assets/`, the monochrome source is provided by the maintainer.

Interface:

```kotlin
@Composable fun LowCalcTheme(darkTheme: Boolean, content: @Composable () -> Unit)
// LowCalcTheme.colors / .typography / .spacing / .shapes / .motion
// LowCalcColors(background, surface, textPrimary, textSecondary, textMuted, hairline,
//     track, accent, onAccent, surplus, destructive, meals: List<Color>)
// instances DarkColors and LightColors
```

Colours:

| Role | Dark | Light |
|---|---|---|
| `background` / `surface` | `#151616` / `#1f2120` | `#f1f1ef` / `#ffffff` |
| `textPrimary` / `textSecondary` / `textMuted` | `#edece8` / `#a9aaa6` / `#8e908c` | `#1c1d1c` / `#5a5d59` / `#686b66` |
| `hairline` | `#edece8` at 9 % | `#1c1d1c` at 10 % |
| `track` | `#343736` | `#e3e4e0` |
| `accent` / `onAccent` | `#93c4a5` / `#0f1c14` | `#2a6447` / `#ffffff` |
| `surplus` | `#b98270` | `#c08a78` |
| `destructive` | `#e58a72` | `#b23f2c` |
| `meals` (4) | `#93c4a5` `#558a6a` `#345442` `#c4c9c4` | `#1f4b35` `#6aa283` `#bfdccb` `#8a918c` |

## Dependencies

QLT-002, for the checks and the CI gate.

## Acceptance criteria

- [ ] `ContrastTest` was written first and failed; `./gradlew :core:designsystem:testDebugUnitTest` now passes: in both themes `textPrimary`, `textSecondary`, `textMuted`, `accent` and `destructive` reach 4.5:1 on `background` and `surface`, `onAccent` reaches 4.5:1 on `accent`, and `meals` has 4 entries.
- [ ] Colours match the table above.
- [ ] Variable Schibsted Grotesk, weights 400, 500, 600: `figure` 30/600, `title` 18/600, `body` 15/500, `bodyRegular` 15/400, `label` 13/400, `caption` 11/400. Text keeps the natural widths of the font; figures in columns take the tabular variant, `tabularFigures()`.
- [ ] Spacing 4, 8, 12, 16, 20, 24, 32. Radii: `surface` 8, `control` 6, `sheet` 10, `bar` 1. Sizes: `touchTarget` 48, `headerHeight` 60, `rowMinHeight` 60, `navHeight` 64, `icon` 20, `iconSmall` 16, `indicator` 2 (all in dp).
- [ ] Motion: 160, 200 and 240 ms with `cubic-bezier(.2, .8, .2, 1)`, zero when system animations are off.
- [ ] `LowCalcTheme` also provides a `MaterialTheme` derived from these colours, without dynamic colour.
- [ ] The typeface comes from the Google Fonts repository with its OFL licence in `core/designsystem/src/main/assets/licenses/`.
- [ ] Lucide icons `calendar-days`, `utensils`, `apple`, `sliders-horizontal`, `monitor-smartphone`, `sun`, `moon` are vector drawables with a 1.6 stroke and round caps, with the Lucide licence.
- [ ] Adaptive app icon: background `#151616`, dark logo without its background as foreground, monochrome layer for themed icons. Nothing is cut by the round or rounded-square masks. The default icon is removed.
- [ ] `docs/design.md` links to the theme code.
- [ ] `sh scripts/check.sh` passes.

## Business invariants

- Colours, dimensions and fonts exist only in the theme.
- Text contrast is at least 4.5:1 in both themes.

## Definition of Done

`.github/DEFINITION_OF_DONE.md` applies.
