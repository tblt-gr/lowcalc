# Days

A day is a copy of meals and targets, started from the meal schema. This document owns the rules of the days and of the schema; `core/domain` holds their models and contracts.

Not repeated here: the [invariants of the data](architecture.md#invariants) (what is copied, when a day is stored, which targets follow the goal, what one transaction is, which dates count) and the [calculation rules](calculations.md).

## New day

- A new day has the slots of the schema, in their order. From today on, each holds a copy of its default meal. On a past date every slot is empty.
- Any change to a day that is not stored first creates it, with the targets of the goal followed now.

## Slots

- A slot is known by its date and its name, so that an action means the same on a preview and on a stored day.
- A name is stored as a [stored name](calculations.md#names), is not blank, has at most 40 characters (UTF-16 units), and is unique in a day and in the schema. Names are compared [normalised](calculations.md#name-normalisation): "Dîner" and "  diner " are the same.
- A slot added to a day did not come from the schema. It goes last, and can be removed once empty. The other slots stay.

## Placing a meal

On each date, the slot of that name takes a copy of the meal, in place of what it held. Where there is no such slot, it is added.

## Composed meal

- A meal composed for a day follows the rules of a [saved meal](calculations.md#saved-meals), its name included, whether it is saved or not: a day never holds a meal without a name. A screen that lets the name blank gives a default one before it calls.
- It can be saved among the meals when each item still has a complete food with the same base. Otherwise it can still be eaten.

## Undo

A meal taken away, a slot removed and a meal placed can be undone.

- On each date of the change, the slot gets back what it held before, if the change is the last one still in force on that slot. What counts is the action, not the value: placing the same meal again, or editing it, is a newer change. A newer change that was itself undone no longer counts.
- A slot that the change created goes away on the same condition.
- Where the change is not the last one, undoing it does nothing and it stays in force: once the newer one is undone, it can be undone.
- A day stored only by changes that can be undone goes away once all of them are undone, in any order. A slot added, a meal edited, or the day opened as today keeps it.
- Undoing leaves the targets as they are, and an update of them does not count.
- Removing a slot does not move the others: undone, it is back at its place, before the slots added since.
- An older change can still be undone after a newer one on another slot, without touching the newer.

## Order of the meals to choose

A saved meal comes higher the more slots hold a copy of it over the last 30 days, today included and later days not. Meals with the same number keep the order of the meal list.

## Breakdown of a nutrient

- The bar of a nutrient is cut into one part per slot. The whole bar is the larger of the total and the target. Total sugar has no target.
- An empty slot and an unknown value have a part of 0.

## Detail of a nutrient

- The same food eaten twice counts once. Two items are the same food when they come from the same food or, when neither has one, have the same normalised name. The name shown is that of the last one.
- At most 5 foods are listed, the largest first, then by name. One whose amount [displays](calculations.md#display-rounding) as 0 is left out.
- The number of unknown foods counts different foods, not items. A food known in one meal and unknown in another is listed with what is known, and counted as unknown too.
