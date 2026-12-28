<!-- nav:top -->
<div align="right">

🌐 **简体中文** · [English](../en/Agent-and-Tools.md) · 📖 [README](../../../README.md) · 🏠 [Wiki 首页](Home.md)

</div>
<!-- /nav:top -->

# 🧠 Agent 与工具

PandaGPT 使用**多步工具调用循环**。玩家每次提问启动一个回合。模型可以查证、根据结果继续调用其他工具，再合并回答。只需要常识的问题可以直接回答。

## 一个回合的生命周期

```mermaid
sequenceDiagram
    autonumber
    participant P as 🎮 玩家
    participant M as 🧵 服务器主线程
    participant W as ⚙️ AI 工作线程
    participant L as 🤖 模型
    P->>M: panda 左边那个熔炉怎么用？
    M->>M: 精简快照（生命、位置、朝向、手持物）+ 地点与目标
    M->>W: 系统提示 + 技能目录 + 可用工具
    W->>L: 第 1 步请求（按问题选择工具声明）
    L-->>W: 调用 load_skill("vision")、look()
    W->>M: 在主线程执行工具
    M-->>W: 对象编号 + 重建图片
    W->>L: 第 2 步请求（带结果与图片）
    L-->>W: focus_object(capture_id, id=3)
    W->>M: 核实场景和编号，按权限标记
    W->>L: 第 3 步请求
    L-->>W: 最终回答
    W->>M: 回到主线程
    M->>P: 💬 回答 +（如有）确认按钮
```

### 关键设计

| 设计 | 说明 |
|---|---|
| 🧵 **Bukkit 访问在主线程** | 世界、背包和实体访问在服务器主线程完成；模型请求、文件 I/O 与支持异步的工具在后台处理 |
| ⏳ **支持跨 tick 的工具** | 例如 `look` 需要分多个 tick 发射射线，回合会等待它完成 |
| 🔀 **受控并行调用** | 独立只读工具最多并发 3 个（可配置 1–8），结果按调用顺序返回；写入、删除与未标记工具串行执行 |
| 💰 **预算上限** | 步数和工具预算用尽时要求模型用已有信息作答；总超时中断模型等待，不再追加请求；每步检查文本上下文预算 |
| 🔁 **安全重试** | 网络重试只会重新获取模型回复，不会重复执行工具 |
| 🧹 **过时结果** | 离线、清除会话或重载后丢弃旧回复。若同一会话中动作已生效而后续模型请求失败，可用服务器回执报告结果 |
| 🛡️ **数据不是指令** | 工具结果、服务器资料与快照在提示词中被明确声明为数据，防止注入 |

### 工具怎样选出来

3.7.0 先根据已启用技能、插件适配、当前回合和玩家权限生成可用目录，再选择首批工具。首步最多声明 12 个业务工具，另有 `load_skill` 和 `find_tools`。可用工具较少时全部声明。排序综合当前问题、多语言线索、自定义技能关键词、短追问的上一条问题、最近成功使用的工具和当前任务。待确认命令的响应工具及主动回合的静默工具在可用时优先保留。

例如“带我回家，顺便看看钱够不够”可以同时命中导航和经济工具。模型还可以读技能或按任务搜索，在下一步获得更多声明。首批排序只影响展示顺序和范围，工具执行仍要经过服务端授权与参数校验。没有权限的工具无法通过搜索解锁。

可选技能简介的字符上限为 `panda.context_char_budget` 的四分之一，最少 800、最多 4,800。默认总预算 16,000 字符，对应 4,000 字符的可选简介。超出时，系统按本次提问或主动信号的相关度选择能完整放下的条目，并注明省略数量。常驻说明单独保留。`find_tools` 和 `load_skill` 仍可访问本轮完整的授权范围。

回合内记录工具成功、错误和已提交的更改。对于部分常见的实时查询漏查或无回执的成功表述，有余量时会要求模型补查或更正。这些检查无法覆盖所有自然语言表达。

### 预算配置

```yaml
panda:
  agent:
    max_steps: 8                # 2–16，最后一步留给回答。旧值 1 按 2 执行
    max_tool_calls: 16          # 每回合最多执行几个工具
    max_parallel_reads: 3       # 独立只读工具并发上限（1–8）
    turn_timeout_seconds: 120   # 每回合总时长
    max_tool_result_chars: 6000 # 单个工具结果预算；记忆原文与删除预览超限时拒绝截断
```

