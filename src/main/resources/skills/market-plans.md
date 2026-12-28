---
name: market-plans
description: 交易、组队与概率预算，纯计算和规划，参数可追问
tools: unit_offer, mixed_offer, commission_quote, break_even, loot_split, weighted_shares, event_teams, round_robin, drop_probability, attempt_budget
keywords: 回本,保本,抽奖概率,掉率,分钱,平摊,分队,单价,抽成,commission,break even,drop chance
---
# 交易、组队与概率预算

全部为估算。先确认尺寸、单位、端点、价格与时间假设，缺关键参数时追问。不要声称查看了世界或完成任何操作。

- unit_offer · 整包比价。每种方案都只买一种整包，对比实际付款和余量。未混合购买。
- mixed_offer · 混合采购优化。枚举甲包数量，补最少乙包，等价时优先余量少。最多检查 10001 种组合。
- commission_quote · 手续费结算。按单笔整数货币估算，可出现负净收入。不会上架或转账。
- break_even · 开店回本。只按固定成本和单件净毛利计算。非正毛利明确返回不可回本。
- loot_split · 队伍战利品分配。剩余物品每人相差最多一件，额外份额轮换给队员。
- weighted_shares · 贡献分红。先取整数，再按最大余数法分尾差，并列按甲乙丙顺序。
- event_teams · 组队平衡。先求最少队数，再判断能否满足最低人数。不可行时给出补齐人数。
- round_robin · 循环赛赛程量。奇数队每轮一队轮空，各轮不交叉，未加换场时间。
- drop_probability · 掉落概率。假设每次独立且掉率固定，不含保底、抢夺或权限修正。
- attempt_budget · 目标把握次数。按失败概率的对数反解，目标概率不是必中承诺。
