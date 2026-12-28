---
name: insight-records
description: 生涯统计分析。骑乘统计、工作台交互、灾厄村民战绩、减伤记录、村民交易比、挖矿排行、统计目标、不死时长
tools: transport_mix, station_history, raid_ledger, damage_ledger, trade_conversion, harvest_profile, milestone_gap, survival_streak
keywords: 载具里程, 工作站排行, 袭击记录, 伤害记录, 交易频率, 矿石排行, 里程碑, 生存时长, lifetime, milestone, statistics
---
# 生涯统计分析

只用玩家自己的统计计数。说明累计值、会话、单位和统计重置的影响。观察值不证明因果关系，尤其不要将袭击和交易比值解释成胜率。

- transport_mix：哪种坐骑和载具带我走得最远？ 8 类坐骑、交通和滑翔累计厘米除以 100 换算为米，按距离排列，不含步行。
- station_history：哪些工作站我用得最多？ 对 13 类工作站的交互次数排序。打开工作站不等于产出。
- raid_ledger：我参与获胜和触发的袭击各有几次？ 分开记录袭击获胜、触发和敲钟次数。可能参与他人触发的袭击，不计算胜率。
- damage_ledger：我的盾牌格挡、吸收和抗性累计抵消了多少伤害？ 并列 7 种原始伤害计数。计数可能重叠，不求总和，不以爱心为单位。
- trade_conversion：平均每次和村民交谈会交易几次？ 累计交易除以交谈，分母为 0 返回未定义。单次可能多笔交易。
- harvest_profile：合并深层矿石以后我挖得最多的是哪种矿？ 按跟踪矿物合并普通和深层变种，单列深层总量。下界矿石分开统计，无法推出实际掉落。
- milestone_gap：距离累计钓到 500 条鱼还差多少？ 目标间隔 1–10 亿，给出差额、完整轮数和下一整数倍。metric 可选 jumps、breeding、fish、trades、raid_wins、enchantments、kills、targets、records、flower_pots。
- survival_streak：我多久没死、多久没休息过了？ 比较死亡后经过、休息后经过和累计游玩刻数，分开普通床和草床睡眠次数。无法据此断言幻翼出现。
