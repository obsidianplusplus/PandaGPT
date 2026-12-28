<!-- nav:top -->
<div align="right">

🌐 **简体中文** · [English](../en/Plugin-Integrations.md) · 📖 [README](../../../README.md) · 🏠 [Wiki 首页](Home.md)

</div>
<!-- /nav:top -->

# 🔌 插件集成

PandaGPT 3.7.0 识别 **73 个可选插件**。其中 **51 个直接对接插件 API**（含 PlaceholderAPI 本身），另有 **22 个通过指定的 PlaceholderAPI 扩展读取数据**。每个插件只计一次。完整发行包包含 135 个内置技能、426 个工具，其中还包括无需外部插件的功能。实际可用数量取决于当前后端、配置、权限和对话类型。

在运行 PandaGPT 的 Paper 后端按需安装插件及其依赖，重启后查看 `/pandaadmin integrations`。只在代理层启用的插件无法被后端识别。玩家发送 `panda 插件` 查看有权使用的集成，或用 `panda 功能 huskhomes` 直接查看示例。下表问句使用时需带上服务器配置的触发词。

## 直接对接的插件

前 38 个集成覆盖经济、职业、地区、地图、互通与 RPG。集成编号用于配置和技能依赖。例如 EssentialsX 在 Bukkit 注册为 `Essentials`，对应的集成编号是 `essentials`。

