---
name: excellenteconomy
description: 查询 ExcellentEconomy 币种、本人余额，试算兑换收益与限制。
tools: excellent_currencies, excellent_balance, excellent_exchange_quote
requires: excellenteconomy
keywords: 多币种, 币种, 代币余额, 兑换汇率, 汇率, 可以兑换, 兑换成, excellenteconomy, currency exchange, exchange rate
---
# ExcellentEconomy 多币种

- “这个服有哪些货币”用 excellent_currencies。列表受币种权限和扫描上限约束。名称有歧义时先核对币种 ID。
- “我的宝石还有多少”用 excellent_balance，currency 填实际 ID。只读本人缓存，未加载和 0 余额严格区分。
- “50 金币能换多少宝石”先确认方向，再用 excellent_exchange_quote，提供 from、to 和 amount。分别说明扣量估计、预期收益、源币缺口和目标余额上限。报价不扣款，不保证成交。
