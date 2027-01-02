---
title: Hydrogen and Liquid Hydrogen
navigation:
  title: Hydrogen and Liquid Hydrogen
  weight: 100
items:
  - "anvilcraft:hydrogen_bucket"
  - "anvilcraft_pigeon_plus:liquid_hydrogen_bucket"
---

# Hydrogen and Liquid Hydrogen

<item id="anvilcraft:hydrogen_bucket"/>
<item id="anvilcraft_pigeon_plus:liquid_hydrogen_bucket"/>

Liquid hydrogen is the fuel for hydrogen-oxygen nozzle exhaust. It is not separated out of compressed air; instead biogas is first reformed into hydrogen and then cryogenically liquefied.

## Steam Reforming

Put **1 bucket of liquefied biogas + 2 buckets of water** into a large cauldron, and make sure the 3×3 area below it has all of the following:

- a **running blender**: an air blender or an electric blender;
- a **heat source**: an electric heater, a burning heater, or a heating electric blender;
- a **block of magnet**, which acts as the reformer catalyst and is not consumed.

Then drop a giant anvil onto the cauldron. The methane and water reform at the stoichiometric ratio and yield **2048 mB of hydrogen**:

> CH₄ + 2 H₂O → CO₂↑ + 4 H₂

Carbon dioxide has no fluid form here, so it is vented as waste gas; the recipe therefore consumes only methane and water.

## Liquefaction

- 400 mB of hydrogen → 1 mB of liquid hydrogen.

All told, **1 bucket of liquefied biogas + 2 buckets of water** yields about **5 buckets of liquid hydrogen** (2048 ÷ 400).

See [Gases and Liquefaction](200_diffusion.md).

## Usage

Liquid hydrogen is used only by the nozzle: ignited together with liquid oxygen it forms hydrogen-oxygen exhaust, which accelerates up to about 160 b/t — the lowest of the three — but burns only 0.5 buckets of liquid oxygen per bucket of fuel, making it the most oxidizer-efficient choice for long runs. See [Exhaust and Fuel](204_propellants.md).