| 插件 | 集成编号 | Agent 能做什么 | 示例 |
|---|---|---|---|
| 💰 **Vault**（及 EssentialsX、CMI 等经济插件） | `economy` | 余额、能否买得起、权限组与聊天前缀 | “我买得起钻石剑吗？” |
| 🧩 **PlaceholderAPI** | `placeholders` | 列出已注册的通用扩展，解析服主允许的任务、职业与统计变量 | “我的每日任务做完了吗？” |
| 🎖️ **LuckPerms** | `ranks` | 权限组、继承、前后缀、到期时间、晋升路线、检查权限 | “我怎么升到 VIP？” |
| 🛡️ **WorldGuard** | `regions` | 所在区域、是否主人/成员、区域标志、能否建造与 PvP | “这里能 PvP 吗？” |
| 🏡 **GriefPrevention** | `claims` | 领地归属、信任等级、自己的领地与剩余领地块 | “我还能圈多大？” |
| 🏰 **Towny** | `towny` | 城镇与国家、职位、城镇银行、脚下地块与售价 | “这块地多少钱？” |
| 🗺️ **Lands** | `lands` | 领地归属、是否受信任与角色、自己的领地 | “这是谁的地盘？” |
| 🏠 **EssentialsX** | `essentials` | 家、传送点（含坐标与距离）、AFK、邮件、禁言、监禁、/back 位置 | “我设了哪些家？” |
| 🕵️ **CoreProtect** | `block-history` | 方块最近被谁放置或破坏（需 `pandagpt.blockhistory`） | “谁拆了我的箱子？” |
| ⚔️ **mcMMO** | `mcmmo` | 技能等级、升级所需经验、总战力 | “挖掘还差多少升级？” |
| ✨ **AuraSkills** | `auraskills` | 技能等级、属性、法力 | “我该加什么属性？” |
| 🧑 **Citizens** | `citizens` | 附近可见 NPC 的名称、ID、位置和距离，遵守视线与 PlayerFilter | “我附近有哪些 NPC？” |
| 🛒 **Shopkeepers** | `shopkeepers` | 附近可见实体商店；本人当前有效交易界面的实际报价与附魔 | “这个商店的经验修补卖多少钱？” |
| 📜 **Quests（PikaMug）** | `quests` | 本人已加载的活动任务、阶段和原生目标计数 | “我的任务做到哪一步了？” |
| 🏝️ **BentoBox** | `bentobox` | 本人的空岛、保护范围、队伍角色；当前位置的岛屿信息 | “我的空岛多大？我有哪些空岛？” |
| 🎨 **ItemsAdder** | `itemsadder` | 本人手持/装备物品的命名空间 ID、说明、自定义耐久与次数 | “这把自定义武器还能用几次？” |
| 🧰 **Oraxen** | `oraxen` | 本人手持/装备物品的 Oraxen ID、实际名称、lore 与损耗 | “我手里的物品是哪个自定义道具？” |
| ⛏️ **Jobs Reborn** (`Jobs`) | `jobs` | 本人的职业等级、经验，以及有原生加入权限的职业目录 | “我的矿工职业还差多少经验？” |
| 🌐 **Multiverse-Core 5** (`Multiverse-Core`) | `multiverse` | 可见世界、原生访问范围、模式、PvP、飞行与进入费用 | “有哪些世界？这里能飞吗？” |
| [WorldEdit](Atlas-Plugins.md) | `worldedit` | 现有选区、尺寸、会话上限和手持方块用量 | 我的创世神选区多大，超出本次编辑上限了吗？ |
| [BlueMap](Atlas-Plugins.md) | `bluemap` | 当前世界加载的地图与本人标记开关 | 当前世界在 BlueMap 上有哪几张地图？ |
| [dynmap](Atlas-Plugins.md) | `dynmap` | 本人地图可见标志及玩家信息保护 | Dynmap 上别人能看到我的位置吗？ |
| [squaremap](Atlas-Plugins.md) | `squaremap` | 当前世界制图状态及本人隐藏标记 | 这个世界开了 squaremap 吗，我的标记隐藏了吗？ |
| [PlotSquared](Atlas-Plugins.md) | `plotsquared` | 脚下地皮、本人关联和领地数量上限 | 我脚下是哪块地皮，我是成员吗？ |
| [GSit](Atlas-Plugins.md) | `gsit` | 本人坐姿、造型和爬行状态 | 我现在是 GSit 的坐姿还是爬行状态？ |
| [LibsDisguises](Atlas-Plugins.md) | `libsdisguises` | 本人主伪装类型及第一人称显示 | 我的伪装是什么，我能看见自己的变身吗？ |
| [ViaVersion](Network-Plugins.md) | `viaversion` | 当前协议及服务器版本互通范围 | ViaVersion 识别到我的客户端版本是多少？ |
| [Geyser-Spigot](Network-Plugins.md) | `geyser` | 基岩版会话和桥接版本 | 我现在是通过 Geyser 用基岩版连进来的吗？ |
| [floodgate](Network-Plugins.md) | `floodgate` | 基岩版输入方式及账户关联状态 | Floodgate 识别出我用的是触摸还是手柄？ |
| [TAB](Network-Plugins.md) | `tab` | 本人界面开关和显示组 | TAB 里我的计分板和界面开关是什么状态？ |
| [ProtocolLib](Network-Plugins.md) | `protocollib` | 玩家与服务器协议读数 | 用 ProtocolLib 比对我和服务器的协议号 |
| [voicechat](Network-Plugins.md) | `voicechat` | 语音服务与本人收听、发言和入组权限 | 我能用语音聊天说话、收听和加入小组吗？ |
| [PlayerPoints](Gameplay-Plugins.md) | `playerpoints` | 本人点券与目标缺口 | 我的 PlayerPoints 点券有多少？ |
| [ExcellentEconomy](Gameplay-Plugins.md) | `excellenteconomy` | 多币种目录、本人余额和兑换试算 | ExcellentEconomy 提供哪些货币？ |
| [CMI](Gameplay-Plugins.md) | `cmi` | 本人住宅与在线状态 | 列出我的 CMI 家园 |
| [MythicMobs](Gameplay-Plugins.md) | `mythicmobs` | 可见的自定义怪物与等级 | 我附近能看到哪些 MythicMobs 怪物，几级？ |
| [MMOItems](Gameplay-Plugins.md) | `mmoitems` | 装备栏 RPG 物品识别与套装清单 | 帮我识别手里的 MMOItems 物品 |
| [SuperiorSkyblock2](Gameplay-Plugins.md) | `superiorskyblock` | 本人空岛发展与边界空间 | 我的 SuperiorSkyblock2 空岛发展如何？ |

### 领地、社交与物品

下列 13 个插件直接提供 31 个只读工具。需 `pandagpt.use` 和 `pandagpt.community`，部分查询还检查插件原生权限。仅响应在线玩家本人的提问，不接受指定玩家、坐标或物品编号。详见[各工具的权限、缓存和接口限制](Community-Plugins.md)。

