---
name: insight-pack
description: 背包布局和随身容器。背包占用、堆叠冲突、取货、补充快捷栏、排序格子、束口袋、盒子清单、染料
tools: pack_density, stack_conflicts, withdraw_plan, quick_refill, cargo_sort, bundle_manifest, box_manifest, palette_coverage
keywords: 清点背包, 取出, 排序, 补满, 颜色, 收纳袋, 潜影盒内, backpack, refill, bundle
---
# 背包布局和随身容器

所有操作都只提供方案，避免误称已移动。区分相似堆和同材质。背包变动后重新读数。容器仅查本人携带物品的第一层，不推断隐含库存。

- pack_density：哪些材料占了我最多的格子？ 分别统计快捷栏、主背包占用与单件格，列出占格前 8 种材质。
- stack_conflicts：为什么背包里的圆石不能放在一起？ 按材质筛选，再用 isSimilar 分组，返回相似槽号。同组仍受堆叠上限影响。
- withdraw_plan：留 20 个铁锭，另外拿 40 个应该从哪几格取？ 按大堆优先选取，amount 为 1–1000000，reserve 为 0–1000000，默认 0。同材质自定义物品需人工核对。
- quick_refill：快捷栏的物品怎么从背包补满？ 从第 10–36 格向快捷栏相容的非空格左到右分配。数量共享，按背包与物品较小的上限计算。
- cargo_sort：快捷栏不动，背包按数量排如何摆放？ material 默认按材质名，amount 按数量降序。返回目标第 10 格起对应的原槽号，末尾留空。不要逐条当成交换操作。
- bundle_manifest：这只收纳袋里各种物品各有多少？ 读取束口袋的非空条目与单位总数，最多查看 256 个条目并列前 32 种材质，不计算重量。
- box_manifest：我手里的潜影盒装了哪些材料？ 统计随身容器组件，不读取已放置的箱子、不生成战利品。最多 256 条，列前 32 种材质。
- palette_coverage：想收集全套羊毛还缺哪些颜色？ 统计 16 色、短缺颜色及完整套数。支持 wool、concrete、concrete_powder、stained_glass、terracotta、carpet、dye、banner、bed。
