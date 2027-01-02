---
title: Air Intake
navigation:
  title: Air Intake
  weight: 25
items:
  - "anvilcraft_pigeon_plus:air_intake"
---

# Air Intake

<block id="anvilcraft_pigeon_plus:air_intake"/>

The air intake is the only source of compressed air. It draws air into the pipe network and is the starting point of both the liquid oxygen and liquid hydrogen chains.

## Layout

The air intake splits into two clearly defined faces:

- **Intake face**: the side that draws air in. It must face air.
- **Pump port**: the opposite face. Pipes connect here only.

## Getting Compressed Air

1. Place the air intake outside a wall or anywhere exposed, with its intake face pointing outward.
2. Run a pipe from the pump port face and attach a working pump.
3. Right-click the intake with a gas bucket, or pipe it into a large tank, to obtain compressed air.

Compressed air sits at only about 1 MPa, so it must be fed into a large tank and liquefied to yield liquid oxygen. See [Gases and Pipes](200_diffusion.md).

::: tip
The air intake stores no fluid and accepts no fluid input. It behaves as a constant-pressure gas source only while it is working, and lapses the moment a condition breaks.
:::

## Compared with the Drain

A drain **only vents gas**: gas fed into it escapes through an exposed face.

## Recipe

<recipe id="anvilcraft_pigeon_plus:air_intake"/>
