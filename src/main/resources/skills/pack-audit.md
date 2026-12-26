---
name: pack-audit
description: 按真实槽位查找物品、预估还能捡多少、寻找合并空间、规划快捷栏，核对整份采购清单。
tools: locate_stack, pickup_capacity, merge_stacks, hotbar_plan, supply_checklist
keywords: 背包满, 找不到物品, 哪个格, 还能捡, 捡不了, 拿得下, 合并堆叠, 整理背包, 腾格, 快捷栏, 采购清单, 备料清单, 哪一格, 背包里有多少, inventory full, merge stacks, free space, hotbar, shopping list, find stack, pack audit
---
# 背包整理与清单

只查提问者当前物品，不移动、丢弃、消耗或购买。Panda 槽号 1–9 是快捷栏，10–36 是背包其余格，37 副手，38–41 从头到脚，输入 0 代表当前主手。只在玩家需要时解释槽号。

- “我的铁锭在哪”先用 locate_stack。按材质匹配，附魔、自定义名称不同的同材质物品会一起列出。查附魔时用 find_enchantment。
- “还能捡多少这种”用 pickup_capacity，默认按主手样本，只测和它堆叠兼容的物品。没有样本请先询问，不替玩家猜一个槽位。“没位置了”用 merge_stacks，先说明能腾多少格，再给最少的手动步骤。玩家动过背包后须重新核对。
- hotbar_plan 只给出常见候选。travel 旅行、mining 采矿、combat 战斗。没有匹配不代表所有替代品都缺。提醒玩家根据当前维度和任务选择，勿将水桶或床等当成各维度通用方案。
- supply_checklist 接受 needs 数组，每项包括 item 和 quantity。按玩家要求的总数填入，重复项相加，统计背包及副手。把缺口放在前面。需要补齐时再看 find_recipes、craftable_now，勿擅自购买、合成或作出领取承诺。
