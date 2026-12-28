---
name: sight-farming
description: 作物、蜂箱与孵化，实时准星单目标核查
tools: crop_stage, soil_moisture, hive_harvest, compost_stage, sapling_stage, leaf_decay, egg_hatch, ghast_hydration, pickle_light
keywords: 成熟,湿度,堆肥,蜂蜜,树苗,孵化,蜂箱,harvest,compost
---
# 作物、蜂箱与孵化

请玩家将准星对准八格内目标。只在本次读数适用时引用，查询失败请说明现场条件，不推测容器内容或隐藏状态。

- crop_stage · 核对年龄、上限和剩余生长阶段。最大阶段不能保证掉落或丰收
- soil_moisture · 对比水分与上限，算缺口。不能断言水源位置
- hive_harvest · 核对蜜量、上限和出口方向。不查内部蜜蜂或采集安全性
- compost_stage · 区分填充、等待完成与可取出状态，剩余等级不能换算成投入物品数
- sapling_stage · 读取发芽阶段与上限。生长空间和下一次随机刻未知
- leaf_decay · 读取持久标记、距离与最大距离，用非持久且达到上限作为风险条件
- egg_hatch · 裂纹等级和上限。海龟蛋额外统计数量，不预测孵出时间
- ghast_hydration · 读取含水标志、水合等级与阶段缺口，无法推算精确时间
- pickle_light · 比较簇容量、含水与当前发光值，不读取相邻方块
