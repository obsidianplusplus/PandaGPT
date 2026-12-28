<!-- nav:top -->
<div align="right">

🌐 **简体中文** · [English](../en/Expansion-Plugins.md) · 📖 [README](../../../README.md) · 🏠 [Wiki 首页](Home.md)

</div>
<!-- /nav:top -->

# 通过 PlaceholderAPI 读取插件数据

**22 个可选集成，53 个只读工具。** 玩家可以问自己的副本进度、宠物状态、积分缺口或竞技成绩。服务器负载、正在游玩的总人数等是汇总数据，表中仅列出允许读取的字段。

## 服主部署与验收

1. 在运行 PandaGPT 的同一个 Paper 后端安装目标插件、它所需的依赖项和 [PlaceholderAPI](https://wiki.placeholderapi.com/)。只安装在代理服务器上的插件无法被后端直接识别。
2. 确认目标插件成功启用，并使用下表中的 Bukkit 名称。运行 `/papi list` 检查扩展标识。若插件自带扩展，请先检查它的配置。对于独立扩展，请按上游说明安装兼容版本并重新加载。不要重复注册同名扩展。
3. 新增或更新插件 JAR 后完整重启。若扩展在 PandaGPT 之后才注册，待它就绪后执行 `/pandaadmin reload`。用 `/pandaadmin integrations` 检查全局状态，再执行 `/pandaadmin integrations 玩家名` 核对指定在线玩家。
4. 玩家需要 `pandagpt.use` 和 `pandagpt.pluginstats`，后者默认仅 OP。它允许访问全部已启用的本页工具，范围包含个人数据和服务端汇总指标。先用普通测试账号验证授权前后的差异，再决定是否开放。工具只用于玩家主动提问。返回值可能随本轮对话发给所选模型服务商。
5. 验收例子。在测试服用已授权账号执行 `/papi parse me %bw1058_stats_wins%` 并与游戏内统计对照。随后发送 `panda 功能 BedWars1058`，选择胜率示例并发送。若胜 3 场、共 8 场，胜率为 37.5%。撤销 `pandagpt.pluginstats` 后重新打开目录，相关工具应消失。

### 配置分层

将示例合并到现有配置中，不要覆盖已有列表。下面禁用 Plan 和 spark 集成，单独隐藏 MyPet 技能并额外拦截处罚记录。

```yaml
panda:
  integrations:
    disabled: [plan, spark]
    placeholder_denylist: [ip, address, password, token, email, uuid, punishment_count]
  agent:
    disabled_skills: [mypet]
```

- `panda.integrations.disabled` 增加 `placeholders` 可整体停用本页的桥接。只需禁用一组工具时使用表中的小写 ID。`panda.agent.disabled_skills` 只影响技能开放。
- `pandagpt.pluginstats` 控制本页专用工具。通用 `resolve_placeholders` 会拒绝本页 22 个受管扩展前缀，即使对应集成或技能已关闭。要进一步限制某个字段，可把变量名片段加入拒绝列表，并检查其他插件是否也提供同类数据。
- 解析前会检查所有目标变量。任一完整变量名命中拒绝片段，整项工具都不可用，即使仅需部分结果。拒绝列表忽略大小写，按子串匹配。
- 每个工具读取 1 至 4 个固定变量，针对当前玩家或服务器总量。调用方不能附加账号、坐标、命令或自定义占位符。除三个预算工具外均无参数。预算要求明确的整数单价 `unit_price`，范围 1 至 999999999。单价只参与本地运算，不会传给第三方。预算不含税、折扣、库存和限购，也不会消费货币。
- 解析使用 Bukkit 主线程。上游扩展的同步查询成本由插件和存储后端决定，生产环境请先在低负载时验证响应时间。工具拦截已停用、已替换或撤销授权的来源。对于异常、格式变化、残余占位符和冷缓存返回，先排查扩展，不把失败解释为零。

## 读数规则与版本差异

- 比率保留最多四位小数，常规四舍五入。分母为零时返回 `undefined_zero_denominator`。若当前值大于明确的总量，视为数据冲突。刷新可能跨越多次插件事件，这些值并非事务快照。
- `spark` 的星号表示展示值被目标 TPS 截断。差值使用显示值，保留 `capped` 标记。刻时长的四段格式依次为最小值、中位数、P95、最大值。跨窗口差值按短期减长期计算，单位为毫秒。只内置了分析功能、未注册名为 `spark` 的 Bukkit 插件时，这个适配器不会启用。
- [Plan 的缓存说明](https://github.com/plan-player-analytics/Plan/wiki/PlaceholderAPI)指出，主线程首次读取可能先填充缓存。稍后再问，可通过历史均值对比近期变化。延迟支持 `ms` 后缀。活动与挂机时长均保留原始值。最近会话可能包含当前进行中的会话。
- `ScreamingBedWars` 要求 Bukkit 注册名与表格一致。仅注册为 `BedWars` 的旧版不匹配。`BedWars1058` 使用另一组扩展。`CombatLogX` 需启用其 PlaceholderAPI 兼容扩展。`DungeonsXL` 的组、本局和楼层查询要求玩家位于对应上下文。
- `Autorank` 只报告插件返回的非空路径名称。无返回的类别保持未知。`MyPet` 需要可用宠物。`BasicQuests` 按一开始编号，空队列只返回数量，避免访问不存在的第一项。标签会去除常见颜色码，拒绝过长、跨行或疑似隐私内容。
- 数值采用非负的普通十进制格式。货币符号、千位分隔或文字状态混入数值时可能无法解析。自定义状态仅作为标签呈现。确认服务端插件实际版本和原生授权，插件命令权限不会自动替代此处的权限检查。

## 工具和字段清单

每节列出插件名、集成 ID、扩展标识和上游依据。源码链接固定到核验时的提交。占位符按本版实际读取顺序列出。兼容核验使用公开契约与本地 API 替身，不能证明任意第三方版本或所有组合都已实服联调。

## AdvancedAchievements

集成 ID `advancedachievements` · 扩展 `aach` · [上游源码 · 4540c3b7](https://github.com/LucidAPs/AdvancedAchievements/blob/4540c3b76fba1856f3677144924b60c28dcad2b6/advanced-achievements-plugin/src/main/java/com/hm/achievement/placeholder/AchievementPlaceholderHook.java) · [PAPI](https://wiki.placeholderapi.com/users/placeholder-list/minecraft/#advanced-achievements)

| 工具与固定字段 | 用法和限制 | 对话示例 |
|---|---|---|
| `aach_collection`<br>`%aach_achievements%`<br>`%aach_total_achievements%` | 已解锁数与总数，计算差额及完成百分比。隐藏或已停用的成就以插件统计为准。 | panda 我的 AdvancedAchievements 成就还有几项没解锁？ |
| `aach_workshop`<br>`%aach_smelting%`<br>`%aach_brewing%`<br>`%aach_enchantments%`<br>`%aach_anvilsused%` | 并列熔炼、酿造、附魔和铁砧计数。不同活动不直接相加。 | panda 帮我核对 AdvancedAchievements 的熔炼、酿造、附魔和铁砧次数 |
| `aach_travel`<br>`%aach_distancefoot%`<br>`%aach_distanceboat%`<br>`%aach_distancehorse%`<br>`%aach_distancegliding%` | 步行、乘船、骑马和滑翔的插件距离计数。保留插件单位。 | panda 我的 AdvancedAchievements 各种出行距离记录是多少？ |

## ajParkour

集成 ID `ajparkour` · 扩展 `ajpk` · [上游源码 · cbb38ee2](https://github.com/ajgeiss0702/ajParkour/blob/cbb38ee2c5d73632fb2848398aa74b2b3e5d99bc/src/main/java/us/ajg0702/parkour/Placeholders.java) · [插件文档](https://wiki.ajg0702.us/ajParkour/setup/placeholders/) · [PAPI](https://wiki.placeholderapi.com/users/placeholder-list/minecraft/#ajparkour)

| 工具与固定字段 | 用法和限制 | 对话示例 |
|---|---|---|
| `ajpk_record`<br>`%ajpk_current%`<br>`%ajpk_stats_highscore%` | 当前分数和不限区域的个人最高分。计算严格超过纪录所需分数，当前零分也可能未在跑。 | panda ajParkour 我这次还要跳多少下破个人纪录？ |
| `ajpk_traffic`<br>`%ajpk_jumping%` | 全服当前参与人数。此数值不能判断本人是否正在跑酷。 | panda 现在有多少人正在玩 ajParkour？ |

## AlonsoLevels

集成 ID `alonsolevels` · 扩展 `alonsolevels` · [插件文档](https://github.com/AlonsoAliaga/AlonsoLevels/wiki/Placeholders) · [PAPI](https://wiki.placeholderapi.com/users/placeholder-list/minecraft/#alonsolevels)

| 工具与固定字段 | 用法和限制 | 对话示例 |
|---|---|---|
| `alonso_profile`<br>`%alonsolevels_level%`<br>`%alonsolevels_experience%` | 返回插件等级与经验原值。与原版附魔等级分开报告。 | panda 我的 AlonsoLevels 等级和累计经验各是多少？ |
| `alonso_progress`<br>`%alonsolevels_progress_percent%`<br>`%alonsolevels_experience_to_level_up%` | 读取当前等级的进度百分比和升级所需剩余经验。满级提示文本不参与计算。 | panda 我在 AlonsoLevels 这一级走了多少，还差多少升级？ |

## Autorank

集成 ID `autorank` · 扩展 `autorank` · [上游源码 · 7b579e2f](https://github.com/Staartvin/Autorank-2/blob/7b579e2fd30da32e57f9fc7867729b4ffd49bd5b/src/me/armar/plugins/autorank/placeholders/AutorankPlaceholder.java) · [PAPI](https://wiki.placeholderapi.com/users/placeholder-list/minecraft/#autorank)

| 工具与固定字段 | 用法和限制 | 对话示例 |
|---|---|---|
| `autorank_paths`<br>`%autorank_active_paths%`<br>`%autorank_eligible_paths%`<br>`%autorank_completed_paths%` | 并列当前、可选和已完成的晋级路线。未返回名称的分类保持未知。不会开启路线。 | panda 我的 Autorank 哪些晋级路线在进行，哪些满足开启条件？ |

## BasicQuests

集成 ID `basicquests` · 扩展 `bquests` · [上游源码 · d1fccd09](https://github.com/Tonnanto/BasicQuests/blob/d1fccd099cbb00cd345ac3a58a435f05cb672791/src/main/java/de/stamme/basicquests/util/QuestsPlaceholderExpansion.java) · [PAPI](https://wiki.placeholderapi.com/users/placeholder-list/minecraft/#basicquests)

| 工具与固定字段 | 用法和限制 | 对话示例 |
|---|---|---|
| `bquests_queue`<br>`%bquests_count%`<br>`%bquests_completed%` | 现有任务总数与历史完成次数。完成次数可包含重复任务。 | panda BasicQuests 我有几项任务，还完成过多少项？ |
| `bquests_first`<br>`%bquests_count%`<br>`%bquests_1_title%`<br>`%bquests_1_progress%`<br>`%bquests_1_left%` | 先检查队列非空，再读取第一项的标题、进度和剩余动作。只读第一项，无奖励领取。 | panda BasicQuests 第一项任务还要做多少？ |

## BeautyQuests

集成 ID `beautyquests` · 扩展 `beautyquests` · [上游源码 · 8760c544](https://github.com/SkytAsul/BeautyQuests/blob/8760c5447ed1142911b25955b70f635da50e9bf3/integrations/src/main/java/fr/skytasul/quests/integrations/placeholders/QuestsPlaceholders.java) · [PAPI](https://wiki.placeholderapi.com/users/placeholder-list/minecraft/#beautyquests)

| 工具与固定字段 | 用法和限制 | 对话示例 |
|---|---|---|
| `beauty_coverage`<br>`%beautyquests_player_finished_amount%`<br>`%beautyquests_total_amount%`<br>`%beautyquests_player_inprogress_amount%` | 至少完成一次的任务数、目录大小和进行中数量。目录可能含锁定任务。 | panda BeautyQuests 里我做过哪些比例的任务，还有几个进行中？ |
| `beauty_replays`<br>`%beautyquests_player_finished_total_amount%`<br>`%beautyquests_player_finished_amount%` | 用累计完成次数减去至少完成一次的任务数，得到重复完成次数。 | panda BeautyQuests 里我重复完成了多少次任务？ |

## BedWars1058

集成 ID `bedwars1058` · 扩展 `bw1058` · [上游源码 · ef1d19c4](https://github.com/andrei1058/BedWars1058/blob/ef1d19c4d5d4e8d01b135b645cb5d58f183b341d/bedwars-plugin/src/main/java/com/andrei1058/bedwars/support/papi/PAPISupport.java) · [PAPI](https://wiki.placeholderapi.com/users/placeholder-list/minecraft/#bedwars1058)

| 工具与固定字段 | 用法和限制 | 对话示例 |
|---|---|---|
| `bw1058_winrate`<br>`%bw1058_stats_wins%`<br>`%bw1058_stats_gamesplayed%`<br>`%bw1058_stats_losses%` | 以所有已记录对局为分母计算胜率，同时列出胜负场数。 | panda BedWars1058 我的总场次和胜率是多少？ |
| `bw1058_final_ratio`<br>`%bw1058_stats_finalkills%`<br>`%bw1058_stats_finaldeaths%` | 最终击杀除以最终死亡，与普通击杀分开。死亡为零时比率无定义。 | panda 我在 BedWars1058 的最终击杀死亡比怎么样？ |
| `bw1058_objectives`<br>`%bw1058_stats_bedsdestroyed%`<br>`%bw1058_stats_gamesplayed%` | 本人累计拆床数除以记录场次。该比率允许超过一。 | panda BedWars1058 我平均每场拆几张床？ |
| `bw1058_occupancy`<br>`%bw1058_current_playing%`<br>`%bw1058_current_arenas%` | 当前游玩人数与竞技场数的平均值，单个房间的人数可能不同。 | panda BedWars1058 现在全服有多少人在玩，平均每张地图几人？ |

## CombatLogX

集成 ID `combatlogx` · 扩展 `combatlogx` · [插件文档](https://github.com/SirBlobman/CombatLogX/blob/main/expansion/compatibility/PlaceholderAPI/README.MD) · [PAPI](https://wiki.placeholderapi.com/users/placeholder-list/minecraft/#combatlogx)

| 工具与固定字段 | 用法和限制 | 对话示例 |
|---|---|---|
| `combatlogx_tag`<br>`%combatlogx_in_combat%`<br>`%combatlogx_time_left%` | 本人战斗标记显示文本和剩余秒数。其他插件仍可能限制下线或使用指令。 | panda CombatLogX 我的战斗标记还剩几秒？ |
| `combatlogx_penalties`<br>`%combatlogx_punishment_count%` | 本人累计战斗退出罚次，不读取其他玩家记录。 | panda CombatLogX 记录了我几次战斗退出处罚？ |

## DeluxeCombat

集成 ID `deluxecombat` · 扩展 `deluxecombat` · [插件文档](https://deluxecombat.com/wiki/placeholders) · [PAPI](https://wiki.placeholderapi.com/users/placeholder-list/minecraft/#deluxecombat)

| 工具与固定字段 | 用法和限制 | 对话示例 |
|---|---|---|
| `deluxe_rating`<br>`%deluxecombat_ranking_rank%`<br>`%deluxecombat_ranking_points%` | 插件排名标签与分数，名次变化取决于排行榜刷新。 | panda 我的 DeluxeCombat 排位和积分是多少？ |
| `deluxe_kdr`<br>`%deluxecombat_ranking_kills%`<br>`%deluxecombat_ranking_deaths%` | 根据排名系统记录的击杀数和死亡数计算比值。 | panda 算一下我的 DeluxeCombat 击杀死亡比 |
| `deluxe_streak`<br>`%deluxecombat_ranking_streak%`<br>`%deluxecombat_ranking_maxstreak%` | 按当前连杀和历史最高纪录计算刷新纪录需要的额外击杀。 | panda DeluxeCombat 我再连杀几次就能破纪录？ |

## DungeonsXL

集成 ID `dungeonsxl` · 扩展 `dxl` · [上游源码 · 282fd58e](https://github.com/DRE2N/DungeonsXL/blob/282fd58e2f69899a627eb03c6cdc9c2a4f45f627/core/src/main/java/de/erethon/dungeonsxl/util/PlaceholderUtil.java) · [PAPI](https://wiki.placeholderapi.com/users/placeholder-list/minecraft/#dungeonsxl)

| 工具与固定字段 | 用法和限制 | 对话示例 |
|---|---|---|
| `dxl_party`<br>`%dxl_group_player_count%`<br>`%dxl_game_player_count%`<br>`%dxl_floor_player_count%` | 本人小组、本局和当前楼层人数分别统计。未进入相应范围时数据可能不可用。 | panda DungeonsXL 我的组、小队副本和当前层各有几人？ |
| `dxl_instances`<br>`%dxl_global_dungeon_count%`<br>`%dxl_global_instance_count%` | 全服注册副本数与实例缓存数，不据此推断可用入场位置。 | panda DungeonsXL 注册了几座副本，现在缓存几份实例？ |

## MobHunting

集成 ID `mobhunting` · 扩展 `mobhunting` · [上游源码 · 95610e8b](https://github.com/Rocologo/MobHunting/blob/95610e8bbe06a8730545ec8c430d6907af01013f/src/one/lindegaard/MobHunting/placeholder/MobHuntingPlaceholderExpansion.java) · [PAPI](https://wiki.placeholderapi.com/users/placeholder-list/minecraft/#mobhunting)

| 工具与固定字段 | 用法和限制 | 对话示例 |
|---|---|---|
| `hunting_profile`<br>`%mobhunting_total_kills%`<br>`%mobhunting_rank%` | 本人击杀数和上次榜单更新后的排名，可能存在缓存延迟。 | panda 我的 MobHunting 猎杀次数和排名是多少？ |
| `hunting_budget` (`unit_price`)<br>`%mobhunting_balance%` | 按本人插件奖励余额及给定单价估算件数和余款，使用背包货币的服务器应核对 BagOfGold 配置。 | panda 以每件 25 金币计算，我的 MobHunting 钱袋够买几件？ |

## MyPet

集成 ID `mypet` · 扩展 `mypet` · [上游源码 · 006206af](https://github.com/MyPetOrg/MyPet/blob/006206af50a71cd59c614361413743fdc6431776/plugin/src/main/java/de/Keyle/MyPet/util/hooks/PlaceholderApiHook.java) · [PAPI](https://wiki.placeholderapi.com/users/placeholder-list/minecraft/#mypet)

| 工具与固定字段 | 用法和限制 | 对话示例 |
|---|---|---|
| `mypet_growth`<br>`%mypet_type%`<br>`%mypet_level%`<br>`%mypet_exp%` | 当前宠物的种类、等级和经验值，不展示宠物 UUID。 | panda MyPet 我现在这只宠物几级了，有多少经验？ |
| `mypet_health`<br>`%mypet_health%`<br>`%mypet_health_max%`<br>`%mypet_saturation%` | 根据当前与最大生命计算缺口、健康比例，同时显示饱食度原值。 | panda MyPet 宠物还缺多少血，饱食度如何？ |

## Parkour

集成 ID `parkour` · 扩展 `parkour` · [上游源码 · 4867f7d7](https://github.com/A5H73Y/Parkour/blob/4867f7d7bd4ce5ed3685d8493464e926e40ab8d5/docs/files/parkourPlaceholders.json) · [PAPI](https://wiki.placeholderapi.com/users/placeholder-list/minecraft/#parkour)

| 工具与固定字段 | 用法和限制 | 对话示例 |
|---|---|---|
| `parkour_catalog`<br>`%parkour_player_courses_completed%`<br>`%parkour_player_courses_uncompleted%` | 已完成与未完成的路线数，计算完成比例。仅适用于插件统计的路线集合。 | panda Parkour 我还有几条跑酷路线没完成？ |
| `parkour_checkpoint`<br>`%parkour_current_checkpoint_number%`<br>`%parkour_current_course_checkpoints%`<br>`%parkour_current_course_deaths%` | 当前关的检查点编号、检查点总数和失败计数，保留原编号规则。 | panda Parkour 我在第几个检查点，这关死了多少次？ |
| `parkour_budget` (`unit_price`)<br>`%parkour_player_parkoins%` | 按本人 Parkoins 和单价估算可购数与余款。不会执行购买。 | panda Parkour 每个道具要 50 跑酷币，我买得起几个？ |

## PvPManager

集成 ID `pvpmanager` · 扩展 `pvpmanager` · [插件文档](https://github.com/ChanceSD/PvPManager/wiki/PlaceHolderAPI) · [PAPI](https://wiki.placeholderapi.com/users/placeholder-list/minecraft/#pvpmanager)

| 工具与固定字段 | 用法和限制 | 对话示例 |
|---|---|---|
| `pvp_tag`<br>`%pvpmanager_in_combat%`<br>`%pvpmanager_combat_timeleft%` | 本人战斗状态与剩余秒数。状态标签保留服主自定义用词。 | panda PvPManager 我还在战斗锁定中吗，要等几秒？ |
| `pvp_switch`<br>`%pvpmanager_pvp_status%`<br>`%pvpmanager_pvp_command_timeleft%` | 本人 PvP 标记和切换指令剩余冷却。不会执行开关操作。 | panda PvPManager 我的 PVP 开关是什么状态，多久能切换？ |
| `pvp_protection`<br>`%pvpmanager_is_newbie%`<br>`%pvpmanager_newbie_timeleft%`<br>`%pvpmanager_has_respawn_prot%` | 分开报告新手保护、剩余时间和重生保护标记。不能保证免伤。 | panda PvPManager 我还有新手或重生保护吗？ |

## Rankup

集成 ID `rankup` · 扩展 `rankup` · [插件文档](https://okx.sh/rankup/Placeholders.html) · [PAPI](https://wiki.placeholderapi.com/users/placeholder-list/minecraft/#rankup)

| 工具与固定字段 | 用法和限制 | 对话示例 |
|---|---|---|
| `rankup_funding`<br>`%rankup_money%`<br>`%rankup_money_left%` | 用升阶要求及剩余金额推算已满足比例。仅核算第一个金钱条件。 | panda Rankup 我下一次升阶还差多少钱？ |
| `rankup_prestige`<br>`%rankup_prestige_money%`<br>`%rankup_prestige_money_left%` | 转生总价、缺口和已满足比例。不会执行转生或检查全部前置条件。 | panda Rankup 这次转生还差多少钱？ |

## ScreamingBedWars

集成 ID `screamingbedwars` · 扩展 `bedwars` · [上游源码 · c328636d](https://github.com/ScreamingSandals/BedWars/blob/c328636d5d3016553f8b3bd541f466aa5992ac35/plugin/common/src/main/java/org/screamingsandals/bedwars/placeholderapi/BedwarsExpansion.java) · [PAPI](https://wiki.placeholderapi.com/users/placeholder-list/minecraft/#screamingbedwars)

| 工具与固定字段 | 用法和限制 | 对话示例 |
|---|---|---|
| `sbw_lobby`<br>`%bedwars_all_games_players%`<br>`%bedwars_all_games_maxplayers%` | 已占总容量比例及理论空位。游戏进行中或保留席位会影响实际加入。 | panda ScreamingBedWars 全部场地还有多少空位？ |
| `sbw_record`<br>`%bedwars_stats_wins%`<br>`%bedwars_stats_games%`<br>`%bedwars_stats_loses%`<br>`%bedwars_stats_score%` | 按插件场次数计算胜率，并列出积分和败局。 | panda 我在 ScreamingBedWars 的胜率和累计积分是多少？ |
| `sbw_objectives`<br>`%bedwars_stats_destroyed_beds%`<br>`%bedwars_stats_games%` | 以本人累计拆床数和场次计算场均贡献。 | panda 我在 ScreamingBedWars 平均每局拆几张床？ |

## Statz

集成 ID `statz` · 扩展 `statz` · [上游源码 · 030b4405](https://github.com/Staartvin/Statz/blob/030b440514583355ecc1fc1e232e268993deb286/src/me/staartvin/statz/placeholders/StatzPlaceholders.java) · [PAPI](https://wiki.placeholderapi.com/users/placeholder-list/minecraft/#statz)

| 工具与固定字段 | 用法和限制 | 对话示例 |
|---|---|---|
| `statz_build`<br>`%statz_blocks_placed%`<br>`%statz_blocks_broken%` | 放置减破坏的有符号差值，仅反映个人操作次数，不代表世界净增方块。 | panda Statz 我放了多少方块，比挖掉的多吗？ |
| `statz_production`<br>`%statz_crafted_items%`<br>`%statz_caught_items%`<br>`%statz_villager_trades%` | 保留合成、钓获与交易各自的计量口径，分别列数。 | panda Statz 记录的合成、钓获和村民交易有多少？ |
| `statz_combat`<br>`%statz_mobs_killed%`<br>`%statz_players_killed%`<br>`%statz_deaths%` | 分列累计玩家击杀、怪物击杀和全部死亡。不能用全部死亡代替 PvP 死亡。 | panda Statz 里我杀怪、击败玩家和死亡的总数各是多少？ |

## TNTRun_reloaded

集成 ID `tntrun` · 扩展 `tntrun` · [上游源码 · d52fe829](https://github.com/steve4744/TNTRun/blob/d52fe829a21f2794d0092bbf92192035008f3273/src/main/java/tntrun/TNTRunPlaceholders.java) · [PAPI](https://wiki.placeholderapi.com/users/placeholder-list/minecraft/#tntrun_reloaded)

| 工具与固定字段 | 用法和限制 | 对话示例 |
|---|---|---|
| `tntrun_results`<br>`%tntrun_wins%`<br>`%tntrun_played%`<br>`%tntrun_losses%` | 胜场除以全部记录场次，同时列出负场。 | panda TNTRun 我赢过几次，总胜率是多少？ |
| `tntrun_modes`<br>`%tntrun_pvp_arena_count%`<br>`%tntrun_pvp_player_count%`<br>`%tntrun_nopvp_arena_count%`<br>`%tntrun_nopvp_player_count%` | 对比战斗与非战斗模式的竞技场数和人数，不列出参赛者。 | panda TNTRun 战斗模式和非战斗模式各有几人在玩？ |
| `tntrun_jumps`<br>`%tntrun_doublejumps%` | 读取当前场景对应的二段跳次数，场外读数与局内剩余次数可能不同。 | panda TNTRun 我可用的二段跳次数是多少？ |

## VotingPlugin

集成 ID `votingplugin` · 扩展 `votingplugin` · [上游源码 · e3a91326](https://github.com/BenCodez/VotingPlugin/blob/e3a91326ca7f184004b55542f30974b5eb7968de/VotingPlugin/src/main/java/com/bencodez/votingplugin/placeholders/PlaceHolders.java) · [PAPI](https://wiki.placeholderapi.com/users/placeholder-list/minecraft/#votingplugin)

| 工具与固定字段 | 用法和限制 | 对话示例 |
|---|---|---|
| `vote_history`<br>`%votingplugin_total%`<br>`%votingplugin_lastmonthtotal%`<br>`%votingplugin_alltimetotal%` | 本月至今减上月总票数，同时列出历史总票。月份可能未结束。 | panda VotingPlugin 我这个月投了几票，和上个月相差多少？ |
| `vote_streak`<br>`%votingplugin_DailyVoteStreak%`<br>`%votingplugin_BestDailyVoteStreak%` | 按本人当前日连投及最佳连投推算严格超过纪录所需的额外连续日数。 | panda VotingPlugin 我连续投了几天，还要多久破纪录？ |
| `vote_points_budget` (`unit_price`)<br>`%votingplugin_Points%` | 按投票点余额和指定单价估算可兑换份数，不核查限购或执行兑换。 | panda VotingPlugin 每份奖励要 40 投票点，我能换几份？ |

## MineChess

集成 ID `minechess` · 扩展 `minechess` · [上游源码 · 79a5324d](https://github.com/Ajneb97/MineChess/blob/79a5324d9c7a20ff685e62fe429ea559ceff8914/src/main/java/mc/ajneb97/api/ExpansionMineChess.java) · [PAPI](https://wiki.placeholderapi.com/users/placeholder-list/minecraft/#minechess)

| 工具与固定字段 | 用法和限制 | 对话示例 |
|---|---|---|
| `minechess_score`<br>`%minechess_wins%`<br>`%minechess_loses%`<br>`%minechess_ties%` | 总局数取胜负和之和。按胜一分、和半分计算得分率，与官方天梯积分无关。 | panda MineChess 按赢一分、和半分算，我的棋局得分率是多少？ |

## spark

集成 ID `spark` · 扩展 `spark` · [上游源码 · 8be4f1dd](https://github.com/lucko/spark/blob/8be4f1ddf6163646ac65faf96d9aa5868223c77b/spark-common/src/main/java/me/lucko/spark/common/util/StatisticFormatter.java) · [插件文档](https://spark.lucko.me/docs/misc/Placeholders) · [PAPI](https://wiki.placeholderapi.com/users/placeholder-list/minecraft/#spark)

| 工具与固定字段 | 用法和限制 | 对话示例 |
|---|---|---|
| `spark_tps_trend`<br>`%spark_tps_5s%`<br>`%spark_tps_1m%`<br>`%spark_tps_15m%` | 5 秒 TPS 减 1 分钟值，同时显示 15 分钟基线。暂时下降不代表已查明卡顿原因。 | panda spark 最近五秒的 TPS 比一分钟均值低了多少？ |
| `spark_tick_trend`<br>`%spark_tickduration_10s%`<br>`%spark_tickduration_1m%` | 比较 10 秒与 1 分钟两个窗口的最小值、中位数、P95、最大值，计算中位数和 P95 差值。 | panda spark 最近十秒和一分钟的游戏刻耗时差多少？ |

## Plan

集成 ID `plan` · 扩展 `plan` · [上游源码 · 4fffcc86](https://github.com/plan-player-analytics/Plan/blob/4fffcc86382410d4a9556420165a90440c0190ad/Plan/common/src/main/java/com/djrapitops/plan/placeholder/PlayerPlaceHolders.java) · [插件文档](https://github.com/plan-player-analytics/Plan/wiki/PlaceholderAPI)

| 工具与固定字段 | 用法和限制 | 对话示例 |
|---|---|---|
| `plan_activity`<br>`%plan_player_time_active_raw%`<br>`%plan_player_time_afk_raw%` | 用活动时长除以活动加挂机时长，保留原始时长数值。首次查询可能还在填充缓存。 | panda Plan 记录的活跃时长占活跃与挂机总时长的百分之几？ |
| `plan_ping`<br>`%plan_player_ping_average_day%`<br>`%plan_player_ping_average_week%`<br>`%plan_player_ping_average_month%` | 24 小时均值减 7 天均值，同时给出 30 天均值。属于历史数据。 | panda Plan 我最近一天的平均延迟比七天平均高多少？ |
| `plan_sessions`<br>`%plan_player_sessions_count%`<br>`%plan_player_latest_session_length_raw%`<br>`%plan_player_previous_session_length_raw%` | 并列最近两段会话时长原值和总会话数，保留 Plan 原始单位。 | panda 用 Plan 对比我最近两段游玩时长和历史会话数 |

---

[插件集成](Plugin-Integrations.md) · [权限与管理](Permissions-and-Admin.md) · [工具索引](Tool-Reference.md)
