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

- On each date of the change, the slot gets back what it held before, if it still holds what the change wrote.
- A removed slot comes back at the place it had.
- A slot or a day that the change created goes away if nothing else was done to it since.
- Targets are left as they are.
- An older change can still be undone after a newer one, without touching the newer.

## Order of the meals to choose

A saved meal comes higher the more slots hold a copy of it over the last 30 days, today included and later days not. Meals with the same number keep the order of the meal list.

## Breakdown of a nutrient

- The bar of a nutrient is cut into one part per slot. The whole bar is the larger of the total and the target. Total sugar has no target.
- An empty slot and an unknown value have a part of 0.

## Detail of a nutrient

- The same food eaten twice counts once. Two items are the same food when they come from the same food or, when neither has one, have the same normalised name. The name shown is that of the last one.
- At most 5 foods are listed, the largest first, then by name. One whose amount [displays](calculations.md#display-rounding) as 0 is left out.
- The number of unknown foods counts different foods, not items.