| 插件 | 集成编号 | 工具数 | 查询范围 | 示例 |
|---|---|---|---|---|
| [HuskClaims](Community-Plugins.md) | `huskclaims` | 2 | 当前位置的精确保护类型和本人可用圈地块数 | 脚下的 HuskClaims 地是子领地吗，归我吗？ |
| [HuskHomes](Community-Plugins.md) | `huskhomes` | 2 | 个人住宅上限、免费额度与传送预热状态 | HuskHomes 最多能设几个家，几个免费？ |
| [HuskTowns](Community-Plugins.md) | `husktowns` | 3 | 所在城镇地块、本人城镇职务与聊天圈地偏好 | 我脚下是哪个 HuskTowns 城镇的地块，我能管理这块吗？ |
| [Residence](Community-Plugins.md) | `residence` | 3 | 脚下领地关系、计费尺寸与租售状态 | 这里的 Residence 领地叫什么，是我的吗？ |
| [GriefDefender](Community-Plugins.md) | `griefdefender` | 2 | 脚下保护类别、领地额度与累积进度 | GriefDefender 把这里当荒野还是受保护地块？ |
| [AdvancedRegionMarket](Community-Plugins.md) | `advancedregionmarket` | 2 | 当前区域的报价模式和成员、子区域上限 | 脚下 AdvancedRegionMarket 地块卖掉了吗，一个周期标价多少？ |
| [Parties](Community-Plugins.md) | `parties` | 2 | 本人在线队伍的成员上限状态与升级进度 | 我的 Parties 队伍有多少人，还能招人吗？ |
| [MarriageMaster](Community-Plugins.md) | `marriagemaster` | 2 | 本人游戏内婚姻状态和共享、私聊偏好 | MarriageMaster 记录我在游戏里结婚了吗？ |
| [UltraCosmetics](Community-Plugins.md) | `ultracosmetics` | 3 | 本人外观槽、道具互动开关与宝箱钥匙 | UltraCosmetics 现在给我装备了哪些类型的装扮？ |
| [Minepacks](Community-Plugins.md) | `minepacks` | 2 | 本世界扩展背包访问模式与缓存容量 | 这个世界允许打开 Minepacks 背包吗？ |
| [Slimefun](Community-Plugins.md) | `slimefun` | 3 | 主手粘液科技物品、研究解锁和附魔兼容性 | 我手里的粘液科技物品 ID 和配方类型是什么？ |
| [BreweryX](Community-Plugins.md) | `breweryx` | 3 | 主手酒酿封存、蒸馏状态与角色醉意 | 手里这瓶是 BreweryX 酿的酒吗，封存了吗？ |
| [Bolt](Community-Plugins.md) | `bolt` | 2 | 脚下方块和当前载具的上锁状态 | 我站着的这块方块能上 Bolt 锁吗，已经锁住了吗？ |

## 通过指定 PlaceholderAPI 扩展对接的插件

下列 22 个插件提供 53 个只读工具。需要在同一后端启用目标插件和 PlaceholderAPI，保留 `placeholders` 集成，并在 `/papi list` 中确认对应扩展标识。内置扩展和单独安装的扩展只需启用匹配的一份。玩家需要 `pandagpt.use` 和 `pandagpt.pluginstats`。仅限玩家发起的对话，结果为本人数据或服务器汇总。变量和算法见[扩展字段与计算说明](Expansion-Plugins.md)。

