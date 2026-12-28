---
name: husktowns
description: HuskTowns · 所在城镇地块、本人城镇职务与聊天圈地偏好
tools: husktowns_plot, husktowns_membership, husktowns_modes
requires: husktowns
keywords: husktowns, town chat, claim count, 城镇地块, 地块管理, 城镇官职, 城镇等级, 城镇频道, 自动圈地
---
# HuskTowns

- husktowns_plot 返回当前城镇名和区块类型。只有 PLOT 类型才读取本人的成员与管理标志，不据此推断通行、拆建权限。
- husktowns_membership 返回本人所属城镇、职务、城镇等级和总认领数。离开自己的城镇后仍可查询。
- husktowns_modes 检查自动圈地、默认城镇聊天和消息开关。上游在偏好尚未加载时可能返回默认值，不能断言玩家曾手动修改。
- 本组只能查询本人或现场数据。不要代替玩家修改设置或执行操作。缺少数据、超出读取范围或权限不足时说明限制，不沿用失效的旧值。
