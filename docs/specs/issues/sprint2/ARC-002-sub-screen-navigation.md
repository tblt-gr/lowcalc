---
id: ARC-002
title: Navigation to sub-screens
sprint: 2
release: v0.2.0
order: 7
area: architecture
depends_on: []
---

## Problem and scope

The food form, the composer, the scan and the archives are screens above the tabs. The app only has a pager. This ticket adds `androidx.navigation:navigation-compose` (latest stable) with one navigation file per feature, so that later tickets do not edit the same files.

Files: `app` (`LowCalcApp`, `navigation/`, tests), `app/build.gradle.kts`, `gradle/libs.versions.toml`, `docs/architecture.md`.

Interface, in `app`, package `io.github.tbltgr.lowcalc.navigation`, one file for each of Day, Meals, Foods and Settings:

```kotlin
// FoodsNavigation.kt
@Composable fun FoodsTab(navController: NavHostController)
fun NavGraphBuilder.foodsGraph(navController: NavHostController)
// SettingsNavigation.kt
@Composable fun SettingsTab(navController: NavHostController, versionName: String)
```

`TabPage` takes one `@Composable () -> Unit` slot per tab, each defaulting to that tab's function, so that app tests replace any page and later tickets leave `LowCalcApp` alone.

The four tabs are the start destination (route `tabs`, the existing pager and bottom bar). Sub-screens are other destinations, with string routes prefixed by their tab (`foods/...`), drawn without the bottom bar. Features stay free of the navigation library: they take lambdas, and `app` wires them.

Left out: any sub-screen; the graphs are empty.

## Dependencies

None.

## Acceptance criteria

`./gradlew :app:testDebugUnitTest` runs the tests.

- [ ] With a destination added by the test: opening it hides the bottom bar, a horizontal swipe changes no tab, and Back returns to the tab left, at the same page.
- [ ] Recreation on a sub-screen restores it and the tab behind it.
- [ ] Back on a tab other than Journée still returns to Journée, then leaves.
- [ ] Opening the same destination twice in a row stacks it once.
- [ ] Transitions use the durations of the theme and are instant when system animations are off; predictive back works.
- [ ] Features have no dependency on the navigation library, and `scripts/checks/module-boundaries.sh` passes.
- [ ] The existing app tests pass, unchanged in what they assert.
- [ ] `docs/architecture.md` names the library and where the routes are.

## Business invariants

- Only tabs change tab by swiping.

## Definition of Done

`.github/DEFINITION_OF_DONE.md` applies.
