---
name: minepacks
description: Minepacks · 本世界扩展背包访问模式与缓存容量
tools: minepacks_access, minepacks_space
requires: minepacks
keywords: minepacks, minepacks, backpack space, 背包禁用, 跨世界背包, 扩展背包容量, 额外背包空间
---
# Minepacks

- minepacks_access 核对当前世界黑名单模式及玩家当前游戏模式是否允许使用。None 代表没有世界限制，还可能存在冷却或其他条件。
- minepacks_space 仅在允许的世界、游戏模式下读取本人缓存的 1–54 格背包。只数占用和空格，不打开容器，不列物品名，空格数未包含半组余量。
- 本组只能查询本人或现场数据。不要代替玩家修改设置或执行操作。缺少数据、超出读取范围或权限不足时说明限制，不沿用失效的旧值。
