---
name: sight-stations
description: 工作站与装饰状态，实时准星单目标核查
tools: brewing_slots, shelf_spaces, cake_portions, candle_cluster, lectern_readout, bell_mount
keywords: 酿造台,书架,蛋糕,蜡烛,钟的安装,讲台,brewing,candles
---
# 工作站与装饰状态

请玩家将准星对准八格内目标。只在本次读数适用时引用，查询失败请说明现场条件，不推测容器内容或隐藏状态。

- brewing_slots · 按外观计算可见瓶位和空位，编号从 1 开始。不读药水配方
- shelf_spaces · 返回已占用和空闲的可见槽位序号，不读书名和内容
- cake_portions · 按消耗次数上限加一计算总口数和剩余口数
- candle_cluster · 核对数量、余位、点亮、含水与发光值
- lectern_readout · 读放书、通电和朝向标志。不会打开书或读取页码
- bell_mount · 核对挂载方式、方向和供电标志。无法推断最近敲钟者
