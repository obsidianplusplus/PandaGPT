<!-- nav:top -->
<div align="right">

🌐 **简体中文** · [English](../en/Player-Insights.md) · [README](../../../README.md) · [Wiki 首页](Home.md)

</div>
<!-- /nav:top -->

# 玩家实况、收藏与生涯分析

3.7.0 新增 64 个玩家主动提问时使用的只读工具，分为 8 组。它们直接读取 Paper 提供的当前玩家状态，不需要安装第三方插件。查找已有的装备比较、药水与合并堆叠工具，请看[玩家工具手册](Player-Workbench.md)。

## 从一个实际问题开始

玩家要在下界搭二级信标，可以先问 `panda 我背包里的方块够搭两层信标吗？`。假设携带 6 个铁块、10 个铁锭和 8 个金锭，`beacon_base` 应给出 34 块目标，现缺 28 块。如果允许合成，铁锭够做 1 个铁块，金锭不足一组 9 个，缺口降为 27 块。继续问 `panda 拿出 5 个铁块但至少留 2 个，在哪几格取？`，`withdraw_plan` 会按未操作过的实际库存计算，建议取 4 块并报告差 1 块。插件不会移动物品，也不会自动合成。

## 使用范围

- 使用 `panda 功能 insight-kit` 浏览示例。玩家直接发送自然语言即可。技能由 `panda.agent.disabled_skills` 单独控制，修改后用 `/pandaadmin reload`。全部查询要求 `pandagpt.use`、本人在线且会话 UUID 一致，不在后台主动回合中调用。
- 14 个工具另受 `panda.environment_awareness.enabled` 控制，包括整组 `insight-world`、`regen_diagnosis`、`fall_exposure`、`warden_alarm`、`locator_bounds`、`render_budget` 和 `recipe_unlock`。关闭后不会在当前可用目录中出现。
- `slot` 使用 Panda 槽号。省略或 0 表示当前主手，1–9 为快捷栏，10–36 为主背包，37 为副手，38–41 为头、胸、腿、脚。统计库存时不会额外重复主手。库存规划只查 36 格，备料按储物格加副手统计，穿戴物品按工具说明纳入。
- 表中 `?` 表示可选参数，`—` 表示无需参数。数值为整数，范围包含两端。带参数的工具可在[工具索引](Tool-Reference.md)核对类型。结果按 3800 个 Java 字符上限控制，超过时整条拒绝。工具不会把失败、缺数据或不可读属性解释为 0。
- 数据是一次读取时的快照。物品组件检查会在物品说明隐藏相关组件时停止，不访问物品自定义存储、书页正文、地图地形、已放置容器或他人的背包。结果会作为证据交给配置的模型。升级前请按服规决定要启用的技能。

## 背包布局和随身容器 · `insight-pack`

| 工具 | 参数 | 聊天示例 | 读数与限制 |
|---|---|---|---|
| `pack_density` | — | panda 哪些材料占了我最多的格子？ | 分别统计快捷栏、主背包占用与单件格，列出占格前 8 种材质。 |
| `stack_conflicts` | `item` | panda 为什么背包里的圆石不能放在一起？ | 按材质筛选，再用 isSimilar 分组，返回相似槽号。同组仍受堆叠上限影响。 |
| `withdraw_plan` | `item, amount, reserve?` | panda 留 20 个铁锭，另外拿 40 个应该从哪几格取？ | 按大堆优先选取，amount 为 1–1000000，reserve 为 0–1000000，默认 0。同材质自定义物品需人工核对。 |
| `quick_refill` | — | panda 快捷栏的物品怎么从背包补满？ | 从第 10–36 格向快捷栏相容的非空格左到右分配。数量共享，按背包与物品较小的上限计算。 |
| `cargo_sort` | `order?` | panda 快捷栏不动，背包按数量排如何摆放？ | material 默认按材质名，amount 按数量降序。返回目标第 10 格起对应的原槽号，末尾留空。不要逐条当成交换操作。 |
| `bundle_manifest` | `slot?` | panda 这只收纳袋里各种物品各有多少？ | 读取束口袋的非空条目与单位总数，最多查看 256 个条目并列前 32 种材质，不计算重量。 |
| `box_manifest` | `slot?` | panda 我手里的潜影盒装了哪些材料？ | 统计随身容器组件，不读取已放置的箱子、不生成战利品。最多 256 条，列前 32 种材质。 |
| `palette_coverage` | `family` | panda 想收集全套羊毛还缺哪些颜色？ | 统计 16 色、短缺颜色及完整套数。支持 wool、concrete、concrete_powder、stained_glass、terracotta、carpet、dye、banner、bed。 |

