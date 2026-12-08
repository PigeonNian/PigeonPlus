---
title: Stasis Beacon
navigation:
  title: Stasis Beacon
  weight: 10
items:
  - "anvilcraft_pigeon_plus:stasis_beacon"
---

# Stasis Beacon

<block id="anvilcraft_pigeon_plus:stasis_beacon"/>

The stasis beacon is a corrupted beacon variant. It has no UI: once active it casts a blue beam and applies time freeze to entities inside it.

## Base

The stasis beacon only accepts blocks of frost metal as its base. Like the corrupted beacon, its beam is narrowed where it is obstructed.

## Time Freeze

- It can only freeze one non-player entity at a time.
- Both mobs and falling blocks can be frozen.
- Freezing lasts at most 30 seconds.
- It ends early after 5 hearts of accumulated damage.

While frozen, damage and momentum are recorded. The recorded effects are resolved all at once when the beam disappears, when the limit is reached, or when a forced-release condition is met.

## Working with the Nozzle

Once a falling anvil is locked by the stasis beacon, the momentum the nozzle's center jet provides keeps accumulating. When stasis is released the anvil flies off carrying that accumulated speed.

## Recipe

<recipe id="anvilcraft_pigeon_plus:stasis_beacon"/>