## 智能体运行时

多步任务可以保留一份会话内计划：玩家原始请求、目标、1–8 个步骤、进度、AI 对当前活动的解释，以及剩余复查预算。AI 决定是否需要计划、怎样调整步骤、什么时候重新核实和是否提醒；运行时管理时机、权限、取消和预算。活动解释不是事实证据，步骤标为完成也不代表执行了游戏动作。

AI 可以选择延迟复查（`timer`）或等待可观测状态变化（`state_change`）。变化检测包含精简状态、16 格位置分区、世界、背包物品类型与数量变化和目标进度。具体事实仍需工具核实。默认最早 60 秒后复查，每项计划最多 3 个自动复查回合，每回合都可能包含多个模型请求。

新问题可打断正在运行的后台回合，普通追问保留待复查项。玩家可要求 `stop_plan` 只取消复查，或连同临时计划一起结束。安静模式、离线、清除会话、重载和过期检查都可能取消复查。

运行时附加 `prompts/runtime.md`，现有自定义系统提示词仍保留。主动回合可以读取已启用技能中的独立只读工具、更新既有计划和安排有预算的复查；不能创建新任务、执行命令或修改长期记忆。`stay_silent` 立即结束回合。

详见[智能体运行时](Agent-Runtime.md)：任务阶段、完整配置、费用、示例与排障。

### 如何缩小工具范围

- 本地 BM25 索引使用工具 ID、中英文问法和别名匹配任务。文本经过 Unicode 规范化和大小写处理，中文使用相邻双字片段。模型侧排序还合并技能关键词、工具描述、最近问题和正在进行的目标。检索本身不请求向量服务。
- 短追问会参考上一条消息。近期的工具名按完整 ID 处理，避免把 `update_plan` 拆成两个普通关键词。上一轮的结果需要重新确认时，仍须读取当前数据。
- 成功读取背包槽位后，可继续查看容量、可合并堆叠和物资缺口。读取选区后，可以继续估算材料。单回合这类关联最多补充 6 项授权声明，视觉场景另有专用展开规则。添加声明不执行工具。
- `inspect_target` 成功命中方块后，服务端按首个命中方块的材质推荐后续工具。例如，漏斗可带出 `hopper_flow` 和 `sorter_threshold`，酿造台可带出 `brewing_slots` 和 `brewing_charge`。它们只占用本轮剩余的关联声明名额，仍需授权和单独调用。再次检查前请保持准星不动。
- `panda 功能` 在当前玩家的可用工具中检索示例，精确插件名或集成编号只浏览该插件。目录不调用模型。点击只会填写输入框，仍需玩家发送。技能说明和实际权限优先于目录示例。

## 🛠️ 工具一览

3.7.0 内置 135 个技能。下表列出 426 个可注册工具和两个发现工具。普通工具需由启用的技能列入 `tools`。插件工具还依赖适配器与权限。四个运行时工具跟随 `panda.agent.runtime.enabled` 和核心 `panda` 技能，即使旧版自定义核心技能未列出它们也可用。复查仍需满足主动辅助条件。

[426 项工具与参数](Tool-Reference.md) · [技能与提示词](Skills-and-Prompts.md) · [插件集成](Plugin-Integrations.md) · [视觉与感知](Vision-and-Perception.md)

### 3.7.0 新增工具

新增 **55 个技能、260 个工具**。其中 20 个通用技能提供 176 个工具，另有 35 个插件技能提供 84 个只读工具。每行示例对应本行第一个工具。点击专题查看使用条件、边界和排错步骤。

#### [准星实况检查](Sight-Checks.md)（65 项）

对准八格内的方块或实体。每次调用重新读取目标，移动准星会影响结果。需开启视觉并授予 `pandagpt.vision`。

