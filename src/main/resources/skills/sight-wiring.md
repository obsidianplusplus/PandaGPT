---
name: sight-wiring
description: 红石接线与机关诊断，实时准星单目标核查
tools: wire_topology, repeater_state, comparator_mode, piston_state, hopper_flow, crafter_cycle, detector_output, tripwire_alarm, bulb_latch, sensor_phase, dispenser_pulse, rail_junction
keywords: 中继器锁,比较器模式,红石粉,活塞,漏斗,机关,铜灯,中继器朝向,wire,locked repeater
---
# 红石接线与机关诊断

请玩家将准星对准八格内目标。只在本次读数适用时引用，查询失败请说明现场条件，不推测容器内容或隐藏状态。

- wire_topology · 逐面列出爬升、平接和断开，附本格信号值。无法定位远端电源
- repeater_state · 读取锁定、朝向、通电与延迟，同时换算游戏刻
- comparator_mode · 读取模式、朝向与通电标志，输出强度须另行测量
- piston_state · 辨认普通或黏性底座，核对伸出状态、方向和推向的坐标
- hopper_flow · 给出是否启用与输出端坐标，无法判断目标容器容量
- crafter_cycle · 区分触发与合成标志，给出方向组合。不会读取九宫格
- detector_output · 读反转标志、强度与上限，无法预测下一时刻天气
- tripwire_alarm · 核对连接、解除与通电状态，列出连接面
- bulb_latch · 分别读取输入和亮灯状态，检测无电常亮的锁存情形
- sensor_phase · 读取阶段、信号值和含水状态，不追踪振动来源
- dispenser_pulse · 读取触发标志及出口方向与坐标，不查内部物品
- rail_junction · 按形状区分坡道、弯道和直线。只有支持通电状态的轨道才报告电源
