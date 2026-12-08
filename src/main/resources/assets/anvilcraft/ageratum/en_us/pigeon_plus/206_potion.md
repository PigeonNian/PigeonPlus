---
title: Potions and Brewing
navigation:
  title: Potions and Brewing
  weight: 140
items:
  - "anvilcraft_pigeon_plus:splash_bottle"
  - "anvilcraft_pigeon_plus:lingering_bottle"
---

# Potions and Brewing

<item id="anvilcraft_pigeon_plus:splash_bottle"/>
<item id="anvilcraft_pigeon_plus:lingering_bottle"/>

In this mod a potion is a fluid: it can be poured into tanks and hooked up to pipes.

One bottle of potion is **250 mB**.

## Brewing

### Fish Tank

- A running blender fitted with a blaze head must sit **below** the fish tank.
- Throw the ingredient into the fish tank and strike it with an anvil.
- One brew converts the **whole tank** of potion and consumes only 1 ingredient.

### Large Cauldron

- The **3×3 area directly below** the cauldron needs both a heat source and a blender:
  - a running blender of any kind with a blaze head;
  - a heat source: an electric heater, a lit burning heater, or a heating electric blender.
- An electric blender can serve as both the heat source and the blender.
- Throw the ingredient into the cauldron and strike it with a **giant anvil**.
- One brew converts at most **8 B** of potion, again consuming only 1 ingredient.

### Brewing Rules

- Which ingredients work and what they brew is exactly as in the vanilla brewing stand.
- When several ingredients are in the container, **nether wart** is used first (turning water into an awkward potion), then effect ingredients, and strengthening ingredients such as redstone or glowstone last.
- Mundane and thick potions are never brewed; once a potion can no longer be strengthened or transformed, more ingredients are not consumed.

## Potions

A fish tank or large cauldron holding potion can run soaking recipes, and can also be used for potion baths.

### Soaking Items

Put the material into the container and strike it; each strike consumes 250 mB of potion:

| Put in | Get |
|-----------------|----------------------|
| 2 Pills | 2 pills with that effect; eating one grants the effect |
| 8 Arrows | 8 tipped arrows |
| 1 Block of Resin + any Weakness potion | 1 Weak Resin Block (requires AnvilCraft: Pig+) |

### Potion Baths

- Let a mob soak inside a fish tank or large cauldron filled with potion.
- Every 20 ticks it consumes 250 mB and gains that potion's effect, with the same duration and strength as drinking a bottle.
- If it already has the same or a stronger effect nothing is consumed; instant potions such as healing or harming also trigger once every 20 ticks.

## Glass Bottles

- **Splash Bottle**:

<recipe id="anvilcraft_pigeon_plus:splash_bottle"/>

- **Lingering Bottle**:

<recipe id="anvilcraft_pigeon_plus:lingering_bottle"/>

- Use them to fill potion from a container to get the matching splash or lingering potion; pouring those out returns the matching glass bottle.