## 设施备料与救命物品 · `insight-kit`

以下按标准材料和配方估算，配方包和特殊物品可能改变结果。信标累积用量为 9、34、83、164 块。下界门不计角块时用量为 `2 × (内宽 + 内高)`，全框架另加 4 块。酿造只计算燃料，烈焰粉还可能作为原料。

| 工具 | 参数 | 聊天示例 | 读数与限制 |
|---|---|---|---|
| `beacon_base` | `tiers?` | panda 我的矿物方块够搭四层信标底座吗？ | 单信标 1–4 层，默认 4。逐层累计奇数边长平方，五种矿物各按 9 件压成一块。激活支付与天窗另算。 |
| `conduit_frame` | — | panda 我离潮涌核心的最小框架和满框架差多少海晶石？ | 合计三种海晶石和海晶灯，对比 16 和 42 格目标。另算制作一个核心还差的壳和海洋之心。水与位置未检测。 |
| `library_budget` | `shelves?` | panda 做 15 个书架还差多少纸、皮革和木板？ | 目标 1–64，默认 15。先扣已有普通书架和书，再按每架 6 板、3 书，每书 3 纸、1 皮革计算。 |
| `brewing_charge` | `bottles, steps?` | panda 酿造 12 瓶药水，每批三步要几份烈焰粉作燃料？ | 1–10000 瓶同配方，每批最多 3 瓶。steps 为 1–16，默认 2。每份粉按 20 次操作，棒按两份粉。假定燃料槽为空，原料另算。 |
| `portal_supply` | `width?, height?` | panda 内径 4×5 的下界门，我的黑曜石够吗，能点火吗？ | 内宽 2–21，内高 3–21，默认 2×3。对比有无四角两种缺口。排除哭泣黑曜石，不验证点火位置或耐久。 |
| `eye_supply` | `filled?, reserve?` | panda 末地门已填 3 个眼，再留两个备用，材料够吗？ | filled 为已填 0–12 个，reserve 为备用 0–256 个，均默认 0。先扣现有眼，再比较珍珠、粉和棒的联合缺口。 |
| `armor_kit` | `tier` | panda 铁甲还缺哪件，有几套备用的？ | 按 leather、chainmail、copper、iron、golden、diamond 或 netherite 检查四个穿戴槽与备用件。只看材质。 |
| `lifesaver_stock` | — | panda 我手上真的拿着能保命的图腾吗，还有几个备用？ | 按死亡保护组件识别，单独列出手持槽和储备槽。无法保证免死。 |

## 工具与装备组件 · `insight-components`

| 工具 | 参数 | 聊天示例 | 读数与限制 |
|---|---|---|---|
| `mining_component` | `slot?` | panda 这把工具的基础挖掘速度和采集规则怎样？ | 列默认速度、每方块损耗、创造模式破坏开关及前 8 条规则的覆盖数、速度和掉落标记。未测试目标方块。 |
| `weapon_traits` | `slot?` | panda 这把长矛的冲刺攻击和穿透参数是什么？ | 汇总物品的攻击距离覆盖、格挡禁用时长、动能冷却和击退下马效果。仅读实际存在的组件。 |
| `guard_rules` | `slot?` | panda 这面盾格挡要多久生效，角度多大？ | 报告启动秒数、冷却倍率和前 8 条防护规则的水平角、基础值与系数。不预测实际减伤。 |
| `equip_fit` | `slot?` | panda 这件装备穿在哪，能由发射器装备吗？ | 核对装备槽、玩家类型、切换、发射器和剪刀标志。诅咒和插件权限另查。 |
| `repair_inputs` | `slot?` | panda 这件装备用什么材料修理，之前的铁砧惩罚是多少？ | 报告前 12 个可修理材料 ID 与物品的修复成本组件。实际价格以铁砧为准。 |
| `modifier_list` | `slot?` | panda 手上这把武器在哪些槽位有属性加成？ | 读取前 12 个属性修饰项、运算、数值与槽位组。不能直接相加推断最终面板。 |
| `enchant_profile` | — | panda 我带的哪些物品基础附魔能力较高？ | 查看含穿戴位的 41 格，按基础值降序给前 16 个样本，附带历史修复成本。已有附魔物品可能无法上台。 |
| `consume_profile` | `slot?` | panda 吃手里这件东西需要多久，会剩容器吗？ | 读取耗时、动画、可选饱食值、冷却和返还物。只计附加效果条数，不实际使用。 |