| Bukkit 插件名 | 集成编号 | 扩展标识 | 工具数 | 查询范围 | 示例 |
|---|---|---|---|---|---|
| [AdvancedAchievements](Expansion-Plugins.md) | `advancedachievements` | `aach` | 3 | 成就完成度、工艺和探索里程碑 | 我的 AdvancedAchievements 成就还有几项没解锁？ |
| [ajParkour](Expansion-Plugins.md) | `ajparkour` | `ajpk` | 2 | 随机跑酷纪录和当前参与人数 | ajParkour 我这次还要跳多少下破个人纪录？ |
| [AlonsoLevels](Expansion-Plugins.md) | `alonsolevels` | `alonsolevels` | 2 | 等级档案与下一等级经验缺口 | 我的 AlonsoLevels 等级和累计经验各是多少？ |
| [Autorank](Expansion-Plugins.md) | `autorank` | `autorank` | 1 | 当前晋级路线和可选路径 | 我的 Autorank 哪些晋级路线在进行，哪些满足开启条件？ |
| [BasicQuests](Expansion-Plugins.md) | `basicquests` | `bquests` | 2 | 随机任务队列和首项剩余量 | BasicQuests 我有几项任务，还完成过多少项？ |
| [BeautyQuests](Expansion-Plugins.md) | `beautyquests` | `beautyquests` | 2 | 任务覆盖率、当前任务和重复通关 | BeautyQuests 里我做过哪些比例的任务，还有几个进行中？ |
| [BedWars1058](Expansion-Plugins.md) | `bedwars1058` | `bw1058` | 4 | 起床战争胜率、最终击杀、拆床与场地负载 | BedWars1058 我的总场次和胜率是多少？ |
| [CombatLogX](Expansion-Plugins.md) | `combatlogx` | `combatlogx` | 2 | 战斗标签、倒计时与战斗退出处罚记录 | CombatLogX 我的战斗标记还剩几秒？ |
| [DeluxeCombat](Expansion-Plugins.md) | `deluxecombat` | `deluxecombat` | 3 | 战斗排名、击杀效率和连杀纪录 | 我的 DeluxeCombat 排位和积分是多少？ |
| [DungeonsXL](Expansion-Plugins.md) | `dungeonsxl` | `dxl` | 2 | 副本组队人数和实例负载 | DungeonsXL 我的组、小队副本和当前层各有几人？ |
| [MobHunting](Expansion-Plugins.md) | `mobhunting` | `mobhunting` | 2 | 狩猎统计与随身奖励预算 | 我的 MobHunting 猎杀次数和排名是多少？ |
| [MyPet](Expansion-Plugins.md) | `mypet` | `mypet` | 2 | 宠物成长、生命和饱食状态 | MyPet 我现在这只宠物几级了，有多少经验？ |
| [Parkour](Expansion-Plugins.md) | `parkour` | `parkour` | 3 | 跑酷路线总进度、检查点和代币预算 | Parkour 我还有几条跑酷路线没完成？ |
| [PvPManager](Expansion-Plugins.md) | `pvpmanager` | `pvpmanager` | 3 | 战斗计时、切换冷却和保护状态 | PvPManager 我还在战斗锁定中吗，要等几秒？ |
| [Rankup](Expansion-Plugins.md) | `rankup` | `rankup` | 2 | 升阶和转生的金钱要求 | Rankup 我下一次升阶还差多少钱？ |
| [ScreamingBedWars](Expansion-Plugins.md) | `screamingbedwars` | `bedwars` | 3 | 床战大厅、个人战绩和拆床效率 | ScreamingBedWars 全部场地还有多少空位？ |
| [Statz](Expansion-Plugins.md) | `statz` | `statz` | 3 | 建筑、生产和战斗历史统计 | Statz 我放了多少方块，比挖掉的多吗？ |
| [TNTRun_reloaded](Expansion-Plugins.md) | `tntrun` | `tntrun` | 3 | TNT 跑酷战绩、场地分流与二段跳 | TNTRun 我赢过几次，总胜率是多少？ |
| [VotingPlugin](Expansion-Plugins.md) | `votingplugin` | `votingplugin` | 3 | 投票统计、连续投票与奖励点预算 | VotingPlugin 我这个月投了几票，和上个月相差多少？ |
| [MineChess](Expansion-Plugins.md) | `minechess` | `minechess` | 1 | 国际象棋的胜负和棋及积分折算 | MineChess 按赢一分、和半分算，我的棋局得分率是多少？ |
| [spark](Expansion-Plugins.md) | `spark` | `spark` | 2 | 服务端负载趋势和游戏刻时长 | spark 最近五秒的 TPS 比一分钟均值低了多少？ |
| [Plan](Expansion-Plugins.md) | `plan` | `plan` | 3 | 活跃比例、延迟趋势和游玩会话 | Plan 记录的活跃时长占活跃与挂机总时长的百分之几？ |

## 服主诊断与验收

先在控制台或聊天中运行 `/pandaadmin integrations`，再用 `/pandaadmin integrations Alex` 检查在线普通玩家 Alex。第一行计数取自上次探测成功的集成，可能包含被停用技能对应的集成。诊断只核对探测结果与可用条件，不读取余额、背包内容或地图坐标。

