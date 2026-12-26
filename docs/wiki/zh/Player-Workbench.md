<!-- nav:top -->
<div align="right">

🌐 **简体中文** · [English](../en/Player-Workbench.md) · [README](../../../README.md) · [Wiki 首页](Home.md)

</div>
<!-- /nav:top -->

# 玩家工具手册

这 22 个工具使用 Paper 26.3 的原生物品组件、角色属性、状态效果和统计数据。玩家直接提问即可，AI 可以组合多次只读查询。服主排错时可以用下表核对工具名和参数。

## 先试一轮

1. 拿起要搬运的物品，发送 `panda 我还能再捡 120 个这种物品吗？`。
2. 如果空间不够，接着问 `panda 哪几堆可以合并？我想少动几个格子`。
3. 按建议手动合并后，再问 `panda 现在放得下了吗？`。AI 需要重新检查当前槽位。

### 读取边界

- 仅使用本次提问者的数据，同时核对在线状态、`pandagpt.use` 权限和回合中的玩家 UUID。四组技能都可以通过 `panda.agent.disabled_skills` 单独关闭，无需其他插件。
- 主线程读取一次性快照，单次检查至多遍历 36 个储物格、副手和 4 个穿戴槽。仅使用物品本身的信息，不打开或递归读取潜影盒、收纳袋、末影箱、外部容器或其他玩家背包。
- 这些工具不交换装备、不消耗材料和经验、不执行交易。主手是当前选中的快捷栏格，盘点时只计一次。不同工具可能在不同游戏刻执行，换装备或移动物品后应再次查询。

### 槽号约定

| 输入 | 位置 |
|---|---|
| `0` | 当前主手的别名，读取时转换为实际快捷栏编号 |
| `1–9` | 快捷栏，从左到右 |
| `10–36` | 背包三排，从上到下，每排从左到右 |
| `37` | 副手 |
| `38–41` | 头、胸、腿、脚 |

编号是 PandaGPT 的显示约定。请勿直接作为 Bukkit 的原始下标使用。示例以下省略唤醒词。参数标有 `?` 的可以省略。

## 背包与材料清单

技能 `pack-audit`。材质参数支持原版 ID 与已收录的中文别名。遇到歧义优先使用 `minecraft:iron_ingot` 这样的准确 ID。

| 工具与参数 | 可以这样问 | 如何解读 |
|---|---|---|
| `locate_stack(item)` | 我的铁锭在哪几个格？ | 按材质列出槽号和数量，储物格、副手和穿戴分别合计。相同材质的不同附魔、名称也会计入。 |
| `pickup_capacity(slot?, quantity?)` | 和手里完全一样的物品再拿 120 个，溢出多少？ | 默认取主手样本，计算储物格空位和相容堆叠的余量，采用物品与背包上限的较小值。`quantity` 取 1–1,000,000。自动拾取仍受服务端规则影响。 |
| `merge_stacks()` | 背包满了，哪些堆能合并？ | 按 `来源格→目标格` 列出顺序与移动量，估计合并前后空格数。使用 `isSimilar` 核对物品属性，按当前布局生成可行方案，不保证移动次数最少。 |
| `hotbar_plan(activity)` | 下矿前快捷栏放什么？ | `mining`、`combat` 或 `travel`。优先展示快捷栏和副手中已有的候选，再建议从背包取出。仅匹配常见材料，缺少匹配时仍可能有替代品。 |
| `supply_checklist(needs)` | 带齐 32 铁锭和 16 红石粉了吗？ | 输入 1–12 项 `{item, quantity}`，每项数量 1–1,000,000。重复材质合并，先列缺口，再列已满足项。统计储物格和副手，忽略穿戴与物品变体。 |

### 核对重复材料

`supply_checklist` 的调用示例。第一项和第三项共需 32 个铁锭。如果背包与副手有 22 个，工具将报告 `missing=10`。这是一份需求总数，后续不要再次把库存扣掉。

```json
{
  "needs": [
    {"item": "iron_ingot", "quantity": 24},
    {"item": "redstone", "quantity": 16},
    {"item": "minecraft:iron_ingot", "quantity": 8}
  ]
}
```

## 装备与附魔

技能 `enchant-lab`。可用 `inspect_item` 补看单件物品详情。比较两件物品时须选择不同的实际槽位。

| 工具与参数 | 可以这样问 | 如何解读 |
|---|---|---|
| `compare_gear(first?, second?)` | 主副手两把镐有什么区别？ | 默认主手与副手，比较耐久和附魔等级。`0` 级表示不存在；书上显示的是储存的附魔。结论还需结合任务与本服属性。 |
| `enchant_compatibility(target?, book?)` | 副手这本书能打到主手镐子上吗？ | 默认主手为目标、副手为附魔书。逐条检查适用性、已有冲突和可能升到的等级。多条候选独立判断，最终组合与费用以铁砧预览为准。 |
| `find_enchantment(enchantment, min_level?)` | 哪件装备带保护 III 以上？ | 准确资源键，例如 `minecraft:protection`，省略命名空间时默认 `minecraft`。最低等级 1–255，默认 1。区分已应用与书中储存的附魔。空结果也可能是键名拼错。 |
| `mending_queue()` | 为什么经验没有修到这把镐？ | 分开列出手持或穿戴的受损修补候选、放在背包里的受损修补物品。排除书和不可损坏物品。无法预测具体修补次序及收益。 |

`conflicts_with` 指向目标上现存的冲突附魔，`incompatible` 表示当前目标不适用，`no_upgrade` 表示本次合并预计不会升阶。等级超出服务端上限时报告 `nonstandard levels`。单件附魔组件超过 32 项时停止分析。

## 战斗与飞行

