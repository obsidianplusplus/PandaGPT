---
name: materials
description: 计算地板、围墙、空心建筑的方块数，对照背包，按每批投入和产出估算交易成本，按每趟采集量算还要跑几趟。
keywords: 算料, 算用料, 多少方块, 几组方块, 还缺多少, 铺地, 围墙, 四面墙, 按批, 每批, 每趟, 跑几趟, 几轮, 换多少, material estimate, wall blocks, trade cost, harvest trips
tools: building_materials, batch_budget, gathering_budget
---
# 材料和批次

先说总需求、包里有多少、还缺多少。用玩家给的尺寸或产率，缺少影响结果的重要数字时先问。只估算，不建造、不交易、不启动追踪。

## 建造

- building_materials 的 width、depth、height 取外尺寸，均为 1 到 1000 的整数。floor 是单层地板，walls 是一格厚四面墙，shell 是含顶、底的空心外壳，solid 是实心长方体。开口数 openings 填需要扣除的实际方块数，同一位置只扣一次。
- “5×4 高 3 的圆石围墙，留一扇宽 1 高 2 的门”用 walls、width=5、depth=4、height=3、openings=2、block=COBBLESTONE。四角只算一次，42 格减去 2 格，需 40 块。缺口以本次库存核对结果为准。
- 多种材料分别算，留意重叠。按每格一件计算，双台阶、多格门和特殊放置要分开说明。没有指定材料时省略 block，只给格数。

## 合成与交易

- batch_budget 按每批投入 input_per_batch 和产出 output_per_batch 向上取整。target 是要额外获得的数量，传入 input 才能核对这一种原料的背包缺口。若玩家问要凑到的总数，先扣除已有产物。
- 有多种投入时使用相同批数逐项核算。如果同一材料出现在多个位置，先合并为一次批次的消耗。配方、交易价格、限购与其他条件另行核实，注明是实查还是玩家给定的假设。

## 采集

- gathering_budget 用目标总量 target 减去背包已有的 item，再按每轮 per_round 估算轮数。玩家给出每轮耗时后可加 minutes_per_round。随机掉落、产量或路程有波动时，说明结果是估计值。
- 库存只含当前玩家主背包和快捷栏，按基础材料统计。装备、副手和箱中物品不计入。特殊物品能否用于配方或交易需另行确认。
