---
name: sight-encounter
description: 遭遇、村民与怪物动态，实时准星单目标核查
tools: mob_focus, mob_vitals, creeper_fuse, villager_career, zombie_cure, allay_duplicate, piglin_conversion, golem_condition, entity_opening
keywords: 仇恨,盯着我,苦力怕,村民等级,补货,转化,悦灵,怪物血量,aggro,creeper
---
# 遭遇、村民与怪物动态

请玩家将准星对准八格内目标。只在本次读数适用时引用，查询失败请说明现场条件，不推测容器内容或隐藏状态。

- mob_focus · 仅说明是否盯着本人、是否警觉及是否有攻击性，不返回其他目标身份
- mob_vitals · 读取非玩家生物当前血量、吸收量与火焰、冻结刻。只反映当前瞬间
- creeper_fuse · 读取强化、点燃、引信进度与设定半径。延迟和插件会影响危险，勿依赖倒计时躲避
- villager_career · 读取职业、等级、经验和今日补货次数，不判断工作站是否可达
- zombie_cure · 先查转化状态，再读剩余刻，不读取施救者
- allay_duplicate · 核查跳舞、可复制与冷却刻，未消耗物品
- piglin_conversion · 核查免疫与转化，仅转化时读取计时。未更改所在维度
- golem_condition · 核查玩家创建标志并用最大生命属性计算缺口，不识别建造者
- entity_opening · 给出碰撞箱尺寸和静态最小整数空间，不判断寻路、乘客和移动姿势
