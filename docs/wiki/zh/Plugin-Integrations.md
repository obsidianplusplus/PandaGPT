<!-- nav:top -->
<div align="right">

🌐 **简体中文** · [English](../en/Plugin-Integrations.md) · 📖 [README](../../../README.md) · 🏠 [Wiki 首页](Home.md)

</div>
<!-- /nav:top -->

# 🔌 插件集成

PandaGPT 提供 **38 个可选插件适配器**。按需在同一台 Paper 后端安装，插件已启用、接口兼容、技能已加载且玩家获得权限后才提供对应工具。未安装的集成会被跳过。

## 支持列表

| 插件 | 集成编号 | Agent 能做什么 | 示例 |
|---|---|---|---|
| 💰 **Vault**（及 EssentialsX、CMI 等经济插件） | `economy` | 余额、能否买得起、权限组与聊天前缀 | “我买得起钻石剑吗？” |
| 🧩 **PlaceholderAPI** | `placeholders` | 解析变量，读取任务、职业、商店、排行榜、统计等数千个扩展 | “我的每日任务做完了吗？” |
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
| ⛏️ **Jobs Reborn** | `jobs` | 本人的职业等级、经验，以及有原生加入权限的职业目录 | “我的矿工职业还差多少经验？” |
| 🌐 **Multiverse-Core 5** | `multiverse` | 可见世界、原生访问范围、模式、PvP、飞行与进入费用 | “有哪些世界？这里能飞吗？” |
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

## 服主诊断与验收

在游戏里发送 `panda 插件`，可以浏览当前账号已获授权且有可用工具的插件。管理员在控制台或聊天中使用 `/pandaadmin integrations` 查询全局状态，再运行 `/pandaadmin integrations Alex` 查看在线玩家 Alex 的可用工具。全局计数代表上次成功探测的适配器数。检测命令不会读取玩家余额、背包或地图坐标。

| 状态 | 含义与处理 |
|---|---|
| `Absent` / `plugin disabled` | 后端未安装或插件未成功启用。检查 Bukkit 插件名称与依赖，检查启动日志，重启后复查 |
| `disabled by config` | 检查 `panda.integrations.disabled` 中的集成编号 |
| `API mismatch` | 插件类、服务或公共方法不兼容。核对下方专题的接口依据和启动警告，不要仅看插件名称 |
| `reload required` / `skill disabled` | 先检查 `panda.agent.disabled_skills` 及同名自定义技能。配置变更后 `/pandaadmin reload`，插件 JAR 变更后应完整重启 |
| `Blocked` / `no eligible tools` | 先检查 `pandagpt.use`，再核对额外权限和插件本身的使用条件。`/pandaadmin status Alex` 可用于交叉检查 |
| `skill tools` / `available` | 前者为全局技能中声明的工具，后者是该玩家当前能用的工具。查询结果还取决于地图、个人资料、手持物品等现场条件 |

**建议验收顺序**　用普通玩家账号尝试一次成功查询和一次无权限查询，再撤销权限重新搜索。热停用或替换插件后，旧实例的工具会被拒绝。更新插件时请完整重启。工具结果可能发往当前选择的模型服务商，应按服务器的数据政策关闭不需要的集成。

- [地图、地皮与角色状态](Atlas-Plugins.md) 包含 7 个插件、10 个工具和可复算的 WorldEdit 小屋示例。
- [客户端互通、界面与语音](Network-Plugins.md) 包含 6 个插件、10 个工具和代理层部署限制。
- [经济、家园与 RPG](Gameplay-Plugins.md) 包含 6 个插件、12 个工具，说明了缓存、超时、汇率与权限限制。

## Citizens 至 Multiverse 的权限说明