## 收藏品与外观设计 · `insight-collection`

| 工具 | 参数 | 聊天示例 | 读数与限制 |
|---|---|---|---|
| `banner_design` | `slot?` | panda 这个旗帜的底色和图案叠放顺序是什么？ | 按从底层到上层的组件顺序，给前 16 个颜色和图案键。无独立底色时给材质。 |
| `armor_trims` | — | panda 我带了哪些锻造纹饰，分别用的什么材料？ | 扫描佩戴和储备位，给出不同纹样数并列前 20 件的槽号、纹样与材质键。 |
| `pot_motifs` | `slot?` | panda 这只饰纹陶罐四个面各是什么陶片？ | 按组件前、后、左、右列出四种面材，不推断落地方向。 |
| `book_copy` | `slot?` | panda 这本书是第几代，还能复制吗？ | 区分草稿与成书。只返回页数、代次与普通复制条件，绝不读取作者或书页正文。 |
| `model_layers` | `slot?` | panda 自定义物品模型的颜色和浮点参数有几项？ | 返回物品模型键及浮点、布尔、文本、颜色参数条数。无原始字符串、贴图和玩家皮肤。 |
| `firework_palette` | `slot?` | panda 这枚烟花的形状、配色和渐变怎么搭配的？ | 烟火之星或火箭的前 6 个效果，每类颜色最多 8 项，显示 RGB、闪烁与拖尾。 |
| `map_copies` | — | panda 我带的几张地图其实是同一张的副本？ | 按共享地图 ID 分组，计算独立 ID 数及多余副本。不会读取坐标、标记和地形。 |
| `disc_library` | — | panda 我有几张不同的唱片，每张听一次共多久？ | 按曲目键去重，统计每首一次的总秒数并列前 20 项数量，只读取元数据。 |

## 人物状态排查 · `insight-vitals`

| 工具 | 参数 | 聊天示例 | 读数与限制 |
|---|---|---|---|
| `regen_diagnosis` | — | panda 饱食度看着还行，为什么我不自动回血？ | 对比生命上限、饥饿与饱和度、消耗值、两种回复间隔和世界规则。标准生存以 18 饥饿点作参考。 |
| `reach_check` | `distance?` | panda 离我 5 格的方块和实体都在交互距离内吗？ | 读取方块与实体交互距离属性。可给 0–1024 整格距离比较余量，不检查遮挡或物品覆盖。 |
| `fall_exposure` | `drop?` | panda 从 8 格高掉落超出我的安全距离多少？ | 对比当前累计坠落距离或指定 0–4096 格与安全距离属性，给出重力、倍率和伤害规则。无法保证落地安全。 |
| `hurt_window` | — | panda 我刚挨打的受伤保护还剩几刻，身上有几支箭？ | 查看受击冷却、通常上限、上次伤害值、箭与蜂刺计数。不读取伤害来源，不保证免伤。 |
| `use_progress` | — | panda 我现在举着什么，持续使用了多久？ | 显示主动使用的手、材质、已用和剩余刻、格挡与激流状态。使用时长不等于蓄满时间。 |
| `pose_fit` | `width?, height?` | panda 按当前姿态能过宽 16 高 24 个十六分之一格的洞吗？ | 宽高单位为 1/16 格，各 1–4096，默认 16×32。对比当前碰撞箱和余量，未扫描实际碰撞或姿态变化。 |
| `warden_alarm` | — | panda 我的监守者警告等级和冷却怎么样？ | 查看本人警告等级、警告冷却、经过时间和生成规则。无法确认附近有无尖啸体或监守者。 |
| `underwater_work` | — | panda 我在水下为什么挖得特别慢？ | 联合水下与游泳状态、呼吸、氧气、水中移动、挖掘效率和破坏速度属性。未计算特定方块时间。 |
| `locator_bounds` | — | panda 定位栏为什么看不到人，我收发范围各多少？ | 核对世界开关、本人的发射与接收范围及潜行状态。没有任何其他玩家位置，仍受装备和过滤规则影响。 |
| `render_budget` | — | panda 我的客户端和服务端视距差多少，实际收到多少区块？ | 列客户端视距、个人服务端视距、模拟距离和已发送区块数量。并非帧率或延迟检测。 |

