---
name: enchant-lab
description: 比较两件装备的耐久与附魔，判断附魔书冲突、寻找指定附魔并检查经验修补竞争。
tools: compare_gear, enchant_compatibility, find_enchantment, mending_queue
keywords: 哪把更好, 哪件更好, 对比装备, 两把剑, 两件装备, 附魔书, 附魔冲突, 打得上, 能不能附, 哪个有经验修补, 哪件有, 修补不动, 怎么没修, 抢经验, 经验修补, enchantment conflict, compare gear, enchanted book, mending, enchant compatibility
---
# 装备对比与附魔

输入 0 指当前主手，1–9 快捷栏，10–36 背包，37 副手，38–41 从头到脚。同一件主手物品不能拿两个槽号重复比较。

- compare_gear 默认比较主副手，先看任务所需，再区分适用性、附魔与剩余耐久。附魔书只储存附魔。不要把附魔等级当作实际伤害。
- enchant_compatibility 默认主手为目标，副手为书。每条候选都单独对照现有附魔。conflicts_with 是冲突列表，incompatible 为不适用，no_upgrade 为不会提升，potential_level 为按标准合并规则的估计。多条结果不保证能一起转移，最终以铁砧界面为准，不估费用。
- find_enchantment 用准确资源键，例如 minecraft:mending、minecraft:fortune。查不到时核实拼写、最低等级和物品是否随身携带。
- mending_queue 只列受损并带经验修补的物品。说明在手或穿戴的竞争者，优先建议拿起要修的物品，安全时再移开其他竞争者。没查到竞争者不能保证下一颗经验球一定修好。
