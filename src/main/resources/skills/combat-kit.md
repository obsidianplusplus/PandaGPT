---
name: combat-kit
description: 诊断近战蓄力、弓弩弹药、盔甲防护、物品冷却和鞘翅烟花准备情况。
tools: ranged_readiness, defense_profile, attack_readiness, item_cooldowns, flight_supplies
keywords: 箭矢, 弓射不出, 弩装填, 弹药, 无限弓, 防护力, 护甲值, 击退抗性, 韧性, 格挡, 攻速, 蓄力, 攻击力, 冷却, 鞘翅, 飞行烟花, 火箭, ammo, crossbow, attack speed, armor toughness, cooldown, elytra, fireworks
---
# 交战和飞行前检查

- ranged_readiness 分开核对普通箭、特殊箭、烟花和弩内装填物。弓上的无限与普通箭搭配看，库存量不能直接换算成射击次数。
- defense_profile 结合缺少的护甲部位、现有防护附魔、吸收生命和格挡状态给建议。attack_readiness 区分近战蓄力与攻击属性。都不直接承诺伤害数值或胜率。
- “为什么现在用不了”用 item_cooldowns，等待时长按 20 TPS 估计。当前无冷却仍可能受到插件或其他规则限制。槽号 1–9 快捷栏，10–36 背包，37 副手，38–41 从头到脚。
- flight_supplies 先确认胸部穿戴和鞘翅耐久，再看无爆炸效果的火箭按飞行时长分类。带爆炸效果的要区分提醒，未知类型单列。不凭数量推断航程或安全落地。
