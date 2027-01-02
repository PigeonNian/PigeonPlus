---
title: 进气口
navigation:
  title: 进气口
  weight: 25
items:
  - "anvilcraft_pigeon_plus:air_intake"
---

# 进气口

<block id="anvilcraft_pigeon_plus:air_intake"/>

进气口用于抽取压缩空气。

## 获取压缩空气

进气口周围必须保证至少有一个方块为空气。
用任意的泵（铁砧泵、普通泵、活塞泵）连接进气口后，泵就会从进气口抽取空气并压缩成压缩空气。

压缩空气只有约 1 MPa 气压，必须输入大型储罐继续液化才能得到液氧，见 [气体与管道](200_diffusion.md)。

::: tip
进气口不储存流体，也不接受任何流体输入。它只在自己工作时表现为一个恒压气源，
条件一旦破坏就立即失效。
:::

## 与排水口的区别

排水口**只负责排气**：气体通入后会从暴露的一面逸散。

## 配方

<recipe id="anvilcraft_pigeon_plus:air_intake"/>