## 世界规则与行为诊断 · `insight-world`

计时统一使用游戏刻，正常 20 TPS 时每秒约 20 刻。区域保护、事件监听器或服务器配置可以改变实际行为。

| 工具 | 参数 | 聊天示例 | 读数与限制 |
|---|---|---|---|
| `respawn_policy` | — | panda 我死后会保留背包吗，重生和珍珠有什么规则？ | 核对保留物品、立即重生、珍珠、聊天死亡提示、重生半径及生物原谅规则。 |
| `blast_policy` | — | panda TNT 和生物爆炸的掉落衰减一样吗？ | 分开列出三类爆炸的掉落衰减及 TNT、生物破坏、方块掉落开关。 |
| `farm_limits` | — | panda 农场效率不正常，这里的随机刻和挤压上限是多少？ | 核对随机刻、藤蔓扩散、水岩浆源转换、挤压限制、生物破坏和模拟距离。 |
| `portal_wait` | — | panda 下界门怎么进不去，我有传送冷却吗？ | 对照当前模式、个人冷却、创造和常规进入延迟及世界允许开关。没有查找目标世界。 |
| `spawn_policy` | — | panda 刷怪塔没产出，是刷怪或掉落被关了吗？ | 联合难度、本人是否参与刷怪、生成总开关、怪物、刷怪笼与两类掉落。未扫描亮度或生物上限。 |
| `weather_cycle` | — | panda 天气会自己变化吗，我看到的天气是否被单独改过？ | 报告天气推进开关、暴雨雷暴、天气与雷暴计时和强制放晴剩余计数，再比对个人天气。 |
| `sleep_vote` | `eligible` | panda 这个世界有 7 人参与睡眠投票，需要几人上床？ | 输入 1–100000 名符合条件的玩家，按比例向上取整且至少 1 人。另查床、旁观、个人忽略和睡眠状态，不枚举玩家。 |
| `damage_rules` | — | panda 这里有溺水、冻伤、虚空和火焰伤害吗？ | 列出火焰、冰冻、溺水、坠落、PvP、虚空及火焰蔓延半径设置，不能证明当前位置安全。 |

## 生涯统计分析 · `insight-records`

| 工具 | 参数 | 聊天示例 | 读数与限制 |
|---|---|---|---|
| `transport_mix` | — | panda 哪种坐骑和载具带我走得最远？ | 8 类坐骑、交通和滑翔累计厘米除以 100 换算为米，按距离排列，不含步行。 |
| `station_history` | — | panda 哪些工作站我用得最多？ | 对 13 类工作站的交互次数排序。打开工作站不等于产出。 |
| `raid_ledger` | — | panda 我参与获胜和触发的袭击各有几次？ | 分开记录袭击获胜、触发和敲钟次数。可能参与他人触发的袭击，不计算胜率。 |
| `damage_ledger` | — | panda 我的盾牌格挡、吸收和抗性累计抵消了多少伤害？ | 并列 7 种原始伤害计数。计数可能重叠，不求总和，不以爱心为单位。 |
| `trade_conversion` | — | panda 平均每次和村民交谈会交易几次？ | 累计交易除以交谈，分母为 0 返回未定义。单次可能多笔交易。 |
| `harvest_profile` | — | panda 合并深层矿石以后我挖得最多的是哪种矿？ | 按跟踪矿物合并普通和深层变种，单列深层总量。下界矿石分开统计，无法推出实际掉落。 |
| `milestone_gap` | `metric, goal` | panda 距离累计钓到 500 条鱼还差多少？ | 目标间隔 1–10 亿，给出差额、完整轮数和下一整数倍。metric 可选 jumps、breeding、fish、trades、raid_wins、enchantments、kills、targets、records、flower_pots。 |
| `survival_streak` | — | panda 我多久没死、多久没休息过了？ | 比较死亡后经过、休息后经过和累计游玩刻数，分开普通床和草床睡眠次数。无法据此断言幻翼出现。 |

