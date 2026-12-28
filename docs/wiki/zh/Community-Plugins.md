<!-- nav:top -->
<div align="right">

🌐 **简体中文** · [English](../en/Community-Plugins.md) · 📖 [README](../../../README.md) · 🏠 [Wiki 首页](Home.md)

</div>
<!-- /nav:top -->

# 地区、社交、扩展背包与物品

本组 **13 个可选插件、31 个只读工具**。适用于本人角色、手中物品、所乘载具或当前位置的即时问答。所有方法都由服务端预设，模型没有可选玩家、坐标、物品编号、类名或方法名参数。

## 安装与权限

1. 在运行 PandaGPT 的同一 Paper 后端安装目标插件及其依赖，确认该版本能独立启动，再重启后端。只安装想用的插件即可。
2. 保留 `pandagpt.use`，向授权玩家单独授予 `pandagpt.community`（默认 OP）。下表列出还需通过的原生权限。`—` 表示 PandaGPT 没有再要求固定节点，世界状态、个人档案与现场条件仍有效。勿为了测试而给普通玩家 OP。
3. 用 `/pandaadmin integrations Alex` 核对在线测试账号。玩家发送 `panda 插件` 或 `panda 功能 HuskHomes` 可查看实际可用示例。只有主动发起的玩家对话可使用这些工具，自动建议无法读取。
4. 若要关闭某项适配，把其 ID 加入 `panda.integrations.disabled`。仅关闭技能时设置 `panda.agent.disabled_skills`。请合并已有列表，下面的例子同时关闭婚姻和游戏酒酿查询。配置更新后运行 `/pandaadmin reload`。

```yaml
panda:
  integrations:
    disabled: [marriagemaster, breweryx]
```

工具结果可能随对话发往本服选用的模型服务商。只开放符合本服隐私约定的项目。所有读取都会再检查插件实例、本人身份、在线状态及权限。不返回其他玩家姓名、UUID、聊天内容、背包清单或会员名单。城镇和领地名称来自第三方数据，应视作普通文本。

## 接口与限制

以下链接固定到核验时的上游版本。每个 ID 也对应同名技能。所有工具参数均为空对象 `{}`。插件版本无法匹配公开 API 时跳过该适配器并在启动时记录警告。

### HuskClaims · `huskclaims`