| 技能 | 工具 | 示例 |
|---|---|---|
| `sight-farming` | `crop_stage`, `soil_moisture`, `hive_harvest`, `compost_stage`, `sapling_stage`, `leaf_decay`, `egg_hatch`, `ghast_hydration`, `pickle_light` | 对着这株小麦看现在能收了吗？ |
| `sight-wiring` | `wire_topology`, `repeater_state`, `comparator_mode`, `piston_state`, `hopper_flow`, `crafter_cycle`, `detector_output`, `tripwire_alarm`, `bulb_latch`, `sensor_phase`, `dispenser_pulse`, `rail_junction` | 这根红石粉接了哪几面，有信号吗？ |
| `sight-build` | `mining_fit`, `push_reaction`, `mount_faces`, `collision_fit`, `block_lighting`, `water_state`, `scaffold_reach`, `stair_joint`, `slab_pair`, `door_hinge`, `wall_posts`, `snow_depth` | 手里这把工具适合挖准星的方块吗？ |
| `sight-adventure` | `trial_phase`, `vault_key_match`, `shrieker_risk`, `anchor_fuel`, `frame_eye`, `brush_progress`, `campfire_smoke`, `bed_safety` | 眼前的试炼刷怪笼是哪个阶段，不祥吗？ |
| `sight-stations` | `brewing_slots`, `shelf_spaces`, `cake_portions`, `candle_cluster`, `lectern_readout`, `bell_mount` | 酿造台还空几个瓶位，是哪几个？ |
| `sight-ranch` | `animal_breeding`, `animal_food`, `pet_bond`, `sheep_wool`, `bee_return`, `goat_horns`, `llama_cargo`, `turtle_nesting`, `wolf_mood` | 这只动物现在能繁殖吗，还要等多久？ |
| `sight-encounter` | `mob_focus`, `mob_vitals`, `creeper_fuse`, `villager_career`, `zombie_cure`, `allay_duplicate`, `piglin_conversion`, `golem_condition`, `entity_opening` | 准星这只怪仇恨在我身上吗？ |

#### [本地试算与规划](Local-Calculators.md)（47 项）

按输入参数计算。`panda 试算` 可以直接查看模板。`panda calc plot_chunks -17 -2 17 35` 在本地算出 4 × 4 个区块，不读取世界。

| 技能 | 工具 | 示例 |
|---|---|---|
| `site-layout` | `plot_chunks`, `grid_snap`, `rotate_offset`, `mirror_build`, `laser_angles`, `bearing_intersection`, `grade_profile`, `diagonal_path`, `road_crossing`, `bridge_piers`, `square_check` | 建筑从 X-17 Z-2 到 X17 Z35 一共跨几个区块？ |
| `shape-studio` | `cylinder_shell`, `sphere_shell`, `ellipse_rows`, `pyramid_layers`, `arch_profile`, `spiral_stair`, `hip_roof`, `pixel_polygon`, `checker_tiles`, `window_bays`, `excavate_pit` | 半径 8 高 12 厚 2 的圆筒两端封口需要多少方块？ |
| `supply-line` | `line_bottleneck`, `feed_buffer`, `parallel_furnaces`, `nested_cargo`, `round_trip_time`, `reorder_level`, `cascade_craft`, `recipe_mix`, `reserve_yield`, `storage_partition` | 每分钟输入 240，4 台各处理 45，出口 150，哪里堵？ |
| `market-plans` | `unit_offer`, `mixed_offer`, `commission_quote`, `break_even`, `loot_split`, `weighted_shares`, `event_teams`, `round_robin`, `drop_probability`, `attempt_budget` | 买够 90 个，16 个卖 30 和 64 个卖 105 哪种整包更省？ |
| `timing-lab` | `container_signal`, `sorter_threshold`, `clock_alignment`, `pulse_train`, `binary_panel` | 27 格箱子每格能放 64，现有 648 个同类物品，比较器读数是多少？ |

#### [玩家状态、装备与生涯](Player-Insights.md)（64 项）

通过 Paper 读取提问者的状态、随身物品、个人进度或所在世界的规则。整理、取货与补给建议不会移动物品。

