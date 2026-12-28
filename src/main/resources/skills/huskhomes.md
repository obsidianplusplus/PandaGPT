---
name: huskhomes
description: HuskHomes · 个人住宅上限、免费额度与传送预热状态
tools: huskhomes_limits, huskhomes_warmup
requires: huskhomes
keywords: huskhomes, home limits, teleport warmup, 住宅额度, 免费家, 公共家, 传送等待, 传送读条
---
# HuskHomes

- huskhomes_limits 分别报告最多住宅数、可免费设置数和最多公开数。三个值都是上限，不能相加，也无法据此得出还剩多少名额。
- huskhomes_warmup 查看此刻是否正在传送预热。没有目的地、冷却时间或倒计时，返回 false 也无法证明传送成功。
- 本组只能查询本人或现场数据。不要代替玩家修改设置或执行操作。缺少数据、超出读取范围或权限不足时说明限制，不沿用失效的旧值。