[BukkitHuskClaimsAPI](https://github.com/WiIIiam278/HuskClaims/blob/00aef85a3f8a5dea447b5d64178bd0c8debbf84b/bukkit/src/main/java/net/william278/huskclaims/api/BukkitHuskClaimsAPI.java) · [HuskClaimsAPI](https://github.com/WiIIiam278/HuskClaims/blob/00aef85a3f8a5dea447b5d64178bd0c8debbf84b/common/src/main/java/net/william278/huskclaims/api/HuskClaimsAPI.java) · [Claim](https://github.com/WiIIiam278/HuskClaims/blob/00aef85a3f8a5dea447b5d64178bd0c8debbf84b/common/src/main/java/net/william278/huskclaims/claim/Claim.java)

| 工具 ID | 额外权限 | 实际输出与限制 | 示例 |
|---|---|---|---|
| `huskclaims_here` | `huskclaims.command.claimslist` | 查询脚下精确领地，区分禁圈世界、无匹配、子领地、管理领地和本人所有权。成员身份与建造权限另行判断。 | panda 脚下的 HuskClaims 地是子领地吗，归我吗？ |
| `huskclaims_blocks` | `huskclaims.command.claimblocks` | 读取本人在线缓存中的圈地块余额。没有换算成可圈地面积或考虑领地形状、最小尺寸等限制。 | panda 我还有多少 HuskClaims 圈地块？ |

### HuskHomes · `huskhomes`

[HuskHomesAPI](https://github.com/WiIIiam278/HuskHomes/blob/deda09a635648f0dd891cc61d892839c88f08295/bukkit/src/main/java/net/william278/huskhomes/api/HuskHomesAPI.java) · [BaseHuskHomesAPI](https://github.com/WiIIiam278/HuskHomes/blob/deda09a635648f0dd891cc61d892839c88f08295/common/src/main/java/net/william278/huskhomes/api/BaseHuskHomesAPI.java)

| 工具 ID | 额外权限 | 实际输出与限制 | 示例 |
|---|---|---|---|
| `huskhomes_limits` | `huskhomes.command.sethome` | 分别报告最多住宅数、可免费设置数和最多公开数。三个值都是上限，不能相加，也无法据此得出还剩多少名额。 | panda HuskHomes 最多能设几个家，几个免费？ |
| `huskhomes_warmup` | `huskhomes.command.home` | 查看此刻是否正在传送预热。没有目的地、冷却时间或倒计时，返回 false 也无法证明传送成功。 | panda 我还在等 HuskHomes 传送预热吗？ |

### HuskTowns · `husktowns`

[BukkitHuskTownsAPI](https://github.com/WiIIiam278/HuskTowns/blob/75becf7a2766a1423dade3a1d838f748fa7b7ddf/bukkit/src/main/java/net/william278/husktowns/api/BukkitHuskTownsAPI.java) · [TownClaim](https://github.com/WiIIiam278/HuskTowns/blob/75becf7a2766a1423dade3a1d838f748fa7b7ddf/common/src/main/java/net/william278/husktowns/claim/TownClaim.java) · [Claim](https://github.com/WiIIiam278/HuskTowns/blob/75becf7a2766a1423dade3a1d838f748fa7b7ddf/common/src/main/java/net/william278/husktowns/claim/Claim.java)

| 工具 ID | 额外权限 | 实际输出与限制 | 示例 |
|---|---|---|---|
| `husktowns_plot` | `husktowns.command.town` | 返回当前城镇名和区块类型。只有 PLOT 类型才读取本人的成员与管理标志，不据此推断通行、拆建权限。 | panda 我脚下是哪个 HuskTowns 城镇的地块，我能管理这块吗？ |
| `husktowns_membership` | `husktowns.command.town` | 返回本人所属城镇、职务、城镇等级和总认领数。离开自己的城镇后仍可查询。 | panda 我在 HuskTowns 是什么职务，城镇几级了？ |
| `husktowns_modes` | `husktowns.command.town` | 检查自动圈地、默认城镇聊天和消息开关。上游在偏好尚未加载时可能返回默认值，不能断言玩家曾手动修改。 | panda HuskTowns 在自动圈地吗，我打开城镇聊天了吗？ |

### Residence · `residence`

[ClaimedResidence](https://github.com/Zrips/Residence/blob/a7a74cc97e156c7fccc7b3f176c3206e89d433ba/src/main/java/com/bekvon/bukkit/residence/protection/ClaimedResidence.java)

| 工具 ID | 额外权限 | 实际输出与限制 | 示例 |
|---|---|---|---|
| `residence_here` | `residence.command.info` | 报告当前区域名称、是否子区以及本人是否拥有。不会列出其他所有者名称，子区和父领地的授权可能不同。 | panda 这里的 Residence 领地叫什么，是我的吗？ |
| `residence_size` | `residence.command.info` | 读取领地的选区总数和插件定义的大小。超过 256 个选区时只报数量。计费设置决定是否计算高度，未经核实不标成立方格。 | panda 这个 Residence 领地有几块选区，计费大小是多少？ |
| `residence_market` | `residence.command.info` | 核对正在招租、已出租、在售三个独立标志。未知租期、金额与交易条件，不能据此确认可购或可续租。 | panda 脚下的 Residence 正在招租还是出售？ |

### GriefDefender · `griefdefender`

[Core](https://github.com/bloodmc/GriefDefenderAPI/blob/67349048cf72c1fff98eef27780f8dfa5baff5d6/src/main/java/com/griefdefender/api/Core.java) · [PlayerData](https://github.com/bloodmc/GriefDefenderAPI/blob/67349048cf72c1fff98eef27780f8dfa5baff5d6/src/main/java/com/griefdefender/api/data/PlayerData.java) · [Claim](https://github.com/bloodmc/GriefDefenderAPI/blob/67349048cf72c1fff98eef27780f8dfa5baff5d6/src/main/java/com/griefdefender/api/claim/Claim.java)

| 工具 ID | 额外权限 | 实际输出与限制 | 示例 |
|---|---|---|---|
| `griefdefender_here` | — | 根据当前世界与脚下格读取荒野、管理区、子区、城镇及本人所有权。世界未启用保护时单独提示，API 没返回领地时保持未知。 | panda GriefDefender 把这里当荒野还是受保护地块？ |
| `griefdefender_budget` | — | 读取本人在本世界的剩余额度、累计值、奖励块和每小时累计速度。余额以插件返回值为准，避免重复计算奖励。 | panda 我还剩多少 GriefDefender 圈地额度，每小时能积累多少？ |

### AdvancedRegionMarket · `advancedregionmarket`

[RegionManager](https://github.com/alex9849/advanced-region-market/blob/81b002c139ed373f3415ec405b90f46827eb57e2/advancedregionmarket/src/main/java/net/alex9849/arm/regions/RegionManager.java) · [Region](https://github.com/alex9849/advanced-region-market/blob/81b002c139ed373f3415ec405b90f46827eb57e2/advancedregionmarket/src/main/java/net/alex9849/arm/regions/Region.java)

| 工具 ID | 额外权限 | 实际输出与限制 | 示例 |
|---|---|---|---|
| `arm_offer` | `arm.member.info` | 只在当前位置恰好匹配一个市场区域时，报告交易类型、售出标志和插件的每周期报价。多重区域不猜价格，不承诺可以成交。 | panda 脚下 AdvancedRegionMarket 地块卖掉了吗，一个周期标价多少？ |
| `arm_limits` | `arm.member.info` | 只在单一区域内读取成员总上限、子区域开关和子区数量上限。保留原始负值，不能据此推算剩余名额。 | panda 这个 ARM 地块能加几个人，能建多少子区域？ |

### Parties · `parties`

[PartiesAPI](https://github.com/AlessioDP/Parties/blob/97b03f25f054c2d47f4adae41b9b07f64357165d/api/src/main/java/com/alessiodp/parties/api/interfaces/PartiesAPI.java) · [Party](https://github.com/AlessioDP/Parties/blob/97b03f25f054c2d47f4adae41b9b07f64357165d/api/src/main/java/com/alessiodp/parties/api/interfaces/Party.java)

| 工具 ID | 额外权限 | 实际输出与限制 | 示例 |
|---|---|---|---|
| `parties_roster` | `parties.user.info` | 读取本人队伍总人数、是否本人带队、开放和满员标志。没有名单或在线数，开放不保证具备所有加入条件。 | panda 我的 Parties 队伍有多少人，还能招人吗？ |
| `parties_level` | `parties.user.info` | 读取当前等级和本级经验进度，按下一等级阈值减当前进度计算缺口，最低为零。阈值不大于零时不作升级预测。 | panda 我的 Parties 队伍距离升级还差多少经验？ |

### MarriageMaster · `marriagemaster`

[MarriageMaster](https://github.com/GeorgH93/MarriageMaster/blob/ee802e090f574c7273fcd5909cc15278c77abb21/MarriageMaster/src/at/pcgamingfreaks/MarriageMaster/Bukkit/MarriageMaster.java) · [MarriagePlayer](https://github.com/GeorgH93/MarriageMaster/blob/ee802e090f574c7273fcd5909cc15278c77abb21/API/MarriageMaster-API-Common/src/at/pcgamingfreaks/MarriageMaster/API/MarriagePlayer.java)

| 工具 ID | 额外权限 | 实际输出与限制 | 示例 |
|---|---|---|---|
| `marriage_status` | `marry.info` | 只在已加载的游戏婚姻记录中核对本人状态和伴侣数。未找到缓存仅代表本次没有匹配的已加载对象，不足以确认未婚。 | panda MarriageMaster 记录我在游戏里结婚了吗？ |
| `marriage_privacy` | `marry.info` | 只读取本人的背包共享和默认私聊设置。没有已加载的本人婚姻记录时不可用，不读取聊天内容、物品或伴侣资料。 | panda MarriageMaster 的共享背包和默认私聊开着吗？ |

### UltraCosmetics · `ultracosmetics`

[UltraPlayerManager](https://github.com/iSach/UltraCosmetics/blob/70898b5b53fb7a78d5c0aee6d5fe9cac16a0cf39/core/src/main/java/be/isach/ultracosmetics/player/UltraPlayerManager.java) · [UltraPlayer](https://github.com/iSach/UltraCosmetics/blob/70898b5b53fb7a78d5c0aee6d5fe9cac16a0cf39/core/src/main/java/be/isach/ultracosmetics/player/UltraPlayer.java)

| 工具 ID | 额外权限 | 实际输出与限制 | 示例 |
|---|---|---|---|
| `cosmetics_slots` | — | 列出已装备的宠物、坐骑、变身、帽子、粒子、道具、表情类别，另报套装标志。未装备不代表未拥有。 | panda UltraCosmetics 现在给我装备了哪些类型的装扮？ |
| `cosmetics_gadgets` | — | 检查本人的道具开关和能否被他人道具命中，不能据此推断当前冷却或具体道具是否解锁。 | panda 为什么 UltraCosmetics 道具打不到我，互动开关开了吗？ |
| `cosmetics_treasure` | — | 报告本人的宝箱钥匙数与通知开关。没有货币余额，不执行购买、开箱或领奖。 | panda 我还剩多少 UltraCosmetics 宝箱钥匙，提醒开着吗？ |

### Minepacks · `minepacks`

[MinepacksPlugin](https://github.com/GeorgH93/Minepacks/blob/2222625f500b495caf078f63feade91350583160/Minepacks-API/src/at/pcgamingfreaks/Minepacks/Bukkit/API/MinepacksPlugin.java) · [Backpack](https://github.com/GeorgH93/Minepacks/blob/2222625f500b495caf078f63feade91350583160/Minepacks-API/src/at/pcgamingfreaks/Minepacks/Bukkit/API/Backpack.java)

| 工具 ID | 额外权限 | 实际输出与限制 | 示例 |
|---|---|---|---|
| `minepacks_access` | `backpack.use` | 核对当前世界黑名单模式及玩家当前游戏模式是否允许使用。None 代表没有世界限制，还可能存在冷却或其他条件。 | panda 这个世界允许打开 Minepacks 背包吗？ |
| `minepacks_space` | `backpack.use` | 仅在允许的世界、游戏模式下读取本人缓存的 1–54 格背包。只数占用和空格，不打开容器，不列物品名，空格数未包含半组余量。 | panda 我自己的 Minepacks 背包还有几个空格？ |

### Slimefun · `slimefun`

[SlimefunItem](https://github.com/Slimefun/Slimefun4/blob/5374034c8713248909e60e6855c6f745fd7ca676/src/main/java/io/github/thebusybiscuit/slimefun4/api/items/SlimefunItem.java) · [PlayerProfile](https://github.com/Slimefun/Slimefun4/blob/5374034c8713248909e60e6855c6f745fd7ca676/src/main/java/io/github/thebusybiscuit/slimefun4/api/player/PlayerProfile.java)

| 工具 ID | 额外权限 | 实际输出与限制 | 示例 |
|---|---|---|---|
| `slimefun_identity` | — | 以主手物品副本识别启用且未隐藏的粘液科技物品 ID 和配方类型键。不能据此还原配方或证明有使用权限。 | panda 我手里的粘液科技物品 ID 和配方类型是什么？ |
| `slimefun_research` | — | 区分未设置或未启用研究与尚未解锁。启用时只读本人已缓存研究档案，报告是否解锁与配置费用原值，不推测费用单位。 | panda 手上这件粘液科技的研究我解锁了没？ |
| `slimefun_enchanting` | — | 查询物品自身允许附魔和祛魔的两个标志。单项附魔兼容性、冲突、铁砧费用仍需另查。 | panda 这件 Slimefun 工具允许附魔或祛魔吗？ |

### BreweryX · `breweryx`

[BreweryApi](https://github.com/BreweryTeam/BreweryX/blob/0ceed4aa933012c049dc69ad84c565ad2c7ceb63/src/main/java/com/dre/brewery/api/BreweryApi.java) · [Brew](https://github.com/BreweryTeam/BreweryX/blob/0ceed4aa933012c049dc69ad84c565ad2c7ceb63/src/main/java/com/dre/brewery/Brew.java) · [BPlayer](https://github.com/BreweryTeam/BreweryX/blob/0ceed4aa933012c049dc69ad84c565ad2c7ceb63/src/main/java/com/dre/brewery/BPlayer.java)

| 工具 ID | 额外权限 | 实际输出与限制 | 示例 |
|---|---|---|---|
| `breweryx_seal` | `brewery.cmd.info` | 通过主手物品副本检查酒酿识别、封存和不可变状态。隐藏配方、原料与私人标签。 | panda 手里这瓶是 BreweryX 酿的酒吗，封存了吗？ |
| `breweryx_distill` | `brewery.cmd.info` | 核对还能否蒸馏，允许时才给出下一轮配置时长的原始值。保留上游单位，不当作实时倒计时。 | panda 我手里这瓶 BreweryX 酒还能蒸馏吗？ |
| `breweryx_effect` | `brewery.cmd.info` | 只读取游戏内提问角色的醉意数值。无活跃记录时明确说明，不当作零值，也不涉及现实饮酒建议。 | panda 我的游戏角色在 BreweryX 里还有多少醉意？ |

### Bolt · `bolt`

[BoltAPI](https://github.com/pop4959/Bolt/blob/182642f0b7ea156481cd62237ca256b24dbb2556/bukkit/src/main/java/org/popcraft/bolt/BoltAPI.java) · [BoltPlugin](https://github.com/pop4959/Bolt/blob/182642f0b7ea156481cd62237ca256b24dbb2556/bukkit/src/main/java/org/popcraft/bolt/BoltPlugin.java)

| 工具 ID | 额外权限 | 实际输出与限制 | 示例 |
|---|---|---|---|
| `bolt_floor` | `bolt.command.info` | 读取脚下格的方块种类、是否支持上锁、直接锁和关联保护。脚下格用玩家脚部 Y 减 0.01 后向下取整确定，只检查已发送并加载的区块。 | panda 我站着的这块方块能上 Bolt 锁吗，已经锁住了吗？ |
| `bolt_mount` | `bolt.command.info` | 只检查本人此刻乘坐、有效且可见的非玩家载具，报告是否支持保护及是否受保护。不会查询锁主人或成员名单。 | panda Bolt 保护着我现在乘坐的载具吗？ |

## 可复现的验收流程

| 场景 | 操作与判断 |
|---|---|
| 世界和权限切换 | 给 Alex 授予 `backpack.use`，在允许使用的世界正常打开后关闭 Minepacks，保留一件物品。若容量 27 格且只有一格被占用，`minepacks_space` 应报告 26 个空格。切到禁用世界后不应返回物品统计 |
| 城镇地块 | 在 HuskTowns 的普通地块和 PLOT 各问一次。普通地块不返回成员和管理标志。切到其他城镇后检查 `husktowns_membership` 仍根据玩家本人查询 |
| 住宅和租金 | HuskHomes 额度为总计 8、免费 2、可公开 3 时，回答中不能出现 13 个可用名额。AdvancedRegionMarket 若父区与子区同时匹配，应要求去无重叠区域再查 |
| 组队与资料缓存 | Parties 本级进度为 3.25、下一等级阈值为 10 时应得出还差 6.75。无匹配缓存时不能自动判定未加入队伍。撤销 `pandagpt.community` 后重新打开目录，相关工具应消失 |
| 自定义物品 | 主手拿启用、未隐藏的 Slimefun 物品，核对 ID 和研究状态。切换到原版物品、隐藏物品或停用物品时不应继续沿用之前的 ID |

## 排错与数据边界

- **插件已启用却查不到**　核对实际 Bukkit 插件名、接口版本和原生权限。适配器按整个插件的必要签名绑定，任一关键方法不符会跳过此组。替换 JAR 后请重启服务器。
- **缓存未命中**　Parties 仅查在线队伍，MarriageMaster 仅查已加载的婚姻，UltraCosmetics 仅查已缓存档案。三者各以 512 条为上限。超限、缓存未准备好或档案归属不匹配时保持未知，避免为回答而初始化个人档案。Minepacks 和 Slimefun 也不会请求加载离线数据。
- **锁与区块**　Bolt 的关联锁可能涉及相邻方块。会检查脚下格周边 3 × 3 范围涉及的区块是否已发送给本人且已加载。若玩家处于边界、世界高度之外或载具不可见，本次无法验证。锁定状态不等于玩家可以开启或破坏方块。
- **联调范围**　固定签名和模拟测试覆盖查询、权限变化、无数据、边界、角色切换与 API 失效。仍需在实际部署的 Paper、目标插件及权限管理器组合上回归。

[全部集成](Plugin-Integrations.md) · [权限与管理](Permissions-and-Admin.md) · [工具参数索引](Tool-Reference.md)