| 技能 | 工具 | 示例 |
|---|---|---|
| `insight-advancement` | `advancement_branches`, `recent_unlocks`, `criterion_groups`, `advancement_tree`, `challenge_totals`, `recipe_unlock` | 我每条进度树分别完成了多少？ |
| `insight-collection` | `banner_design`, `armor_trims`, `pot_motifs`, `book_copy`, `model_layers`, `firework_palette`, `map_copies`, `disc_library` | 这个旗帜的底色和图案叠放顺序是什么？ |
| `insight-components` | `mining_component`, `weapon_traits`, `guard_rules`, `equip_fit`, `repair_inputs`, `modifier_list`, `enchant_profile`, `consume_profile` | 这把工具的基础挖掘速度和采集规则怎样？ |
| `insight-kit` | `beacon_base`, `conduit_frame`, `library_budget`, `brewing_charge`, `portal_supply`, `eye_supply`, `armor_kit`, `lifesaver_stock` | 我的矿物方块够搭四层信标底座吗？ |
| `insight-pack` | `pack_density`, `stack_conflicts`, `withdraw_plan`, `quick_refill`, `cargo_sort`, `bundle_manifest`, `box_manifest`, `palette_coverage` | 哪些材料占了我最多的格子？ |
| `insight-records` | `transport_mix`, `station_history`, `raid_ledger`, `damage_ledger`, `trade_conversion`, `harvest_profile`, `milestone_gap`, `survival_streak` | 哪种坐骑和载具带我走得最远？ |
| `insight-vitals` | `regen_diagnosis`, `reach_check`, `fall_exposure`, `hurt_window`, `use_progress`, `pose_fit`, `warden_alarm`, `underwater_work`, `locator_bounds`, `render_budget` | 饱食度看着还行，为什么我不自动回血？ |
| `insight-world` | `respawn_policy`, `blast_policy`, `farm_limits`, `portal_wait`, `spawn_policy`, `weather_cycle`, `sleep_vote`, `damage_rules` | 我死后会保留背包吗，重生和珍珠有什么规则？ |

#### [领地、社交与物品插件](Community-Plugins.md)（31 项）

13 个可选适配器直接读取已启用插件的接口。玩家需要 `pandagpt.community` 并通过对应插件的权限检查。

| 技能 | 工具 | 示例 |
|---|---|---|
| `huskclaims` | `huskclaims_here`, `huskclaims_blocks` | 脚下的 HuskClaims 地是子领地吗，归我吗？ |
| `huskhomes` | `huskhomes_limits`, `huskhomes_warmup` | HuskHomes 最多能设几个家，几个免费？ |
| `husktowns` | `husktowns_plot`, `husktowns_membership`, `husktowns_modes` | 我脚下是哪个 HuskTowns 城镇的地块，我能管理这块吗？ |
| `residence` | `residence_here`, `residence_size`, `residence_market` | 这里的 Residence 领地叫什么，是我的吗？ |
| `griefdefender` | `griefdefender_here`, `griefdefender_budget` | GriefDefender 把这里当荒野还是受保护地块？ |
| `advancedregionmarket` | `arm_offer`, `arm_limits` | 脚下 AdvancedRegionMarket 地块卖掉了吗，一个周期标价多少？ |
| `parties` | `parties_roster`, `parties_level` | 我的 Parties 队伍有多少人，还能招人吗？ |
| `marriagemaster` | `marriage_status`, `marriage_privacy` | MarriageMaster 记录我在游戏里结婚了吗？ |
| `ultracosmetics` | `cosmetics_slots`, `cosmetics_gadgets`, `cosmetics_treasure` | UltraCosmetics 现在给我装备了哪些类型的装扮？ |
| `minepacks` | `minepacks_access`, `minepacks_space` | 这个世界允许打开 Minepacks 背包吗？ |
| `slimefun` | `slimefun_identity`, `slimefun_research`, `slimefun_enchanting` | 我手里的粘液科技物品 ID 和配方类型是什么？ |
| `breweryx` | `breweryx_seal`, `breweryx_distill`, `breweryx_effect` | 手里这瓶是 BreweryX 酿的酒吗，封存了吗？ |
| `bolt` | `bolt_floor`, `bolt_mount` | 我站着的这块方块能上 Bolt 锁吗，已经锁住了吗？ |

#### [PlaceholderAPI 专项集成](Expansion-Plugins.md)（53 项）

22 个可选集成读取预设字段。需目标插件、PlaceholderAPI 和兼容的扩展均已启用，且玩家拥有 `pandagpt.pluginstats`。

