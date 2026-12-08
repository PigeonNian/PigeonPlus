---
title: Exhaust and Fuel
navigation:
  title: Exhaust and Fuel
  weight: 120
items:
  - "anvilcraft_pigeon_plus:nozzle"
  - "anvilcraft_pigeon_plus:liquid_oxygen_bucket"
  - "anvilcraft_pigeon_plus:liquid_hydrogen_bucket"
  - "anvilcraft_pigeon_plus:liquefied_biogas_bucket"
---

# Exhaust and Fuel

<item id="anvilcraft_pigeon_plus:nozzle"/>
<item id="anvilcraft_pigeon_plus:liquid_oxygen_bucket"/>
<item id="anvilcraft_pigeon_plus:liquid_hydrogen_bucket"/>
<item id="anvilcraft_pigeon_plus:liquefied_biogas_bucket"/>

## Oxidizer: Liquid Oxygen

Liquid oxygen is the oxidizer all three exhaust types share. It is not a fuel itself.

- **Compressed air**: pressurize it into a large tank to liquefy it (see [Gases and Pipes](200_diffusion.md)).
- Every **415 mB** of compressed air yields **1 mB** of liquid oxygen.
- **Oxygen**: liquefy oxygen directly, **100 mB** to **1 mB** of liquid oxygen.

Liquid oxygen sits at about 90 K. Poured into the world it evaporates within 1–4 seconds, so move it in tanks, pipes or buckets instead of leaving it on the ground.

## The Three Exhaust Types

| Exhaust | Fuel | Oxidizer | Oxygen per bucket of fuel | Acceleration over 30 s | Flame |
| --- | --- | --- | --- | --- | --- |
| Kerosene exhaust | Crude oil (`#c:oil`) | Liquid oxygen | 2 buckets | about 320 b/t | Orange-yellow turning bright white |
| Methane exhaust | Liquefied biogas | Liquid oxygen | 1.5 buckets | about 192 b/t | Pale blue outer flame |
| Hydrogen-oxygen exhaust | Liquid hydrogen | Liquid oxygen | 0.5 buckets | about 160 b/t | Nearly colourless warm white |

- **Acceleration limit** is the speed a single nozzle accumulates over 30 seconds of continuous firing while a stasis beacon holds a falling anvil in place.
- When all three fuels are present, they are drawn in the order **methane → hydrogen-oxygen → kerosene**.

### Kerosene Exhaust

Triggered when crude oil and liquid oxygen are both present and get ignited. Highest acceleration limit, with a bright white-orange flame; the choice when thrust is what matters.

### Methane Exhaust

Triggered when liquefied biogas and liquid oxygen are both present and get ignited. Middle acceleration limit, with a sky-blue outer flame; a good fit for a base that already runs a biogas line.

### Hydrogen-Oxygen Exhaust

Liquid hydrogen is made from biogas by steam reforming (see [Hydrogen and Liquid Hydrogen](202_hydrogen.md)).

Triggered when liquid hydrogen and liquid oxygen are both present and get ignited. Lowest acceleration limit, but the flame is nearly colourless and the cleanest visually.

## Ignition

1. Put the fuel and the liquid oxygen into the large cauldron.
2. Ignite the large cauldron by any means.
3. Install the [nozzle](100_nozzle.md) on the side of the cauldron; its facing sets the exhaust direction.
4. A redstone signal on the nozzle shuts the exhaust off immediately.

## Consumption

- While running, the nozzle consumes **1 bucket (1000 mB)** of fuel every **second**.
- Liquid oxygen is drawn at the ideal mixture ratio at the same moment: 2 B for kerosene, 1.5 B for methane, 0.5 B for hydrogen-oxygen. A partial bucket of fuel is matched proportionally.
