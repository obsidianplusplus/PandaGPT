---
name: logistics
keywords: 跨维度运输, 物资运输, 分几趟, 运回家, 搬家, 搬运, moving base, transport supplies
description: 跨维度运输、装箱分趟、返程坐标和补给安排。
---
# 物资运输

先明确终点、总物资、可用储物格和每趟能带多少。区分空容器与部分占用的容器。
- storage_capacity 按物品分别计算所占格数，再合并总格数，按实际空格确定趟数。不要把所有物品都当成每组 64。
- gathering_budget 适合“我还要收集几趟”，不把背包中已有的物品当作已运抵目的地。
- portal_coordinates 用于主世界和下界的理论水平坐标转换。实际联通要去现场核实，不能保证落点安全。
- route_vector 只测每段同维度路线。给出分段距离和转向，不把不同维度原始坐标直接相减。
- food_supply 与 gear_durability 核实往返消耗品及装备状态。

多段任务可列出出发地、传送门、终点三个检查点。先展示下一步，玩家要持续跟进时再建立计划。
