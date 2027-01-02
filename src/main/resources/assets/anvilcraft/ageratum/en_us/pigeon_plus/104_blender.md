---
title: Air Blender
navigation:
  title: Air Blender
  weight: 40
items:
  - "anvilcraft_pigeon_plus:blender"
  - "anvilcraft_pigeon_plus:mixed_biomass_bucket"
  - "anvilcraft_pigeon_plus:compressed_air_bucket"
---

# Air Blender

<block id="anvilcraft_pigeon_plus:blender"/>

The air blender handles biomass-related fluids and is the starting point of the biogas chain.

## Mixed Biomass

Crops and similar materials can be blended into mixed biomass. Mixed biomass then takes part in reactions inside a large cauldron to produce biogas — that needs a running blender plus a heat source within the 3×3 area below the cauldron. See [Biogas](201_biogas.md).

<item id="anvilcraft_pigeon_plus:mixed_biomass_bucket"/>

## Compressed Air

The air blender only runs while **compressed air** is being fed into its **input side**, and it consumes **20 mB of compressed air per tick** while running. It holds at most 1000 mB of compressed air internally, so keep pumping compressed air into the input to keep it going.

<item id="anvilcraft_pigeon_plus:compressed_air_bucket"/>

## Blender Heads

A blender only runs with a head installed. Without one it will not turn even with compressed air flowing in.

| Head | How to install | Effect |
|-------|-------------|----------|
| Iron head | Right-click with an **iron shovel** | Blends only, no heat |
| Blaze head | Right-click with a **blaze rod** | Also heats the block above |

- Removing: **sneak and right-click with an empty hand**; the head returns to your inventory, or drops at your feet if the inventory is full.
- Swapping: remove the old head first, then install the new one; the machine switches over automatically.

## Recipe

<recipe id="anvilcraft_pigeon_plus:blender"/>
