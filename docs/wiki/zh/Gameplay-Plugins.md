<!-- nav:top -->
<div align="right">

🌐 **简体中文** · [English](../en/Gameplay-Plugins.md) · 📖 [README](../../../README.md) · 🏠 [Wiki 首页](Home.md)

</div>
<!-- /nav:top -->

# 经济、家园与 RPG 插件

这 6 个可选集成提供 12 个只读工具。例如，玩家可以用点券余额估算能买几件商品，查询空岛人数上限，或核对身上哪些装备来自 MMOItems。无需为这些工具配置控制台命令或 PlaceholderAPI 表达式。

## 启用与验收

1. 按上游说明安装所需插件及其依赖，完整重启服务器。每个集成单独检测 Bukkit 插件名称和公开 API 签名。下表是核对接口时使用的版本，实际运行还取决于上游插件能否在当前 Paper 与 Java 环境正常启用。
2. 为测试账号保留 `pandagpt.use`，逐项核对下文的权限。优先用普通账号验收。CMI 等插件的原生命令权限也可能开放更广的管理功能，授权前请审查其范围。
3. 用 `/pandaadmin status <在线玩家>` 检查工具名称及过滤原因。按下文示例向 Panda 提问，触发词替换为本服配置。可与上游插件界面中的本人数据交叉核对。
4. 关闭整个集成时，将其编号添加到 `panda.integrations.disabled`，例如 `[playerpoints, cmi]`。只关闭内置技能时使用 `panda.agent.disabled_skills`，名称与编号相同。技能文件位于 `plugins/PandaGPT/skills/<编号>.md`。修改后执行 `/pandaadmin reload`。其他自定义技能可能仍引用同一个工具。

