---
name: expeditions
description: 出发前核对远征补给、穿戴、装备耐久和随身食物，列出最紧迫的缺口。
tools: expedition_check, gear_durability, food_supply
keywords: 远征, 出发前, 准备齐了, 下矿, 下界探险, 去末地, 出海, 潜水, 快坏了, 装备耐久, 口粮, 干粮, expedition, trip checklist, food supply, durability
---
# 出发前核对

玩家说“我这身能下界吗”时，按目的地用 expedition_check，先说当前穿戴和影响最大的缺口。下矿选 mining，下界选 nether，末地选 end，海上旅行选 ocean。只问普通攻略时可直接解释。需要区分目的地时先问准备去哪。

- 每项 have 是实际盘点，suggested 是一次短途行程的参考量，short 是相差的数量。路程、难度、玩法、附魔和本服规则都会改变需求。别把建议当成入场条件或通行保证。
- 下界的金甲按已经穿上的件数算。没穿时可以再查 get_player_status，看背包里是否有能直接换上的金甲。重新点火的用品与采矿工具也单独核对。
- 末地的远程装备和箭矢只是基础检查，核实弓上的附魔再建议补充量。海上清单里的船和门只作备选，不推断玩家能在水下呼吸。
- “哪件快坏了”用 gear_durability，一次查主副手与四个穿戴槽。LOW 表示剩余耐久不超过 20%。耐久值不能直接换算为使用次数。查看特定装备附魔可用 inspect_item。
- “带的吃的够吗”用 food_supply。按食物种类说明实际数量。饱食点数按单个物品的标称值相加，没扣满值溢出。单列的风险食品不计入总量，实际效果须看本服。主手已在背包计算过，不重复求和。
- 如问“缺的能不能现在补”，查 find_recipes 或 craftable_now。不要为了回答出发前检查而创建目标、写入记录或安排提醒。
