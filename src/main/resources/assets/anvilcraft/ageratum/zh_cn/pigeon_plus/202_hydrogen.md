---
title: 氢气与液氢
navigation:
  title: 氢气与液氢
  weight: 100
items:
  - "anvilcraft:hydrogen_bucket"
  - "anvilcraft_pigeon_plus:liquid_hydrogen_bucket"
---

# 氢气与液氢

<item id="anvilcraft:hydrogen_bucket"/>
<item id="anvilcraft_pigeon_plus:liquid_hydrogen_bucket"/>

液氢是氢氧喷管燃气的燃料。它不是从压缩空气里分离出来的，而是先把沼气重整成氢气，再深冷液化。

## 蒸汽重整

在大型炼药锅里放入 **1 桶液化沼气 + 2 桶水**，锅下 3×3 内同时具备以下条件：

- 一台**运转中的搅拌机**：气动搅拌机或电搅拌机均可；
- 一个**热源**：电加热器、燃烧加热器，或正在加热的电搅拌机；
- 一块**磁铁块**：充当重整炉的催化剂，不被消耗。

然后用巨型铁砧砸锅。锅内的甲烷与水按化学计量重整，产出 **2048 mB 氢气**：

> CH₄ + 2 H₂O → CO₂↑ + 4 H₂

二氧化碳没有对应的流体形态，直接作为废气排掉，因此配方只消耗甲烷与水。

## 液化

- 400 mB 氢气 → 1 mB 液氢。

换算下来，**1 桶液化沼气 + 2 桶水**最终约可得 **5 桶液氢**（2048 ÷ 400）。

详见[气体与液化](200_diffusion.md)。

## 用途

液氢只用于喷管：与液氧共同点燃时形成氢氧燃气，加速上限约 160 b/t，是三种燃气里最低的；但每桶燃料只消耗 0.5 桶液氧，长期运行最省氧化剂。详见[燃气与燃料](204_propellants.md)。