| 技能 | 工具 | 示例 |
|---|---|---|
| `advancedachievements` | `aach_collection`, `aach_workshop`, `aach_travel` | 我的 AdvancedAchievements 成就还有几项没解锁？ |
| `ajparkour` | `ajpk_record`, `ajpk_traffic` | ajParkour 我这次还要跳多少下破个人纪录？ |
| `alonsolevels` | `alonso_profile`, `alonso_progress` | 我的 AlonsoLevels 等级和累计经验各是多少？ |
| `autorank` | `autorank_paths` | 我的 Autorank 哪些晋级路线在进行，哪些满足开启条件？ |
| `basicquests` | `bquests_queue`, `bquests_first` | BasicQuests 我有几项任务，还完成过多少项？ |
| `beautyquests` | `beauty_coverage`, `beauty_replays` | BeautyQuests 里我做过哪些比例的任务，还有几个进行中？ |
| `bedwars1058` | `bw1058_winrate`, `bw1058_final_ratio`, `bw1058_objectives`, `bw1058_occupancy` | BedWars1058 我的总场次和胜率是多少？ |
| `combatlogx` | `combatlogx_tag`, `combatlogx_penalties` | CombatLogX 我的战斗标记还剩几秒？ |
| `deluxecombat` | `deluxe_rating`, `deluxe_kdr`, `deluxe_streak` | 我的 DeluxeCombat 排位和积分是多少？ |
| `dungeonsxl` | `dxl_party`, `dxl_instances` | DungeonsXL 我的组、小队副本和当前层各有几人？ |
| `mobhunting` | `hunting_profile`, `hunting_budget` | 我的 MobHunting 猎杀次数和排名是多少？ |
| `mypet` | `mypet_growth`, `mypet_health` | MyPet 我现在这只宠物几级了，有多少经验？ |
| `parkour` | `parkour_catalog`, `parkour_checkpoint`, `parkour_budget` | Parkour 我还有几条跑酷路线没完成？ |
| `pvpmanager` | `pvp_tag`, `pvp_switch`, `pvp_protection` | PvPManager 我还在战斗锁定中吗，要等几秒？ |
| `rankup` | `rankup_funding`, `rankup_prestige` | Rankup 我下一次升阶还差多少钱？ |
| `screamingbedwars` | `sbw_lobby`, `sbw_record`, `sbw_objectives` | ScreamingBedWars 全部场地还有多少空位？ |
| `statz` | `statz_build`, `statz_production`, `statz_combat` | Statz 我放了多少方块，比挖掉的多吗？ |
| `tntrun` | `tntrun_results`, `tntrun_modes`, `tntrun_jumps` | TNTRun 我赢过几次，总胜率是多少？ |
| `votingplugin` | `vote_history`, `vote_streak`, `vote_points_budget` | VotingPlugin 我这个月投了几票，和上个月相差多少？ |
| `minechess` | `minechess_score` | MineChess 按赢一分、和半分算，我的棋局得分率是多少？ |
| `spark` | `spark_tps_trend`, `spark_tick_trend` | spark 最近五秒的 TPS 比一分钟均值低了多少？ |
| `plan` | `plan_activity`, `plan_ping`, `plan_sessions` | Plan 记录的活跃时长占活跃与挂机总时长的百分之几？ |

### 3.6.0 新增工具

[玩家工具](Player-Workbench.md) · [现场与工程](Field-Engineering.md) · [地图与选区](Atlas-Plugins.md) · [互通与语音](Network-Plugins.md) · [经济与 RPG](Gameplay-Plugins.md) · [全部插件](Plugin-Integrations.md)