- **Citizens**：仅查询默认 NPC 注册表中的已生成实体，范围 1–32 格，最多检查 256 个附近实体、输出 12 项。必须在同世界、可见且有视线，PlayerFilter 隐藏的 NPC 不返回。结果不代表 NPC 的交互条件已经满足。
- **Shopkeepers**：查询需要 `shopkeeper.trade`，管理员商店额外检查原生交易权限。附近查询只覆盖实体商店，不枚举告示牌、方块或虚拟商店。报价工具要求玩家已打开自己的有效交易会话，读取当前界面实际显示的报价与附魔；不会打开商店、读取库存容器或执行交易。
- **Quests**：适配 PikaMug Quests 5.x API，需要 `quests.quest`。只查已有玩家记录，查找最多 2048 条、输出最多 10 个任务和每任务 24 个目标。缺失数据为 unknown；原生计数不覆盖所有地点、自定义条件或等待限制，完整任务描述仍以 `/quest` 为准。
- **BentoBox**：读取 BentoBox 核心数据，逐个游戏模式检查 `<游戏模式前缀>island.info`。个人查询限定本人的 UUID，最多检查 128 条、输出 12 个岛；原生 API 可能读取本人的冷缓存。访客视图隐藏岛中心与成员身份。BSkyBlock、AOneBlock 等模式使用相同核心接口；Level、Challenges、OneBlock 专属阶段数据未包含。
- **ItemsAdder / Oraxen**：仅识别本人主手、副手或四个盔甲槽位的物品，传给 API 的是物品副本。ItemsAdder 返回命名空间 ID；Oraxen 保留原始物品 ID，不编造命名空间。名称和 lore 有固定输出限制；不发放、创建物品或重载资源包。
- **Jobs Reborn**：进度查询需要 `jobs.command.stats`，目录需要 `jobs.command.browse`，目录条目同时检查 `jobs.use` 与 `jobs.join.<小写职业名>`。读取已缓存的本人档案；目录最多检查 256 项、输出 32 项。加入权限不证明满足职业数量、冷却、收益等其他条件。
- **Multiverse-Core 5**：目录需要 `multiverse.core.list.worlds`，当前位置设置需要 `multiverse.core.info`。遵守原生访问开关、访问权限、隐藏标志，以及目的世界对来源世界的黑名单。最多检查 256 个世界、输出 32 个；不加载世界或区块，不显示未加载世界的出生坐标。世界 PvP/飞行设置不覆盖区域或其他插件限制，目录不保证可以传送。

新增适配通过实际插件的 ClassLoader 校验固定公共 API 的签名，再按需调用。缺少类、方法或不兼容返回类型时跳过适配并记录警告；查询失败返回明确错误。本节列出的工具为独立只读工具，适用受控并发规则。单元测试与官方接口核验已覆盖以上边界，尚未进行安装全部插件的真实 Paper 服务器联调。

接口核验依据：[Citizens API](https://wiki.citizensnpcs.co/API)、[Shopkeepers API](https://github.com/Shopkeepers/Shopkeepers/tree/master/modules/api)、[Quests 公共接口](https://github.com/PikaMug/Quests/tree/master/api)、[BentoBox 开发文档](https://docs.bentobox.world/en/latest/BentoBox/Developer-Documentation/)、[ItemsAdder CustomStack](https://lonedev6.github.io/API-ItemsAdder/dev/lone/itemsadder/api/CustomStack.html)、[Oraxen API](https://docs.oraxen.com/developers/api)、[Jobs API](https://github.com/Zrips/Jobs/wiki/API)、[Multiverse API](https://mvplugins.org/core/developers/developer-api-starter/)。

## 没有专门适配器的插件

**BetonQuest、其他商店、拍卖行、每日奖励、排行榜……** 也能用：

1. **PlaceholderAPI**：几乎所有插件都提供 PAPI 变量，Agent 可以通过 `resolve_placeholders` 读取；
2. **`server_plugins`**：了解服务器安装了什么；
3. **`list_server_commands`**：了解玩家可用的命令；
4. **`knowledge.md`**：服主写下的玩法说明。

`quests-and-jobs` 与 `teleport` 技能会指导 Agent 组合这些手段。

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

- **`disabled`**：可选值 `economy placeholders ranks regions claims towny lands essentials block-history mcmmo auraskills citizens shopkeepers quests bentobox itemsadder oraxen jobs multiverse`。
- **`placeholder_denylist`**：变量名包含这些片段时一律不解析，防止泄露 IP、邮箱等隐私。
- **CoreProtect** 查询在后台线程执行，且需要 `pandagpt.blockhistory` 权限（默认仅 OP）。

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

`requires` 可以写集成编号，也可以写插件名（按 `plugin.yml` 中的名字判断是否启用）。

<!-- nav:bottom -->
---

<div align="center">

⬅️ [✨ 创意功能](Creative-Features.md) &nbsp;·&nbsp; [📚 目录](Home.md) &nbsp;·&nbsp; [⚡ 命令提案](Command-Proposals.md) ➡️

</div>
<!-- /nav:bottom -->
