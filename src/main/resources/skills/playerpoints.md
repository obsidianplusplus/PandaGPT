---
name: playerpoints
description: 查询自己的 PlayerPoints 点券、可购买数量和预算缺口。
tools: playerpoints_balance, playerpoints_budget
requires: playerpoints
keywords: 点券, 点卷, 我的积分, 我的点数, 积分够, 点券够, playerpoints, point balance, points budget
---
# PlayerPoints 点券

- 查询本人点券用 playerpoints_balance，其他插件金币、代币和经验值不能当作 PlayerPoints 点券。
- “每份礼包 120 点券，买三份还差多少”用 playerpoints_budget，price=120，quantity=3。单价必须来自玩家或本服已核实资料，计算不含未知折扣和手续费。
- PlayerPoints 读数可能暂时滞后。异常或超时时请说明无法核实。两个工具都不执行购买或转账。
