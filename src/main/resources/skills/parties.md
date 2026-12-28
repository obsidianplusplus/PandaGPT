---
name: parties
description: Parties · 本人在线队伍的成员上限状态与升级进度
tools: parties_roster, parties_level
requires: parties
keywords: parties, party level, team full, 队伍满员, 是否开放, 队伍经验, 小队升级
---
# Parties

- parties_roster 读取本人队伍总人数、是否本人带队、开放和满员标志。没有名单或在线数，开放不保证具备所有加入条件。
- parties_level 读取当前等级和本级经验进度，按下一等级阈值减当前进度计算缺口，最低为零。阈值不大于零时不作升级预测。
- 本组只能查询本人或现场数据。不要代替玩家修改设置或执行操作。缺少数据、超出读取范围或权限不足时说明限制，不沿用失效的旧值。
