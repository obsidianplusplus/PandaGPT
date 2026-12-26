---
name: orienteering
description: 指南针、区块、相对位置和分段路标
tools: compass_bearing, chunk_layout, local_offset, travel_waypoints
keywords: 指南针,区块坐标,区块边界,路标,分段,相对坐标,compass,checkpoint
---
# 指南针、区块、相对位置和分段路标

坐标按当前世界读取，不跨维度推断。相对坐标忽略俯仰，正右为玩家右边。分段按平面直线计算，每页最多 16 点，不代表安全道路。next_offset 为 -1 时结束。