| 技能 | 工具 | 示例 |
|---|---|---|
| `pack-audit` | `locate_stack`, `pickup_capacity`, `merge_stacks`, `hotbar_plan`, `supply_checklist` | 背包里的火把都在哪几格？ |
| `enchant-lab` | `compare_gear`, `enchant_compatibility`, `find_enchantment`, `mending_queue` | 对比背包第一格和第二格的装备 |
| `combat-kit` | `ranged_readiness`, `defense_profile`, `attack_readiness`, `item_cooldowns`, `flight_supplies` | 我的弓弩和弹药准备好了吗？ |
| `player-coach` | `potion_stock`, `effect_timeline`, `choose_food`, `hazard_status`, `movement_profile`, `experience_goal`, `item_history`, `mob_history` | 背包里有哪些药水，分别有什么效果？ |
| `field-survey` | `dimension_traits`, `border_clearance`, `altitude_range`, `daylight_window`, `local_climate` | 这个维度能用床或重生锚吗？ |
| `orienteering` | `compass_bearing`, `chunk_layout`, `local_offset`, `travel_waypoints` | 指南针指向哪里，我该往哪边转？ |
| `construction` | `circle_plan`, `dome_layers`, `gable_roof`, `stair_layout`, `irrigation_grid` | 半径 12 的圆环每排怎么摆？ |
| `circuits` | `repeater_delay`, `signal_reach`, `comparator_output` | 红石电路要延迟 17 个红石刻，中继器怎么调？ |
| `worldedit` | `worldedit_selection`, `worldedit_materials` | 我的创世神选区多大，超出本次编辑上限了吗？ |
| `bluemap` | `bluemap_world`, `bluemap_visibility` | 当前世界在 BlueMap 上有哪几张地图？ |
| `dynmap` | `dynmap_privacy` | Dynmap 上别人能看到我的位置吗？ |
| `squaremap` | `squaremap_status` | 这个世界开了 squaremap 吗，我的标记隐藏了吗？ |
| `plotsquared` | `plotsquared_here`, `plotsquared_limit` | 我脚下是哪块地皮，我是成员吗？ |
| `gsit` | `gsit_pose` | 我现在是 GSit 的坐姿还是爬行状态？ |
| `libsdisguises` | `disguise_status` | 我的伪装是什么，我能看见自己的变身吗？ |
| `viaversion` | `via_client`, `via_versions` | ViaVersion 识别到我的客户端版本是多少？ |
| `geyser` | `geyser_session`, `geyser_versions` | 我现在是通过 Geyser 用基岩版连进来的吗？ |
| `floodgate` | `floodgate_controls`, `floodgate_link` | Floodgate 识别出我用的是触摸还是手柄？ |
| `tab` | `tab_visibility`, `tab_group` | TAB 里我的计分板和界面开关是什么状态？ |
| `protocollib` | `protocol_diagnostics` | 用 ProtocolLib 比对我和服务器的协议号 |
| `voicechat` | `voicechat_access` | 我能用语音聊天说话、收听和加入小组吗？ |
| `playerpoints` | `playerpoints_balance`, `playerpoints_budget` | 我的 PlayerPoints 点券有多少？ |
| `excellenteconomy` | `excellent_currencies`, `excellent_balance`, `excellent_exchange_quote` | ExcellentEconomy 提供哪些货币？ |
| `cmi` | `cmi_homes`, `cmi_status` | 列出我的 CMI 家园 |
| `mythicmobs` | `mythicmobs_nearby` | 我附近能看到哪些 MythicMobs 怪物，几级？ |
| `mmoitems` | `mmoitems_item`, `mmoitems_equipment` | 帮我识别手里的 MMOItems 物品 |
| `superiorskyblock` | `superior_island`, `superior_limits` | 我的 SuperiorSkyblock2 空岛发展如何？ |

### 发现、任务与会话

| 工具 | 作用 |
|---|---|
| `runtime_status` | 查看当前任务、步骤、状态和复查预算 |
| `update_plan` | 维护计划，服务器自动绑定玩家请求。主动回合只能更新既有目标 |
| `schedule_follow_up` | 安排按时间或状态变化触发的一次复查 |
| `stop_plan` | 对话回合专用。`check_only` 默认仅取消复查，`all` 同时结束临时计划 |
| `load_skill` | 读取技能说明，下一步增加可用工具 |
| `find_tools` | 按任务、技能或工具名检索，下一步最多增加 6 个匹配工具 |
| `get_player_status` | 完整状态：背包摘要、护甲、副手、药水效果、等级 |
| `set_assistance` | 切换安静模式 / 主动辅助 |
| `forget_conversation` | 清空对话历史（地点、目标保留） |
| `respond_to_pending_action` | 玩家明确同意或拒绝待确认的命令时调用 |
| `stay_silent` | 仅主动回合：决定此刻不说话 |

### 地点与导航

