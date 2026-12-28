---
name: bolt
description: Bolt · 脚下方块和当前载具的上锁状态
tools: bolt_floor, bolt_mount
requires: bolt
keywords: bolt, bolt lock, vehicle lock, 方块上锁, 容器保护, 载具锁, 坐骑保护
---
# Bolt

- bolt_floor 读取脚下格的方块种类、是否支持上锁、直接锁和关联保护。脚下格用玩家脚部 Y 减 0.01 后向下取整确定，只检查已发送并加载的区块。
- bolt_mount 只检查本人此刻乘坐、有效且可见的非玩家载具，报告是否支持保护及是否受保护。不会查询锁主人或成员名单。
- 本组只能查询本人或现场数据。不要代替玩家修改设置或执行操作。缺少数据、超出读取范围或权限不足时说明限制，不沿用失效的旧值。
