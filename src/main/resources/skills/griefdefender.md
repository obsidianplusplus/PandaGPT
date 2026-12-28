---
name: griefdefender
description: GriefDefender · 脚下保护类别、领地额度与累积进度
tools: griefdefender_here, griefdefender_budget
requires: griefdefender
keywords: griefdefender, grief defender, accrued blocks, 领地类型, 荒野, 领地积累, 额外领地块
---
# GriefDefender

- griefdefender_here 根据当前世界与脚下格读取荒野、管理区、子区、城镇及本人所有权。世界未启用保护时单独提示，API 没返回领地时保持未知。
- griefdefender_budget 读取本人在本世界的剩余额度、累计值、奖励块和每小时累计速度。余额以插件返回值为准，避免重复计算奖励。
- 本组只能查询本人或现场数据。不要代替玩家修改设置或执行操作。缺少数据、超出读取范围或权限不足时说明限制，不沿用失效的旧值。