技能 `combat-kit`。涉及冷却、姿态与生命值的回答有时效性。工具读取时点与玩家看到回复的时点会有差异。

| 工具 | 可以这样问 | 如何解读 |
|---|---|---|
| `ranged_readiness()` | 带了无限弓为什么还射不出来？ | 分开列出普通箭、光灵箭、药箭、火箭，以及每把弩最多 5 个已装填投射物。已装填物与散装库存区分统计。 |
| `defense_profile()` | 现在有多少护甲和韧性，还有哪件没穿？ | 对比基础和生效的护甲、韧性、击退抗性，显示防护附魔、格挡和伤害吸收。未计算特定伤害来源的最终减免。 |
| `attack_readiness()` | 我攻击蓄满了吗？主手攻速是多少？ | 报告当前近战蓄力、冷却周期、攻击伤害与速度属性、横扫比例。暴击、目标防御和插件事件会影响最终伤害。 |
| `item_cooldowns()` | 盾牌和珍珠还有多久才能用？ | 按实际物品查询冷却，用剩余 tick 分组，按时间从短到长排列。零冷却仍可能受本服规则限制。 |
| `flight_supplies()` | 鞘翅快坏了吗，烟花里有爆炸型吗？ | 区分已穿鞘翅和备用槽位。无爆炸效果火箭按飞行时长分组，爆炸型和组件未知型另列。不能据此保证航程与着陆安全。 |

## 药效、状态与成长

技能 `player-coach`。秒数按 20 TPS 换算，低 TPS、效果刷新和插件机制都会影响实际经过时间。

| 工具与参数 | 可以这样问 | 如何解读 |
|---|---|---|
| `potion_stock()` | 身上哪瓶是迅捷？还有哪些药箭？ | 统计储物格和副手中药水、喷溅药水、滞留药水及药箭的堆叠数。显示前 12 堆，每堆前 3 项效果。读取原始效果时长，未计施用方式和自定义倍率。 |
| `effect_timeline(seconds?)` | 接下来 30 秒哪些效果会结束？ | 当前效果按到期顺序分组，另列持续与无限效果。时间窗 1–3,600 秒，默认 60。超过 64 项效果停止分析。 |
| `choose_food()` | 现在吃哪一份比较不浪费？ | 以单份为单位，优先补足饥饿，再减少溢出，再看饱和度增量，最多给 3 个候选槽位。排除已知特殊食物及带额外食用效果的候选。 |
| `hazard_status()` | 我还剩多少氧气，身上有水下呼吸吗？ | 显示气泡对应的空气 tick、燃烧、冻结、累计摔落距离与相关保护效果，剩余空气不超过四分之一时标记低值。未据此推断伤害倒计时。 |
| `movement_profile()` | 现在为什么移速和跳跃能力不同了？ | 读取移动、跨步、跳跃、重力、水中效率和安全摔落距离属性的基础值及生效值，以及当前姿态。属性不能直接换算为实际秒速。 |
| `experience_goal(level?)` | 距离 30 级还差多少经验点？ | 默认 30 级，目标 1–10,000。按 Paper 当前等级及进度换算的点数对照原版阈值。当前等级与经验点异常时停止估算。 |
| `item_history(item?)` | 我累计用坏了几把铁镐？ | 默认主手，也可指定材质。按物品读取制作、使用、损坏、捡取和丢弃统计。 |
| `mob_history(mob)` | 我打败过多少只僵尸，又被它们打败过几次？ | 传入 `zombie` 等非玩家生物 ID。提供玩家击杀该生物和被其击杀的两组统计。两类历史统计都可能被重置。 |

## 服主验证和排错

1. 用 `/pandaadmin status 玩家名` 确认对应工具有资格出现在这一回合。若修改过技能，检查 `tools` 字段与禁用清单，然后执行 `/pandaadmin reload`。
2. 准备两个普通可堆叠物品和一个同材质但不同名称的物品。`locate_stack` 应将三者计入材质总量，`merge_stacks` 不应建议把不同属性的两堆合并。
3. 将附魔书放副手，再把工具从背包换到主手。检查 `compare_gear` 和 `enchant_compatibility` 的实际槽号及附魔键。核对自定义附魔的命名空间。
4. 若某服替换了原生背包并且不再暴露标准 36 个储物格，依赖标准布局的查询会明确停止。冷却、物品组件和注册表缺失时，请在该服务器版本实际复测。
5. 离线测试通过模拟玩家与物品数据验证逻辑，不覆盖真实服务端事件、动态注册表或其他插件的自定义物品行为。

## 实现依据

- [Paper 物品数据组件](https://docs.papermc.io/paper/dev/data-component-api/)、[物品堆叠](https://jd.papermc.io/paper/26.3/org/bukkit/inventory/ItemStack.html)、[食物属性](https://jd.papermc.io/paper/26.3/io/papermc/paper/datacomponent/item/FoodProperties.html)、[药水内容](https://jd.papermc.io/paper/26.3/io/papermc/paper/datacomponent/item/PotionContents.html)。
- [附魔适用性与冲突](https://jd.papermc.io/paper/26.3/org/bukkit/enchantments/Enchantment.html)、[角色属性](https://jd.papermc.io/paper/26.3/org/bukkit/attribute/Attribute.html)、[玩家冷却](https://jd.papermc.io/paper/26.3/org/bukkit/entity/HumanEntity.html)。
- [玩家经验](https://jd.papermc.io/paper/26.3/org/bukkit/entity/Player.html)、[Paper 经验阈值实现](https://github.com/PaperMC/Paper/blob/main/paper-server/src/main/java/org/bukkit/craftbukkit/entity/CraftPlayer.java)、[分类统计](https://jd.papermc.io/paper/26.3/org/bukkit/Statistic.html)。

[返回 Wiki 首页](Home.md)