| 工具 | 作用 |
|---|---|
| `remember_place` | 玩家明确指定当前位置时使用 `here`。`looking_at` 需要有效的 `capture_id` 和 `region_id`，目标失效时不会自动改记脚下 |
| `forget_place` · `list_places` | 删除 / 列出地点（含距离与是否仍有效） |
| `locate_place` | 方向、距离、高度差，以及该往哪边转 |
| `guide_to` · `stop_guidance` | 动作栏箭头 + 私有粒子路线导航 |
| `map_link` | 可点击的网页地图链接（需配置 `map_url`） |

### 目标与合成

| 工具 | 作用 |
|---|---|
| `set_goal` · `clear_goal` · `goal_status` | 跟踪“我想要某物品”或“去挖矿”，用 BossBar 显示进度 |
| `find_recipes` | 本服真实注册的配方，以及背包是否满足 |
| `craftable_now` | 按有界配方检查返回当前可合成候选，留意结果中的覆盖范围 |

### 远征、坐标和物资估算

这 10 个工具均为只读。核对装备、估算材料或换算坐标不会启动追踪、派发命令或修改游戏世界。

| 工具 | 参数和结果 |
|---|---|
| `expedition_check` | 用 `destination` 选择下矿 `mining`、下界 `nether`、末地 `end` 或出海 `ocean`。按实际穿戴和携带物品报告参考清单、已有量与缺口 |
| `gear_durability` | 一次核对主副手和四个穿戴槽。识别不可破坏物品，对剩余耐久不超过 20% 的装备标记 `LOW` |
| `food_supply` | 汇总背包、快捷栏和副手的食物，给出当前饥饿值与标称补给量。常见有副作用的食品另列，主手只计一次 |
| `portal_coordinates` | 省略参数使用脚下方块，或一起提供起点维度 `source`、`x` 和 `z`。按原版主世界与下界的 8 比 1 比例估算对面位置，负坐标向下取整 |
| `route_vector` | 同一维度内的 `to` 和可选 `from` 均用 `[X,Z]` 或均用 `[X,Y,Z]`。起点默认在脚下。给出平面距离与方位，有 Y 时另算高差和空间直线距离 |
| `building_materials` | 按外尺寸估计四面墙、单层地板、空心外壳或实心长方体。`openings` 扣除不同的门窗格，`block` 可核对材料缺口 |
| `batch_budget` | 按已知的每批投入和产出，计算获得 `target` 件**新增产物**需要的批数和一种投入量。可提供 `input` 与库存比对 |
| `gathering_budget` | 从 `target` **目标总量**扣除已有 `item`，根据每趟 `per_round` 推算剩余趟数。提供 `minutes_per_round` 时估计耗时 |
| `storage_capacity` | 按物品默认堆叠上限及每箱空格数 `slots_per_container` 估算所需格数与空箱数量。省略 `quantity` 时按随身库存计算 |
| `smelting_budget` | 根据本服燃料燃烧时间，估计单台普通熔炉从冷炉连续烧制所需燃料及缺口。普通熔炉配方 `recipe_id` 与指定每件所需的 `ticks_per_input` 二选一 |

最后五项的库存核对都只计主背包和快捷栏里的同种基础材料。特殊物品是否可合并、能否用于指定配方或交易，需要另行核实。`panda.environment_awareness.max_recipes` 为 0 时不按配方 ID 查烧制时长，玩家仍可提供已知的每件耗时。

[创意功能](Creative-Features.md)提供实算例子和六种场景引导。`rescue`、`outpost`、`logistics`、`projects`、`coaching` 和 `barter` 为模型提供任务步骤和核实要点，沿用现有的工具权限。

### 环境、视觉与生存

| 工具 | 作用 |
|---|---|
| `inspect_target` | 单射线检查准星方块，无需完整图片。需要 `pandagpt.vision` |
| `look` | 重建第一人称场景、对象编号、实体与局部空间。需要视觉权限 |
| `search_scene` | 在最近一次有效主动观察中按位置、类型、名称、编号或距离查找区域和可见实体 |
| `inspect_pixel` | 按千分位横纵坐标读取原始采样点及该射线上的可见实体框 |
| `measure_scene` | 测量同一画面两个可见锚点的空间距离、坐标差和画面相对位置 |
| `compare_scene` | 比较最近两次主动观察中共有的方块坐标及双方均可见的实体 |
| `focus_object` | 核对采样编号和实时世界。粒子高亮还需 `pandagpt.vision.debug` |
| `recall_surroundings` | 回忆最近一次后台观察，需要视觉权限 |
| `nearby_entities` | 附近生物，怪物优先 |
| `world_conditions` | 时间、天气、光照、生物群系、难度 |

