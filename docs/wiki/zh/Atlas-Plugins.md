<!-- nav:top -->
<div align="right">

🌐 **简体中文** · [English](../en/Atlas-Plugins.md) · 📖 [README](../../../README.md) · 🏠 [Wiki 首页](Home.md)

</div>
<!-- /nav:top -->

# 选区、地图、地皮与角色状态

玩家可以先问“我选了多大一块地”，再拿起石砖问“做空心外壳还缺多少”。这两次查询会读取现有选区和本人的背包，不会创建编辑会话、加载剪贴板或执行 `//set`。

## 部署与授权

在同一 Paper 服务器安装所需插件及其依赖，完整重启后执行 `/pandaadmin integrations 玩家名`。所有查询要求本人在线且有 `pandagpt.use`。WorldEdit 另查 `worldedit.selection.pos`，三种在线地图另查 `pandagpt.maps`，后者默认仅 OP。请只授予可以了解本服地图 ID 和隐私设置的玩家。十个工具均无参数，无法通过传入姓名或世界指定另一查询对象。

| 集成 ID | 工具 | 返回值和使用限制 |
|---|---|---|
| `worldedit` | `worldedit_selection` | 当前世界内已加载、已完成的选区。最小点、最大点、含端点的包围盒尺寸及体积、是否长方体、会话方块变更上限。非长方体只报包围盒。上限保留原值，负值不当作可用方块数 |
| `worldedit` | `worldedit_materials` | 长方体选区的地板、四壁、外壳、实心用量，本人主手材质在普通背包和快捷栏的总数，外壳和实心方案的缺口 |
| `bluemap` | `bluemap_world` | 最多 12 个当前世界的地图 ID，每项最多 128 个字符。`more` 表示省略了其他地图。无匹配世界与 API 未就绪分别报告 |
| `bluemap` | `bluemap_visibility` | 本人的网页玩家标记开关。网页服务、过滤器和地图权限仍可能影响实际显示 |
| `dynmap` | `dynmap_privacy` | 本人可见标记和服务器是否保护玩家信息。无法据此判断特定访客可以看到谁 |
| `squaremap` | `squaremap_status` | 当前世界是否启用制图，以及玩家管理器是否隐藏本人 |
| `plotsquared` | `plotsquared_here` | 脚下有无地皮、编号、合并标志、本人是否拥有或当前已被加入。不列出其他成员，建造权限由保护插件裁定 |
| `plotsquared` | `plotsquared_limit` | 当前上下文的认领总上限。计算剩余数量还需要已有地皮数 |
| `gsit` | `gsit_pose` | 分别检查坐下、摆姿势和爬行。只反映 GSit 记录的状态 |
| `libsdisguises` | `disguise_status` | 本人的主伪装类型和自我可见状态。没有主伪装时单独说明，不识别他人或按观察者指定的伪装 |

## 用一间小屋验收

1. 在测试服用 WorldEdit 选择从 `(0,64,0)` 到 `(4,67,5)` 的长方体，问 `panda 我的创世神选区有多大`。应得到 5 × 4 × 6，共 120 个位置。
2. 主手和普通背包总共保留 64 块石砖，问 `panda 做空心外壳还缺多少手里的方块`。地板需 30 块，四壁每层 18 块共 72 块，外壳需 96 块，缺 32 块。实心缺 56 块。
3. 改成非长方体，或主手换成剑。材料工具应说明无法估算。选区、物品和方块保持原状。

宽、高、深分别为 `x, y, z`，内层横截面 `i = max(x−2,0) × max(z−2,0)`。外壳用量为 `xyz − i × max(y−2,0)`。一格厚的选区仍按实心计算。计算只用尺寸，按每位置一个方块估算，不扣除现有建筑，不区分同材质的自定义物品，也不模拟门、床等多格放置规则。

## 接口依据与故障处理

WorldEdit 按 Bukkit 7.4.5 API 编译。地图、地皮、坐姿和伪装插件使用各自的公开方法。dynmap 的 `Visbility` 沿用上游拼写。BlueMap 的 WebApp 接口可能随版本改变。接口缺失时检查启动日志，核对版本后再重启。已探测成功但返回暂无数据时，先确认地图服务已经启动、选区在当前世界或角色已完成加载。

| 上游参考 | 调用位置 |
|---|---|
| [WorldEdit](https://worldedit.enginehub.org/en/latest/api/examples/local-sessions/) | `SessionManager.getIfPresent`, `LocalSession.getSelection`, `getBlockChangeLimit` |
| [BlueMap](https://github.com/BlueMap-Minecraft/BlueMapAPI/blob/master/src/main/java/de/bluecolored/bluemap/api/BlueMapAPI.java) | `getInstance`, `getWorld(Object)`, `BlueMapWorld.getMaps`, [WebApp.getPlayerVisibility](https://github.com/BlueMap-Minecraft/BlueMapAPI/blob/master/src/main/java/de/bluecolored/bluemap/api/WebApp.java) |
| [dynmap](https://github.com/webbukkit/dynmap/blob/master/DynmapCoreAPI/src/main/java/org/dynmap/DynmapCommonAPI.java) | `getPlayerVisbility(String)`, `testIfPlayerInfoProtected` |
| [squaremap](https://github.com/jpenilla/squaremap/wiki/API-Basics) | `BukkitAdapter.worldIdentifier`, `getWorldIfEnabled`, `playerManager().hidden` |
| [PlotSquared](https://github.com/IntellectualSites/PlotSquared/blob/main/Core/src/main/java/com/plotsquared/core/player/PlotPlayer.java) | `PlotPlayer.from`, `getCurrentPlot`, `getAllowedPlots`, `isOwner`, `isAdded` |
| [GSit](https://github.com/Gecolay/GSit/blob/main/core/src/main/java/dev/geco/gsit/api/GSitAPI.java) | `isEntitySitting`, `isPlayerPosing`, `isPlayerCrawling` |
| [LibsDisguises](https://github.com/libraryaddict/LibsDisguises/blob/master/plugin/src/main/java/me/libraryaddict/disguise/DisguiseAPI.java) | `getDisguise(Entity)`, `isSelfDisguised(Player)` |

[插件集成](Plugin-Integrations.md) · [工具索引](Tool-Reference.md)
