---
name: insight-kit
description: 设施备料与救命物品。信标金字塔、海晶灯、附魔室、药水批次、地狱门备料、末地传送门、盔甲整套、不死图腾
tools: beacon_base, conduit_frame, library_budget, brewing_charge, portal_supply, eye_supply, armor_kit, lifesaver_stock
keywords: 信标底座, 潮涌核心, 书架, 酿造燃料, 末影之眼, 黑曜石, 保命, beacon, conduit, bookshelf
---
# 设施备料与救命物品

只统计携带库存并使用标准配方假设，不包含基地容器或物品锁定规则。材料缺口是目标减现有库存，不要重复扣除。做出、摆放和消耗均需玩家自行处理。

- beacon_base：我的矿物方块够搭四层信标底座吗？ 单信标 1–4 层，默认 4。逐层累计奇数边长平方，五种矿物各按 9 件压成一块。激活支付与天窗另算。
- conduit_frame：我离潮涌核心的最小框架和满框架差多少海晶石？ 合计三种海晶石和海晶灯，对比 16 和 42 格目标。另算制作一个核心还差的壳和海洋之心。水与位置未检测。
- library_budget：做 15 个书架还差多少纸、皮革和木板？ 目标 1–64，默认 15。先扣已有普通书架和书，再按每架 6 板、3 书，每书 3 纸、1 皮革计算。
- brewing_charge：酿造 12 瓶药水，每批三步要几份烈焰粉作燃料？ 1–10000 瓶同配方，每批最多 3 瓶。steps 为 1–16，默认 2。每份粉按 20 次操作，棒按两份粉。假定燃料槽为空，原料另算。
- portal_supply：内径 4×5 的下界门，我的黑曜石够吗，能点火吗？ 内宽 2–21，内高 3–21，默认 2×3。对比有无四角两种缺口。排除哭泣黑曜石，不验证点火位置或耐久。
- eye_supply：末地门已填 3 个眼，再留两个备用，材料够吗？ filled 为已填 0–12 个，reserve 为备用 0–256 个，均默认 0。先扣现有眼，再比较珍珠、粉和棒的联合缺口。
- armor_kit：铁甲还缺哪件，有几套备用的？ 按 leather、chainmail、copper、iron、golden、diamond 或 netherite 检查四个穿戴槽与备用件。只看材质。
- lifesaver_stock：我手上真的拿着能保命的图腾吗，还有几个备用？ 按死亡保护组件识别，单独列出手持槽和储备槽。无法保证免死。
