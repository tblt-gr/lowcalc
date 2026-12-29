---
id: UI-002
title: Shared components and screenshot tests
sprint: 1
release: v0.1.0
order: 7
area: ui
depends_on: [UI-001]
---

## Problem and scope

The screens of sprint 1 need common building blocks and a way to catch visual regressions. Only the components shown in this sprint are built.

Files: `core/designsystem` (`component/`, its tests and `src/test/screenshots/`), `build-logic` (Roborazzi), `docs/design.md`, and `CONTRIBUTING.md` if reference images must be recorded from CI.

Interface:

```kotlin
@Composable fun ScreenHeader(title: String, modifier: Modifier = Modifier, action: @Composable () -> Unit = {})
@Composable fun SurfaceCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit)
@Composable fun SectionLabel(text: String, modifier: Modifier = Modifier)
@Composable fun EmptyState(title: String, message: String, modifier: Modifier = Modifier)
data class IconOption<T>(val value: T, @DrawableRes val icon: Int, val label: String)
@Composable fun <T> IconChoice(options: List<IconOption<T>>, selected: T, onSelect: (T) -> Unit, modifier: Modifier = Modifier)
```

## Dependencies

UI-001.

## Acceptance criteria

- [ ] `IconChoiceTest` (Robolectric, SDK 37) was written first and failed. It shows that tapping "Clair" calls `onSelect` once, the chosen option is `selected` with the `RadioButton` role, and each option is at least 48 dp high.
- [ ] The selected option of `IconChoice` uses `accent` with no line, fill or border; the others use `textSecondary`.
- [ ] `SurfaceCard` has a `surface` fill, the surface radius, a 1 dp hairline and no shadow.
- [ ] `ComponentScreenshotTest` renders all components on a 360 dp board in light, dark, and light with 200 % text, and fails when any pixel differs.
- [ ] `verifyRoborazziDebug` is part of `check`; `recordRoborazziDebug` records.
- [ ] Changing `accent` by one shade makes `./gradlew :core:designsystem:verifyRoborazziDebug` fail; reverting makes it pass.
- [ ] The images were reviewed against `docs/design.md`; no text is cut at 200 %.
- [ ] CI renders the same images, or the references are recorded from CI and `CONTRIBUTING.md` says so.
- [ ] `sh scripts/check.sh` passes.

## Business invariants

- Components are stateless and take their visual values from the theme.
- Display choices are marked by colour only and remain announced by TalkBack.

## Definition of Done

`.github/DEFINITION_OF_DONE.md` applies.
