---
title: Gases and Liquefaction
navigation:
  title: Gases and Liquefaction
  weight: 80
items:
  - "anvilcraft_pigeon_plus:gaseous_biogas_bucket"
  - "anvilcraft_pigeon_plus:compressed_air_bucket"
---

# Gases and Pipes

<item id="anvilcraft_pigeon_plus:gaseous_biogas_bucket"/>
<item id="anvilcraft_pigeon_plus:compressed_air_bucket"/>

Biogas and compressed air are both gases. Unlike liquids, a gas does not flow down pipes under gravity; it spreads through the whole network driven by **pressure differences**.

## Pressure Diffusion

Within one network, every gas container balances its pressure automatically:

- Pressure is the amount of gas in a container divided by its total capacity.
- A container at higher pressure pushes gas toward one at lower pressure until the two are level.
- Diffusion speed is capped, and directional constraints such as control valves and check valves apply to gases too.
- Liquids flow by height difference, but gases ignore gravity, so vertical and horizontal pipes behave identically.

## Pumps and Pressure

A pump's headlift also takes part in gas diffusion. The higher the headlift, the more easily gas is pushed into a tank; drawing compressed air through an air intake depends on the pump's thrust in particular. As with liquids, pumps can be chained in series to increase the thrust applied to gas.

## Extracting Compressed Air

Compressed air can only be drawn by **an air intake whose intake face opens onto air**, and the intake's pump port side must be connected to a network with a working pump. Air entering the pump spreads through the fluid network and ends up stored in tanks and other containers.

## Liquefaction

When a large tank is **already full of gas** and the pump keeps pushing more in, the gas beyond capacity converts into liquid at the compression ratio:

| Input | Output | Compression ratio |
|------|------|-------|
| Biogas | Liquefied biogas | 512:1 |
| Compressed air | Liquid oxygen | 415:1 |
| Hydrogen | Liquid hydrogen | 400:1 |

Liquefaction therefore needs "a full tank plus continuous pressure"; both ordinary pumps and piston pumps can do it.
