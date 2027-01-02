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

- The center tail flame can set wooden blocks on fire, and can heat heatable blocks until they glow white-hot.

## Power and Heating

When the exhaust passes through a valid structure it heats nearby blocks and produces charge. The structure works like a plasma jet: magnets and heatable blocks have to be placed offset from one another.

<structure id="../structures/nozzle_plasma.nbt"/>

Notably, the plasma jet a nozzle produces has no directional requirement. Firing up, down, west or east — every direction has usable faces.

Worth knowing: the exhaust can reach roughly 15 blocks, but only the first 12 blocks can actually be used for the ion jet.

The nozzle exhaust can therefore produce at most about (6×12)×(512+256) = 55296 kW of power in theory.

## Recipe

<recipe id="anvilcraft_pigeon_plus:item_inject/nozzle"/>
