---
name: storage
description: 规划物品堆叠、空容器数量和普通熔炉燃料，核对手头还差多少。
keywords: 装几箱, 几个箱子, 几个潜影盒, 多少格, 几组, 堆叠, 仓储, 装得下, 燃料, 多少煤, 熔炼, 烧矿, stacks, storage slots, how many chests, furnace fuel, smelting
tools: storage_capacity, smelting_budget
---
# 仓储与燃料

## 收纳

- storage_capacity 用物品默认堆叠上限换算整组、零散件、占用格数、空容器数量与剩余空格。item 为材料名，slots_per_container 为每个容器的可用空格数。quantity 省略时取背包和快捷栏里同种材料的数量。
- “433 颗末影珍珠装进每箱 27 格的空箱，要几箱”传 item=ENDER_PEARL、quantity=433、slots_per_container=27。按工具返回的默认堆叠上限回答。多种物品先把各自占用格数相加，再算合计箱数。
- 按相同且可合并物品估算。附魔、名称、组件或容器嵌套规则可能改变结果。没有查看任何箱子，不能声称某个具体箱子一定有空位。

## 烧制

- smelting_budget 计算普通熔炉从冷炉开始、连续烧制一批物品的燃料消耗。quantity 是待处理的原料件数，fuel 是燃料材料名。工具从服务器读取单件燃料的燃烧 tick 数。
- recipe_id 和 ticks_per_input 必须二选一。优先用服务器可核实的普通熔炉配方 ID。玩家明确提供每件烧制 tick 数时可用后者，说明这是给定假设。找不到配方就澄清，不擅自套用统一时长。
- 例子为“用煤炭烧 65 个沙子做玻璃”，可先用 fuel=COAL、quantity=65、recipe_id=minecraft:glass 查询。按实际返回值给出燃料总数、背包缺口和剩余燃烧时间。
- 中途停火、料槽堵塞、插件改速、多炉分摊与高炉、烟熏炉需要另算。只核对背包里同种燃料总量，不检查实际炉内剩余时间、原料或输出槽。
