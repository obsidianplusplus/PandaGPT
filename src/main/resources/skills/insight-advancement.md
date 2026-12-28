---
name: insight-advancement
description: 进度关系与配方解锁。进度分支、近期成就、进度任选、父子进度、挑战总数、配方书
tools: advancement_branches, recent_unlocks, criterion_groups, advancement_tree, challenge_totals, recipe_unlock
keywords: 进度树, 成就分组, 最近解锁, 进度条件, 挑战进度, 配方解锁, advancement tree, recipe unlock
---
# 进度关系与配方解锁

仅显示有界面、没有隐藏的原版命名空间进度。按分组判断要求并提醒未完整扫描，父子关系只代表显示层级。玩家没说 ID 时先用 advancement_progress 搜索。配方 ID 与产物 ID 可能不同。

- advancement_branches：我每条进度树分别完成了多少？ 按根进度汇总已完成和可见数量，最多 16 组。遇到隐藏根归到其他。
- recent_unlocks：最近完成的 5 个进度是哪几个？ 默认 5 个，可选 1–12。按最后达成条件的时间降序，不输出日期。最后条件可能迟于首次完成，超过 128 个已达成条件的记录跳过。
- criterion_groups：story/mine_stone 的完成条件有几组，哪些可任选？ 按每组至少一个条件计算。最多 256 组、合计 512 选项和 256 条已完成条件。示例最多 6 组，每组前 5 个安全 ID。
- advancement_tree：story/mine_stone 在进度树的哪个位置，后面接什么？ 向上含自身最多 12 层，检查前 48 个子节点展示最多 12 个。遇到不可公开节点时中止该上溯路径。
- challenge_totals：普通进度、目标、挑战分别完成多少，还有哪些挑战？ 按界面类型分组，另给最多 6 个未完成挑战 ID，仅统计所扫描的公开进度。
- recipe_unlock：工作台配方 minecraft:crafting_table 在我的配方书里解锁了吗？ 精确查询原版命名空间配方、个人发现状态与受限合成规则。未验证材料和工作站。
