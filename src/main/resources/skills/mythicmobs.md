---
name: mythicmobs
description: 识别周围视线可达的 MythicMobs 自定义怪物类型、等级和距离。
tools: mythicmobs_nearby
requires: mythicmobs
keywords: 神话生物, 副本怪物, 自定义怪, 精英怪, BOSS等级, boss等级, mythicmobs, mythic mob, boss level
---
# MythicMobs 可见怪物

- mythicmobs_nearby 适合“附近副本怪几级”。radius 默认 12 格，最大 16 格。检查已发送区块、客户端追踪、隐形和遮挡。
- 结果包含各方向，可能有身后目标。重名时按距离和等级区分。不能直接指认为准星目标。
- 缺少本服资料时不猜掉落、弱点或技能。扫描有上限，空列表不表示安全。
