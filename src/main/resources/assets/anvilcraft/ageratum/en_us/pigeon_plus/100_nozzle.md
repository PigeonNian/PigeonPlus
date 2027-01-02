---
title: Nozzle
navigation:
  title: Nozzle
  icon: "anvilcraft_pigeon_plus:nozzle"
  weight: 0
items:
  - "anvilcraft_pigeon_plus:nozzle"
---

# Nozzle

<item id="anvilcraft_pigeon_plus:nozzle"/>

The nozzle turns the mixed-combustion event triggered inside a large cauldron into nozzle exhaust. It has to be installed on the matching face of the large cauldron; its facing sets the exhaust direction.

## Ignition

The nozzle does not burn ordinary fuel itself. Instead it checks whether the large cauldron is currently running a mixed-combustion reaction.

- Crude oil plus liquid oxygen, both present and ignited, produces kerosene exhaust.
- Liquefied biogas plus liquid oxygen, both present and ignited, produces methane exhaust.
- Liquid oxygen plus liquid hydrogen, both present and ignited, produces hydrogen-oxygen exhaust.
- A redstone signal on the nozzle or any of its sub-blocks shuts the exhaust off.

## Center Jet

The center exhaust keeps pushing entities. Combined with a stasis beacon locking a falling anvil, the momentum accumulates during the time freeze and is released all at once when stasis ends.

| Exhaust | Speed |
|------|-------|
| Kerosene exhaust | 320 b/t |
| Methane exhaust | 192 b/t |
| Hydrogen-oxygen exhaust | 160 b/t |

The flame can ignite wood. A block on the centerline stops the flame. The impact face and walls at that distance still receive heat. Blocks beyond the obstruction stay out of reach.

## Exhaust Heat

The flame supplies heat only. Magnets cannot deflect it or generate charge. Use heat collectors to draw power from hot tungsten blocks. The same layout works in all six directions.

Count the first block beyond the nozzle as layer 1. Build a 22-block-long square tube around a clear 3×3 channel. Each layer has 16 tungsten blocks in a 5×5 inner ring and 24 in a 7×7 outer ring. Individual blocks also heat up without a complete ring.

| Layers | Inner ring | Outer ring | Power per layer |
|---|---|---|---|
| 1 to 7 | Incandescent | Glowing | 5,632 kW |
| 8 to 17 | Glowing | Red-hot | 1,408 kW |
| 18 to 22 | Red-hot | Heated | 352 kW |

The 880 wall blocks supply 55,264 kW. A tungsten block at the center of layer 22 turns red-hot on impact and adds another 16 kW.

## Heat Collector Layout

<structure id="../structures/nozzle_heating.nbt"/>

Measure from the center (0, 0) of each layer. For an upward nozzle, the two coordinates count blocks east and south. Negative values point west and north.

- On each of layers 3, 8, 13 and 18, place collectors at (4, -1), (1, 4), (-4, 1) and (-1, -4).
- On layer 23, just past the end of the tube, place collectors at (-2, -2), (-2, 3), (3, -2) and (3, 3).

Each collector covers a 5×5×5 area. These 20 standard heat collectors cover all 881 tungsten blocks without overlap, delivering **55,280 kW** under continuous thrust.

## Recipe

<recipe id="anvilcraft_pigeon_plus:item_inject/nozzle"/>
