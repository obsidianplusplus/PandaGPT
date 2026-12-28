---
name: advancedregionmarket
description: AdvancedRegionMarket · 当前区域的报价模式和成员、子区域上限
tools: arm_offer, arm_limits
requires: advancedregionmarket
keywords: advancedregionmarket, arm, region offer, subregion, 区域市场, 地皮租金, 区域售价, 添加成员上限, 区域分割
---
# AdvancedRegionMarket

- arm_offer 只在当前位置恰好匹配一个市场区域时，报告交易类型、售出标志和插件的每周期报价。多重区域不猜价格，不承诺可以成交。
- arm_limits 只在单一区域内读取成员总上限、子区域开关和子区数量上限。保留原始负值，不能据此推算剩余名额。
- 本组只能查询本人或现场数据。不要代替玩家修改设置或执行操作。缺少数据、超出读取范围或权限不足时说明限制，不沿用失效的旧值。
