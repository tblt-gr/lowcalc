---
id: UI-004
title: List, swipe row, undo and confirmation components
sprint: 2
release: v0.2.0
order: 2
area: ui
depends_on: []
---

## Problem and scope

The food and meal lists share a search bar, a plus button, rows that swipe, an undo message and a confirmation. Figures with decimals are also wrong today: `tabularFigures()` widens the comma too (`40 , 08 g`).

Files: `core/designsystem` (`component/`, `theme/`, `res/drawable/`, their tests and `src/test/screenshots/`), `docs/design.md`.

Interface:

```kotlin
@Composable fun SearchField(query: String, onQueryChange: (String) -> Unit, placeholder: String,
    clearLabel: String, modifier: Modifier = Modifier)
@Composable fun AddButton(contentDescription: String, onClick: () -> Unit, modifier: Modifier = Modifier)
data class RowAction(val label: String, @DrawableRes val icon: Int,
    val destructive: Boolean = false, val onAction: () -> Unit)
@Composable fun SwipeableRow(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null,
    startAction: RowAction? = null, // swipe right
    endAction: RowAction? = null, // swipe left
    content: @Composable () -> Unit)
suspend fun SnackbarHostState.showUndo(message: String, undoLabel: String): Boolean // true: undo tapped
@Composable fun UndoHost(state: SnackbarHostState, modifier: Modifier = Modifier)
@Composable fun ConfirmSheet(title: String, message: String, confirmLabel: String, dismissLabel: String,
    onConfirm: () -> Unit, onDismiss: () -> Unit, modifier: Modifier = Modifier)
fun formatFigure(value: Double?, decimals: Int = 0): String
fun tabularDigits(text: String): AnnotatedString // replaces TextStyle.tabularFigures()
```

Icons (Lucide, one stroke style), all those of the sprint: search, plus, minus, x, chevron left, pencil, archive, archive restore, scan barcode, drumstick, wheat, droplet, download, upload, file up, check.

## Behaviour

- `SwipeableRow`: the row follows the finger and shows the label and icon of the action behind it (the destructive colour for a destructive one). The action fires on release past a threshold, otherwise the row settles back. A side without action does not move.
- A horizontal drag that starts on a row is consumed by the row: a parent pager never changes page, even past the travel of the row, on a fling, or towards a side without action.
- Each action is also a TalkBack custom action of the row, with the same label.
- `showUndo` keeps the message 5 s, longer when the accessibility settings of the system ask for it. A second message replaces the first at once, and the first returns `false`.
- `ConfirmSheet` is a bottom sheet with two buttons side by side, stacked when a label does not fit; the confirm button has the destructive colour. Back and a tap outside dismiss.
- `formatFigure` writes an already rounded value in French (comma, thin grouping space), and "–" for null.
- `tabularDigits` gives tabular figures to digits only, never to `,` `.` or spaces.
- `SearchField` shows a clear button when it is not empty.

Left out: the screens, text fields and choices of the food form (FOOD-003).

## Dependencies

None.

## Acceptance criteria

Tests are written first and fail. `./gradlew :core:designsystem:testDebugUnitTest` runs them.

- [ ] A test puts rows in a `HorizontalPager` and drags them left and right, short, long and flung, with and without an action on that side: the page never changes. The same drag outside a row changes page.
- [ ] Below the threshold nothing fires; past it the action fires once.
- [ ] Both actions are exposed as custom actions and run from semantics.
- [ ] Two `showUndo` in a row: tapping undo answers `true` to the second only.
- [ ] `formatFigure(null)` is "–" and `formatFigure(0.0)` is "0".
- [ ] A screenshot shows "40,08 g" in a column of figures with a normal comma; the digits keep one width.
- [ ] Targets are at least 48 dp; at 200 % on 360 dp nothing is truncated; with system animations off, nothing slides on its own.
- [ ] Screenshots of the components, in light, dark and 200 % text, are reviewed against `docs/design.md`, which lists the new components.
- [ ] `sh scripts/check.sh` passes.

## Business invariants

- A swipe that starts on a row never changes tab.
- Components are stateless and take their visual values from the theme; their texts are parameters.

## Definition of Done

`.github/DEFINITION_OF_DONE.md` applies.
