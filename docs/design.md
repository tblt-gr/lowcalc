# Design

Rules only. Values (colours, type scale, spacing, radii, sizes, durations) live in the [theme code](../core/designsystem/src/main/kotlin/io/github/tbltgr/lowcalc/core/designsystem/theme). Screens read them through `LowCalcTheme`.

## Direction

A calm, precise kitchen. It must not look generated: no decorative gradient, coloured shadow, glow, strongly rounded shape, round pill for a control (switches excepted), colour everywhere, or emoji.

## Visual rules

- Light, dark and system themes. No dynamic colour.
- Spacing follows a 4 dp grid. Corners are barely rounded. Surfaces are separated by fill and hairlines, not shadows.
- One embedded typeface, Schibsted Grotesk, in three weights. Figures in columns use tabular numbers.
- Lucide icons with a single stroke style. Drumstick: protein. Wheat ear: carbs. Drop: fat.
- The accent colour is for the active state, the main button, progress bars and meal shades. Not for figures.
- **Active state**: accent colour and an underline for tabs and selected items. Accent colour only, with no line, fill or border, for display choices (theme, recap or breakdown); their selected state is exposed to TalkBack.
- A bar over its limit stops at the target and continues in the surplus colour. For a minimum or a reference it stops at full width. A shortfall is read from the incomplete bar and the target shown.
- No warning messages in the day view.
- Animations are short and tied to an action.

## Navigation and gestures

- Bottom bar: Journée, Repas, Aliments, Réglages, with room left for a statistics tab. The app opens on Journée at today's date.
- A horizontal swipe changes tab, except when it starts on a meal or food row, where it triggers the row action, or on the goal tabs, which scroll. Sub-screens do not change tab by swiping.

| Row | Tap | Swipe left | Swipe right |
|---|---|---|---|
| Meal of the day | expand | remove, with "Annuler" for 5 s | replace |
| Saved meal, food | edit | archive, after confirmation, then "Annuler" | edit |
| Ingredient in the composer | | remove | |

## Components

Shared building blocks live in [core/designsystem/component](../core/designsystem/src/main/kotlin/io/github/tbltgr/lowcalc/core/designsystem/component). Screens use them rather than draw their own.

- Heights are minimums: text wraps and the component grows, nothing is truncated.
- A screen title and a section name are headings for TalkBack.
- A section name carries only the gap to what it names; the screen sets the space between sections.
- A display choice is a row of equal options, icon above label, each tappable over its whole share of the width. The options stack when a word would not fit its share.

## States and accessibility

- Every screen handles loading, empty, error and unknown. An empty screen says what to do, for example "Ajoute ton premier aliment".
- Every gesture has a button equivalent and a TalkBack action.
- Touch targets: 48 dp aimed, 44 dp minimum.
- Text contrast at least 4.5:1.
- Text scales to 200 % without losing information.
- Animations are reduced or removed when the system asks.

## Text

The interface is in French and all text lives in string resources. Short, direct, informal ("tu").