| 状态 | 解释与处理 |
|---|---|
| `Absent` / `plugin disabled` | 后端未安装或插件未启用。检查 Bukkit 注册名、前置依赖和启动日志 |
| `disabled by config` | 核对 `panda.integrations.disabled` 中的集成编号。带 `(placeholders)` 表示上层桥接已关闭 |
| `requires PlaceholderAPI` | 已找到目标插件。确认在同一后端启用 PlaceholderAPI |
| `expansion unavailable or API mismatch` | 核对表中的扩展标识和 `/papi list`，查看启动警告。扩展晚于 PandaGPT 注册时，等它就绪后执行 `/pandaadmin reload` |
| `API mismatch` | 核对插件版本、服务以及专题中的公共 API 签名。仅安装同名插件无法保证兼容 |
| `reload required` / `skill disabled` | 前者表示插件已启用但不在本次探测结果中。后者请检查 `panda.agent.disabled_skills` 和同名自定义技能。配置变更后重载，插件 JAR 变更后完整重启 |
| `Blocked: pandagpt.use` / `no eligible tools` | 先检查基础权限，再看[额外权限](Permissions-and-Admin.md)、插件原生条件和变量拒绝片段。运行 `/pandaadmin status Alex` 核对过滤原因 |
| `skill tools` / `available` | 前者显示全局技能声明，后者显示该玩家此时可用的工具。查询结果仍取决于现场状态和已加载的数据 |

**验收示例**　用普通玩家账号执行 `panda 功能 bedwars1058`，选择胜率示例并发送。对照游戏面板核对胜场和场次。撤销 `pandagpt.pluginstats` 后重新搜索，确认专用工具消失。原插件停用或被替换后旧实例会失效。若上游仍未返回有效读数，保留未知状态，不要把未加载数据计为零。查询结果可能发送给当前模型服务商，请按服务器隐私规则开放。

- [地图、地皮与角色状态](Atlas-Plugins.md) 包含 7 个插件、10 个工具和可复算的 WorldEdit 小屋示例。
- [客户端互通、界面与语音](Network-Plugins.md) 包含 6 个插件、10 个工具和代理层部署限制。
- [经济、家园与 RPG](Gameplay-Plugins.md) 包含 6 个插件、12 个工具，说明了缓存、超时、汇率与权限限制。

## Citizens 至 Multiverse 的权限说明

- **Citizens**：仅查询默认 NPC 注册表中的已生成实体，范围 1–32 格，最多检查 256 个附近实体、输出 12 项。必须在同世界、可见且有视线，PlayerFilter 隐藏的 NPC 不返回。结果不代表 NPC 的交互条件已经满足。
- **Shopkeepers**：查询需要 `shopkeeper.trade`，管理员商店额外检查原生交易权限。附近查询只覆盖实体商店，不枚举告示牌、方块或虚拟商店。报价工具要求玩家已打开自己的有效交易会话，读取当前界面实际显示的报价与附魔；不会打开商店、读取库存容器或执行交易。
- **Quests**：适配 PikaMug Quests 5.x API，需要 `quests.quest`。只查已有玩家记录，查找最多 2048 条、输出最多 10 个任务和每任务 24 个目标。缺失数据为 unknown；原生计数不覆盖所有地点、自定义条件或等待限制，完整任务描述仍以 `/quest` 为准。
- **BentoBox**：读取 BentoBox 核心数据，逐个游戏模式检查 `<游戏模式前缀>island.info`。个人查询限定本人的 UUID，最多检查 128 条、输出 12 个岛；原生 API 可能读取本人的冷缓存。访客视图隐藏岛中心与成员身份。BSkyBlock、AOneBlock 等模式使用相同核心接口；Level、Challenges、OneBlock 专属阶段数据未包含。
- **ItemsAdder / Oraxen**：仅识别本人主手、副手或四个盔甲槽位的物品，传给 API 的是物品副本。ItemsAdder 返回命名空间 ID；Oraxen 保留原始物品 ID，不编造命名空间。名称和 lore 有固定输出限制；不发放、创建物品或重载资源包。
- **Jobs Reborn** (`Jobs`)：进度查询需要 `jobs.command.stats`，目录需要 `jobs.command.browse`，目录条目同时检查 `jobs.use` 与 `jobs.join.<小写职业名>`。读取已缓存的本人档案；目录最多检查 256 项、输出 32 项。加入权限不证明满足职业数量、冷却、收益等其他条件。
- **Multiverse-Core 5**：目录需要 `multiverse.core.list.worlds`，当前位置设置需要 `multiverse.core.info`。遵守原生访问开关、访问权限、隐藏标志，以及目的世界对来源世界的黑名单。最多检查 256 个世界、输出 32 个；不加载世界或区块，不显示未加载世界的出生坐标。世界 PvP/飞行设置不覆盖区域或其他插件限制，目录不保证可以传送。

