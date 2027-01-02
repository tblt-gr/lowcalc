# Design

Rules only. Values (colours, type scale, spacing, radii, sizes, durations) live in the [theme code](../core/designsystem/src/main/kotlin/io/github/tbltgr/lowcalc/core/designsystem/theme). Screens read them through `LowCalcTheme`.

## Direction

A calm, precise kitchen. It must not look generated: no decorative gradient, coloured shadow, glow, strongly rounded shape, round pill for a control (switches excepted), colour everywhere, or emoji.

## Visual rules

- Light, dark and system themes. No dynamic colour.
- Spacing follows a 4 dp grid. Corners are barely rounded. Surfaces are separated by fill and hairlines, not shadows.
- One embedded typeface, Schibsted Grotesk, in three weights. Figures in columns use tabular numbers.
- Lucide icons with a single stroke style. Flame: energy. Drop: fat. Wheat ear: carbs. Candy: sugar and free sugar. Leaf: fibre. Drumstick: protein. Salt shaker, drawn on the same grid since Lucide has none: salt.
- The accent colour is for the active state, the main button, progress bars and meal shades. Not for figures.
- **Active state**: accent colour and an underline for tabs and selected items. Accent colour only, with no line, fill or border, for display choices (theme, recap or breakdown); their selected state is exposed to TalkBack.
- A bar over its limit stops at the target and continues in the surplus colour. For a minimum or a reference it stops at full width. A shortfall is read from the incomplete bar and the target shown.
- No warning messages in the day view.
- Animations are short and tied to an action.

## Navigation and gestures

- Bottom bar: Journée, Repas, Aliments, Réglages, with room left for a statistics tab. The app opens on Journée at today's date.
- While a keyboard is up, the bottom bar waits under it and the screen ends above it.
- A form left with changes, by its cross or by Back, asks before it drops them. Left unchanged, it asks nothing.
- What comes over a screen without changing screen, as the camera of a food or the picker of a meal, takes no touch for the time of a double tap, and nor does what it uncovers.
- A horizontal swipe changes tab, except when it starts on a meal or food row, where it triggers the row action, or on the goal tabs, which scroll. Sub-screens do not change tab by swiping.

| Row | Tap | Swipe left | Swipe right |
|---|---|---|---|
| Meal of the day | expand | remove, with "Annuler" for 5 s | replace |
| Saved meal, food | edit | archive, after confirmation, then "Annuler" | edit |
| Ingredient in the composer | show or hide its values | remove | |

## Components

Shared building blocks live in [core/designsystem/component](../core/designsystem/src/main/kotlin/io/github/tbltgr/lowcalc/core/designsystem/component). Screens use them rather than draw their own.

- Heights are minimums: text wraps and the component grows, nothing is truncated.
- A screen title and a section name are headings for TalkBack.
- A section name carries only the gap to what it names; the screen sets the space between sections.
- A display choice is a row of equal options, icon above label, each tappable over its whole share of the width. The options stack when a word would not fit its share.
- The search field shows a clear button while it holds text. The add button is a plus in the accent colour; it ends at the margin of the content, with room above what follows it.
- An ingredient of the composer is its name and energy, then one line: the steps down, its quantity in a field without a visible label, the steps up, each written as a sign and a figure. When the quantity does not fit between them, it takes the line and the steps go under it. Its error is under all of it.
- The composer keeps the buttons that add a food, side by side with an icon each, above its main button.
- A figure field is a label, with an icon for a nutrient, then a box that holds the number and its unit. Empty, it says what an empty value means ("inconnu") in the muted colour. It is typed on the decimal keyboard. A field for words grows with its text.
- A text choice is a row of options under a label, stacked when a word would not fit its share. The chosen one is in the accent colour and underlined; none may be chosen. An option that cannot be chosen is in the muted colour, and a choice with nothing left to choose keeps its outline but loses its fill. Where a choice may stay empty, a tap on the chosen option clears it, and TalkBack has the action "Effacer le choix" for it.
- The error of a field or a choice is under it, in the destructive colour, as is the outline. TalkBack reads it with the name of the field.
- The field that has the focus stays in view, error included, as the keyboard rises and as what is above it changes. The keyboard's "Suivant", and Enter, go to the next field; Tab and Shift with Tab move without writing.
- A button of a form takes its whole width: accent colour for the main one, neutral for another action, destructive colour on an outline for one that takes away. A cross closes a screen that is not gone back from, and clears a field.
- A screen with a header and a main button keeps both in place, as the composer does its add buttons, unless it is too short for them: they then scroll with its content.
- A swipeable row follows the finger and uncovers the icon and label of the action of that side: in the destructive colour if the action is destructive, neutral otherwise. The action fires on release once its label is fully uncovered, and no sooner than a set distance; otherwise the row settles back. A side without action does not move. A horizontal drag that starts on a row stays with it until the finger lifts, even if the finger stops or turns up or down: the screen around it neither moves nor scrolls. While that screen is still moving, the row does not get the drag, and the tabs settle where they were going.
- In a list, "Annuler" brings the restored row into view if it is not, and an icon beside a figure grows with the text.
- The undo message inverts the colours of the theme, appears and goes without moving, and stays 5 s, or longer when the accessibility settings ask for it. A new message replaces the one shown. A screen that comes back, after a rotation or a change of tab, shows the message again, but not more than 10 s after the action or the failed undo, or after the accessibility timeout when that is longer. A failed undo brings the message back, unless a newer one is there. A restored backup drops the message: the row it names may now be another. A touch on the message does not reach what it covers.
- A confirmation is a bottom sheet with two buttons side by side, stacked when a label does not fit. The confirm button has the destructive colour, or the accent colour when nothing is lost. Back and a tap outside dismiss it.
- Nutrients follow the order of a French nutrition label: energy, fat, carbs, total sugar, free sugar, fibre, protein, salt. Screens omit those they do not show.
- A figure is written with a comma and a narrow space between thousands; an unknown one is "–". Tabular figures apply to digits only.

## States and accessibility

- Every screen handles loading, empty, error and unknown. An empty screen says what to do, for example "Ajoute ton premier aliment".
- Every gesture has a button equivalent and a TalkBack action.
- Touch targets: 48 dp aimed, 44 dp minimum.
- Text contrast at least 4.5:1.
- Text scales to 200 % without losing information.
- Animations are reduced or removed when the system asks.

## Text

The interface is in French and all text lives in string resources. Short, direct, informal ("tu").