## 进度关系与配方解锁 · `insight-advancement`

只读取 `minecraft` 命名空间、带有公开显示信息且没有隐藏标志的进度。进度树、最近解锁和挑战汇总前最多遍历 3072 条注册记录，查看 256 项公开进度。`partial=true` 时只能描述已采样的部分，不能宣称全服完成率。进度父子链接代表界面层级。使用原版资源键，缺少命名空间时默认 `minecraft`。

| 工具 | 参数 | 聊天示例 | 读数与限制 |
|---|---|---|---|
| `advancement_branches` | — | panda 我每条进度树分别完成了多少？ | 按根进度汇总已完成和可见数量，最多 16 组。遇到隐藏根归到其他。 |
| `recent_unlocks` | `limit?` | panda 最近完成的 5 个进度是哪几个？ | 默认 5 个，可选 1–12。按最后达成条件的时间降序，不输出日期。最后条件可能迟于首次完成，超过 128 个已达成条件的记录跳过。 |
| `criterion_groups` | `id` | panda story/mine_stone 的完成条件有几组，哪些可任选？ | 按每组至少一个条件计算。最多 256 组、合计 512 选项和 256 条已完成条件。示例最多 6 组，每组前 5 个安全 ID。 |
| `advancement_tree` | `id` | panda story/mine_stone 在进度树的哪个位置，后面接什么？ | 向上含自身最多 12 层，检查前 48 个子节点展示最多 12 个。遇到不可公开节点时中止该上溯路径。 |
| `challenge_totals` | — | panda 普通进度、目标、挑战分别完成多少，还有哪些挑战？ | 按界面类型分组，另给最多 6 个未完成挑战 ID，仅统计所扫描的公开进度。 |
| `recipe_unlock` | `recipe` | panda 工作台配方 minecraft:crafting_table 在我的配方书里解锁了吗？ | 精确查询原版命名空间配方、个人发现状态与受限合成规则。未验证材料和工作站。 |

## 服主验收

1. 用普通玩家执行本页的二级信标场景。核对读数后切换主手和副手再查，确认主手没有重复计入。
2. 放入名称不同的同材质物品，检查 `stack_conflicts` 的相似组和 `quick_refill` 的分配量。把物品移走后重新询问。即使余额不足也不能发生转移。
3. 对照铁砧或装备说明，检查 `repair_inputs` 与 `modifier_list`。隐藏组件时应报告不可查。打开世界规则开关前后检查 `sleep_vote` 是否按预期出现或消失。
4. 以 7 名符合条件的玩家、50% 睡眠比例为例，应需要 4 人。比例大于 100% 会显示按人数无法满足。执行 `panda 功能 insight-advancement`，选择自己的公开进度核对条件分组。

## 接口与进一步阅读

[Paper 26.3 DataComponentTypes](https://jd.papermc.io/paper/26.3/io/papermc/paper/datacomponent/DataComponentTypes.html) · [Player](https://jd.papermc.io/paper/26.3/org/bukkit/entity/Player.html) · [GameRules](https://jd.papermc.io/paper/26.3/org/bukkit/GameRules.html) · [Statistic](https://jd.papermc.io/paper/26.3/org/bukkit/Statistic.html) · [AdvancementRequirement](https://jd.papermc.io/paper/26.3/org/bukkit/advancement/AdvancementRequirement.html) · [Minecraft · Blaze Powder](https://www.minecraft.net/ja-jp/article/taking-inventory--blaze-powder) · [Minecraft · Stronghold](https://www.minecraft.net/en-us/article/stronghold)

[权限管理](Permissions-and-Admin.md) · [Wiki 首页](Home.md)