新增适配通过实际插件的 ClassLoader 校验固定公共 API 的签名，再按需调用。缺少类、方法或不兼容返回类型时跳过适配并记录警告；查询失败返回明确错误。本节列出的工具为独立只读工具，适用受控并发规则。单元测试与官方接口核验已覆盖以上边界，尚未进行安装全部插件的真实 Paper 服务器联调。

接口核验依据：[Citizens API](https://wiki.citizensnpcs.co/API)、[Shopkeepers API](https://github.com/Shopkeepers/Shopkeepers/tree/master/modules/api)、[Quests 公共接口](https://github.com/PikaMug/Quests/tree/master/api)、[BentoBox 开发文档](https://docs.bentobox.world/en/latest/BentoBox/Developer-Documentation/)、[ItemsAdder CustomStack](https://lonedev6.github.io/API-ItemsAdder/dev/lone/itemsadder/api/CustomStack.html)、[Oraxen API](https://docs.oraxen.com/developers/api)、[Jobs API](https://github.com/Zrips/Jobs/wiki/API)、[Multiverse API](https://mvplugins.org/core/developers/developer-api-starter/)。

## 没有专门适配器的插件

如果插件没有专用适配器，先确认是否提供公开的 PlaceholderAPI 变量。用 `list_placeholder_expansions` 查看已注册的通用标识（列表会排除受管前缀），再按扩展文档使用 `resolve_placeholders`。一次最多解析 20 个不同变量，未注册的变量会标为 `[not registered]`。上表的 22 个受管扩展前缀始终由专用工具处理，通用解析器不接受这些前缀。

还可用 `server_plugins` 核对服务器插件、`list_server_commands` 查询玩家可用命令，或用 `search_server_knowledge` 搜索服主写入 `knowledge.md` 的说明。这些信息只能解释玩法，无法证明当前余额或进度。

## 设计原则

| 原则 | 说明 |
|---|---|
| 🔒 **只读** | 集成只读取提问玩家本人的数据或公开信息 |
| ✋ **改变状态需确认** | 付款、传送、圈地等操作通过[命令提案](Command-Proposals.md)完成，必须玩家确认 |
| 🧩 **延迟加载** | 适配器按类名加载，只在插件启用时才触碰其 API |
| 🩹 **版本不兼容不崩溃** | 加载失败只在控制台警告并跳过该集成，不影响插件启动 |
| 📦 **不打包外部插件** | 已有编译期接口保持 provided；可选适配使用公开 API 或校验签名后读取，均使用实际安装的插件 |

## 配置

```yaml
panda:
  integrations:
    disabled: []                  # 例如 [economy, block-history]
    placeholder_denylist: ['ip', 'address', 'password', 'token', 'email', 'uuid']
    block_history_days: 7         # CoreProtect 最多查询几天
```

- `disabled` 使用上表的 73 个集成编号。填写 `bedwars1058` 可停用一个集成，填写 `placeholders` 同时停用通用解析器及全部 22 个专用扩展。更改时保留已有禁用项。
- `placeholder_denylist` 按完整变量名匹配大小写不敏感的子串。通用解析器逐项拦截，专用工具只要有一个必需变量被拦截就整体不可用。配置列表会替换默认值，添加时保留原有隐私片段。
- `block_history_days` 为 1–90 天。CoreProtect 后台查询另需 `pandagpt.blockhistory`（默认 OP）。
- 更多示例见[配置参考](Configuration.md#集成)。使用 `disabled_skills` 隐藏技能时，其他已启用技能仍可声明同一工具。

## 让技能依赖插件

自定义技能可以用 `requires` 声明依赖，未安装时自动隐藏：

```markdown
---
name: shop-guide
description: 本服商店插件的使用方法与常见商品价格。
tools: resolve_placeholders, search_server_knowledge
requires: placeholders, ShopGUIPlus
---
```

`requires` 逐项检查，所有依赖满足时才加载技能。使用表中的小写集成编号要求适配器探测成功。其他名称按 Bukkit 注册的插件名检查启用状态。需要扩展数据时请写集成编号，例如 `requires: bedwars1058`，并在 `tools` 中声明对应的专用工具。

<!-- nav:bottom -->
---

<div align="center">

⬅️ [✨ 创意功能](Creative-Features.md) &nbsp;·&nbsp; [📚 目录](Home.md) &nbsp;·&nbsp; [⚡ 命令提案](Command-Proposals.md) ➡️

</div>
<!-- /nav:bottom -->