| Bukkit 插件名 | 集成编号 | 参考接口与版本 |
|---|---|---|
| PlayerPoints | `playerpoints` | [3.3.5](https://modrinth.com/plugin/playerpoints/version/Jgohk2ua) · [余额与缓存](https://github.com/Rosewood-Development/PlayerPoints/blob/master/src/main/java/org/black_ixx/playerpoints/manager/DataManager.java) |
| ExcellentEconomy | `excellenteconomy` | [2.8 系列](https://github.com/nulli0n/ExcellentEconomy/blob/master/build.gradle.kts) · [账户接口](https://github.com/nulli0n/ExcellentEconomy/blob/master/src/main/java/su/nightexpress/excellenteconomy/ExcellentEconomyProvider.java) · [货币规则](https://github.com/nulli0n/ExcellentEconomy/blob/master/src/main/java/su/nightexpress/excellenteconomy/api/currency/ExcellentCurrency.java) |
| CMI | `cmi` | [API 9.8.6.4](https://github.com/Zrips/CMI-API/blob/master/pom.xml) · [CMIUser](https://github.com/Zrips/CMI-API/blob/master/src/com/Zrips/CMI/Containers/CMIUser.java) |
| SuperiorSkyblock2 | `superiorskyblock` | [2026.4 开发线](https://github.com/BG-Software-LLC/SuperiorSkyblock2/blob/dev/build.gradle) · [API 19](https://github.com/BG-Software-LLC/SuperiorSkyblock2/blob/dev/API/src/main/java/com/bgsoftware/superiorskyblock/api/SuperiorSkyblockAPI.java) · [Island](https://github.com/BG-Software-LLC/SuperiorSkyblock2/blob/dev/API/src/main/java/com/bgsoftware/superiorskyblock/api/island/Island.java) |
| MythicMobs | `mythicmobs` | [5.14.0](https://modrinth.com/plugin/mythicmobs/version/ionz4v5c) · [MythicBukkit API](https://wiki.mythiccraft.io/mythicmobs/API) |
| MMOItems | `mmoitems` | [6.10.1-SNAPSHOT，构建 70](https://nexus.phoenixdevt.fr/repository/maven-public/net/Indyuce/MMOItems-API/6.10.1-SNAPSHOT/maven-metadata.xml) · [MMOItems API](https://gitlab.com/phoenix-dvpmt/mmoitems/-/blob/master/MMOItems-API/src/main/java/net/Indyuce/mmoitems/MMOItems.java) |

**数据边界**　玩家必须在线。每次调用会复查权限和当前插件实例。所有工具均拒绝额外字段，包括玩家名、UUID 和他人岛屿编号。工具结果可随对话发送给所配置的模型，家园名、余额、装备说明和怪物内部编号也在此范围内。请根据[隐私与安全说明](Privacy-and-Security.md)决定开放范围。

## PlayerPoints 点券

两个工具均要求 [`playerpoints.me`](https://github.com/Rosewood-Development/PlayerPoints/blob/master/src/main/resources/plugin.yml)。

| 工具 | 参数与结果 | 示例 |
|---|---|---|
| `playerpoints_balance` | 无参数。读取本人的当前点券余额 | panda 我有多少 PlayerPoints 点券？ |
| `playerpoints_budget` | `price` 为单价，整数 1 至 10 亿。可选 `quantity` 为件数，整数 1 至 100 万，默认 1。返回总价、缺口和按该单价最多能买几件 | panda 每把钥匙 120 点券，买 3 把还差多少？ |

假设余额为 250，第二个示例会得到总价 360、缺口 110、最多可买 2 把。单价由问题提供，工具不会核对商店库存、折扣或实际下单。

上游 `look(UUID)` 在缓存未命中时可能同步访问数据库。适配器将查询放到虚拟线程，最多同时进行 4 次查询，等待上限 3 秒。返回前在服务器线程复核登录会话和权限。超时会放弃结果，底层查询可能仍在结束中。遇到异常的零余额，先检查 PlayerPoints 数据源和缓存。

## ExcellentEconomy 多币种

需要 `excellenteconomy.command.currency.balance`，并通过每个相关币种的 `hasPermission(player)` 检查。报价另需 `excellenteconomy.command.currency.exchange`。升级旧版 CoinsEngine 时请先阅读[官方迁移指南](https://nightexpressdev.com/excellenteconomy/upgrade-guide/)，适配器按 `ExcellentEconomy` 名称加载。

| 工具 | 参数与结果 | 示例 |
|---|---|---|
| `excellent_currencies` | 无参数。最多检查 128 种货币，返回至多 20 个可访问币种的 ID、名称、符号和小数支持标记 | panda 我能用哪些 ExcellentEconomy 币种？哪些支持小数？ |
| `excellent_balance` | `currency` 为可访问的币种 ID，最长 80 个字符。返回本人的缓存余额 | panda 我的 gold 余额是多少？ |
| `excellent_exchange_quote` | `from` 和 `to` 为不同的可访问币种 ID，各最长 80 个字符。`amount` 为大于 0 且不超过 10 亿的源币金额 | panda 用 ExcellentEconomy 的 10.8 gold 兑换 silver，预计能到手多少？会超上限吗？ |

先查币种目录，再把示例中的 `gold`、`silver` 替换为本服 ID。报价会核对操作开关和兑换方向，按上游规则计算取整后成本 `rounded_cost`、预计到账 `expected_payout`、源币缺口 `source_shortfall` 和目标余额是否在上限内 `within_target_limit`。报价不扣款、锁价或预留额度。账户查询只使用 `getCachedUserData(UUID)`，资料尚未加载时会报告不可用。

## CMI 家园与状态

按当前账号 UUID 从已加载的用户表读取，跳过离线档案。详见 [CMI 原生权限](https://www.zrips.net/cmi/permissions/)。

| 工具 | 权限 | 参数与结果 | 示例 |
|---|---|---|---|
| `cmi_homes` | `cmi.command.homes` | 无参数。返回本人家园总数和最多 24 个名称，省略坐标，不触发传送 | panda 我在 CMI 的家都叫什么？ |
| `cmi_status` | `cmi.command.info` | 无参数。仅返回挂机、飞行、禁言、监禁四个布尔值，省略原因及操作人 | panda CMI 现在把我标成挂机了吗？ |

## SuperiorSkyblock2 空岛

两个工具均要求 `superior.island.show`，通过 `getPlayer(Player).getIsland()` 选择自己所属的岛。参观他人空岛时仍然查询自己的岛。未加入任何岛会明确提示。不会读取银行、成员身份或访客记录。

| 工具 | 参数与结果 | 示例 |
|---|---|---|
| `superior_island` | 无参数。返回岛名、当前等级、访客锁定状态与评分次数 | panda 我的 SuperiorSkyblock2 空岛几级？访客能进吗？ |
| `superior_limits` | 无参数。返回按越界建造设置计算的半径、忽略该设置时的半径，以及成员、协作者和传送点上限 | panda 我的空岛最多能加多少成员和协作者？半径多少？ |

三项数量上限中的 `-1` 表示无限制。计算剩余名额还需要已用数量。半径以方块计，单个位置是否可建造还取决于岛屿权限及保护规则。

## MythicMobs 附近怪物

`mythicmobs_nearby` 需要 `pandagpt.mythicmobs`，默认仅 OP。可选参数 `radius` 为 1 至 16 的整数，默认 12，以双方眼睛之间的方块距离计算。

> panda 附近 8 格内有哪些 MythicMobs？按距离告诉我名字和等级。

工具检查同世界存活的非玩家生物，要求客户端已跟踪、玩家可见、实体未隐身且视线无阻挡。两者之间矩形范围内的区块必须已加载并发送给该玩家。检查覆盖所有方向，可能包含身后目标。仅在最先遇到的 128 个候选实体中选取最多 24 个生物检查，按距离排列已找到的最多 8 条记录，包含内部 ID、显示名、等级和距离。空列表无法保证周围安全。不会读取刷怪点、掉落表或技能配置。

## MMOItems 装备

两个工具均要求 `pandagpt.mmoitems`，默认仅 OP。工具读取装备副本，使用 `getTypeName(ItemStack)` 和 `getID(ItemStack)` 识别物品。结果不包含原始标签。

| 工具 | 参数与结果 | 示例 |
|---|---|---|
| `mmoitems_equipment` | 无参数。检查双手及四个护甲栏位，分别返回 `类型:ID`、`empty` 或 `unidentified` | panda 我身上哪几个槽位是 MMOItems 装备？ |
| `mmoitems_item` | 可选 `slot`，默认 `mainhand`。识别成功时返回类型、ID、物品材质、数量、已有名称、最多 6 行描述和适用的原版损伤值 | panda 帮我看看副手这件 MMOItems 装备的编号和说明。 |

`slot` 可用值为 `mainhand`、`offhand`、`helmet`、`chestplate`、`leggings` 和 `boots`。`unidentified` 表示无法取得完整的类型和编号。额外饰品槽、套装效果和自定义耐久需要在上游界面核对。

## 排错清单

| 现象 | 建议检查 |
|---|---|
| 工具未注册 | 确认上游依赖和插件启用日志、Bukkit 插件名及 API 版本。替换插件后完整重启。核对禁用编号和技能文件中的 `requires` |
| 管理员可用、普通玩家不可用 | 对目标玩家执行 `/pandaadmin status <在线玩家>`，逐项核验基础权限、上游节点及币种权限，避免通过授权 OP 排错 |
| 结果包含 `partial=true` | 达到了扫描或返回数量限制。怪物查询可缩小半径，币种和家园完整列表请查看原插件界面 |
| 资料不可用或会话已过期 | 等待上游完成登录加载，检查数据源、延迟和插件启用状态后重试。此时无法判断余额或家园数 |
| 报价失败 | 检查币种 ID、兑换方向、开关和最小有效金额。取整后为零也会拒绝报价 |

<!-- nav:bottom -->
---

<div align="center">

[🔌 插件集成](Plugin-Integrations.md) &nbsp;·&nbsp; [📚 目录](Home.md) &nbsp;·&nbsp; [🧩 技能与提示词](Skills-and-Prompts.md)

</div>
<!-- /nav:bottom -->