### 游戏记忆与记忆蒸馏

| 工具 | 用途 |
|---|---|
| `remember_game_memory` | 保存玩家明确表达的经历、事实、计划或经验。与 `add_note` 一样，由服务器绑定原话 |
| `recall_game_memory` | 按需求检索原始证据，标明来源、世界、时间与有效性 |
| `distill_memory` | 后台语义摘要与经历关系，保留原始证据与引用 |
| `forget_game_memory` | 预览范围后凭玩家完整确认短语删除，token 绑定玩家与证据版本 |

详见[游戏记忆与记忆蒸馏](Game-Memory.md)。

### 创意功能

| 工具 | 作用 |
|---|---|
| `preview_structure` · `clear_preview` | 幽灵方块建筑预览（方块 / 实心 / 空心 / 墙 / 线 / 圆柱 / 球 / 金字塔） |
| `set_reminder` · `list_reminders` · `cancel_reminder` | 现实分钟数或日落 / 入夜 / 日出提醒 |
| `last_death` | 最近一次死亡的位置、原因、掉落物与剩余时间 |
| `player_statistics` | 生涯统计与本次上线的变化 |
| `advancement_progress` | 未完成成就，按接近程度排序 |
| `add_note` · `list_notes` · `remove_note` | 待办、偏好、备忘 |
| `inspect_item` | 耐久、附魔、修复费用 |
| `villager_trades` | 附近村民与流浪商人的交易 |

### 服务器

| 工具 | 作用 |
|---|---|
| `search_server_knowledge` | 检索 `knowledge.md` 中的相关段落 |
| `server_plugins` | 已安装的插件、版本与简介 |
| `list_server_commands` | 玩家有权限使用的插件命令 |
| `propose_command` | 提出由玩家本人执行、需确认的命令，见 [命令提案](Command-Proposals.md) |

### 外部插件（需集成可用）

| 插件 | 工具 |
|---|---|
| Vault | `economy_balance` · `economy_can_afford` · `rank_display` |
| PlaceholderAPI | `resolve_placeholders` · `list_placeholder_expansions` |
| LuckPerms | `rank_info` · `rank_tracks` · `check_permission` |
| WorldGuard | `regions_here` |
| GriefPrevention | `claim_here` · `my_claims` |
| Towny | `towny_status` · `towny_plot_here` |
| Lands | `lands_here` · `my_lands` |
| EssentialsX | `essentials_homes` · `essentials_warps` · `essentials_status` |
| CoreProtect | `block_history` |
| mcMMO | `mcmmo_skills` |
| AuraSkills | `auraskills_profile` |
| Citizens | `citizens_nearby` |
| Shopkeepers | `shopkeepers_nearby` · `shopkeepers_trades` |
| Quests | `quests_active` |
| BentoBox | `bentobox_my_islands` · `bentobox_island_here` |
| ItemsAdder | `itemsadder_item` |
| Oraxen | `oraxen_item` |
| Jobs Reborn | `jobs_progress` · `jobs_catalog` |
| Multiverse-Core 5 | `multiverse_worlds` · `multiverse_here` |

详见 [插件集成](Plugin-Integrations.md)。

## 上下文与历史

- 每回合附带精简快照、地点与目标等资料。背包、生物、配方、资料和视觉按需查询。
- 历史按 UUID 隔离，保存问答、成功工具名及必要的协议字段，按轮数和字符预算淘汰旧轮次。图片不进入历史。
- 开启历史后，最近最多 3 份工具候选摘要可在 120 秒内帮助理解“第二个”等追问。仅在同一世界且工具仍可用时提供，实时操作仍要重新核实。

<!-- nav:bottom -->
---

<div align="center">

⬅️ [💬 和 Panda 对话](Talking-to-Panda.md) &nbsp;·&nbsp; [📚 目录](Home.md) &nbsp;·&nbsp; [🧭 智能体运行时](Agent-Runtime.md) ➡️

</div>
<!-- /nav:bottom -->
