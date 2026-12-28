<!-- nav:top -->
<div align="right">

🌐 **简体中文** · [English](../en/Permissions-and-Admin.md) · 📖 [README](../../../README.md) · 🏠 [Wiki 首页](Home.md)

</div>
<!-- /nav:top -->

# 🔑 权限与管理命令

## 管理命令 `/pandaadmin`

PandaGPT 3.7.0 只注册一个管理命令，要求 `pandagpt.admin`。玩家通过聊天使用 `panda 功能` 和 `panda 插件`。发行包包含 135 个内置技能、426 个工具，运行时可用数量取决于配置、已启用的插件和玩家权限。

| 命令 | 作用 |
|---|---|
| `/pandaadmin reload` | 校验后重载配置、语言、技能、提示词、服务器资料、配方索引与插件集成；失败时保留原服务。缺少官方纹理时同时开始下载 |
| `/pandaadmin integrations [玩家名]` | 检查 73 个集成的探测状态（51 个直接对接、22 个指定 PlaceholderAPI 扩展）。指定在线玩家可查看当前可用工具，用法见[插件诊断](Plugin-Integrations.md) |
| `/pandaadmin status <在线玩家>` | 列出当前会话可用的工具、已注册但被过滤的工具及原因、生成状态和待确认状态。仅显示名称与状态 |
| `/pandaadmin status` | 服务商与模型、是否已配置密钥、技能与工具数量、队列、视觉与感知状态、每 tick 耗时 p95 与最大值、丢弃的日志数 |
| `/pandaadmin models` | 当前模型、已配置的备选项、玩家可选列表以及服务商编号 |
| `/pandaadmin model <编号>` | 校验密钥是否已配置及所选配置，再保存默认选项并重载。失败保留原服务。不会向供应商发送试用请求 |
| `/pandaadmin clearchat` | 清除全服的会话、进行中的回合与待确认命令 |

## 权限

| 权限 | 默认 | 用途 |
|---|---|---|
| `pandagpt.use` | 所有玩家 | 和 Panda 说话 |
| `pandagpt.maps` | OP | BlueMap、dynmap、squaremap 的本世界或本人标记状态 |
| `pandagpt.clientinfo` | OP | ViaVersion、Geyser、Floodgate、TAB、ProtocolLib 和语音查询。仅玩家发起的对话 |
| `pandagpt.mythicmobs` | OP | 可见自定义怪物与等级 |
| `pandagpt.mmoitems` | OP | 识别本人装备槽中的自定义物品 |
| `pandagpt.community` | OP | [13 个社区插件](Community-Plugins.md)的 31 个只读工具，包括领地、住宅、社交、物品与上锁状态。部分查询另查原生权限 |
| `pandagpt.pluginstats` | OP | [22 个指定 PlaceholderAPI 扩展](Expansion-Plugins.md)的 53 个专用只读工具，包括个人进度与服务器统计 |
| `pandagpt.models` | OP | 在服主开放的选项中切换当前会话模型 |
| `pandagpt.actions` | OP | 接收并确认[命令提案](Command-Proposals.md) |
| `pandagpt.vision` | OP | 场景重建、测量、对比、后台观察及 [65 项准星检查](Sight-Checks.md) |
| `pandagpt.vision.debug` | OP | 用粒子显示射线命中点与对象轮廓 |
| `pandagpt.blockhistory` | OP | 让 Agent 查询 CoreProtect 方块记录 |
| `pandagpt.admin` | OP | `/pandaadmin` |

### 分组授权与排查

1. 给测试账号保留 `pandagpt.use`。仅开放需要的权限。上表的 OP 表示默认授予操作员，普通玩家也可通过权限插件单独获得。`pandagpt.admin` 本身不包含其他查询权限。
2. `pandagpt.community` 和 `pandagpt.pluginstats` 分别开放一整组已启用的查询。两组都只响应在线玩家本人发起的对话，不用于自动建议。若只开放一部分，请在[集成配置](Configuration.md#集成)中关闭不需要的编号。结果可能发送给所选模型服务商。
3. 用 `/pandaadmin integrations Alex` 对比全局探测和玩家可用项。缺少 `pandagpt.use` 会显示 `Blocked`。只有某组为空时，检查对应权限、上游插件、变量拒绝片段和被停用的技能。全局与个人结果不一致时，可用 `/pandaadmin status Alex` 查看已注册工具的过滤原因。
4. 通用 `resolve_placeholders` 拒绝 22 个受管扩展前缀。其他扩展仍受 `placeholders` 集成、技能及拒绝列表控制。仅撤销 `pandagpt.pluginstats` 不会停用其他扩展。

以下 LuckPerms 示例只给在线测试账号 Alex 临时开放社区查询，手动撤销后再次检查。先确认账号没有从其他组继承该权限。

```text
/lp user Alex permission set pandagpt.community true
/pandaadmin integrations Alex
/lp user Alex permission unset pandagpt.community
/pandaadmin integrations Alex
```

### 推荐的权限组设置（LuckPerms）

```text
# 普通玩家：可以对话、看图、确认白名单命令
/lp group default permission set pandagpt.vision true
/lp group default permission set pandagpt.actions true

# 管理员：额外可以查方块记录、看调试粒子
/lp group admin permission set pandagpt.blockhistory true
/lp group admin permission set pandagpt.vision.debug true
```

> 💡 视觉功能默认仅限 OP，是为了避免升级插件后普通玩家被自动纳入后台观察。确认服务器性能足够后再给普通玩家开放。

<!-- nav:bottom -->
---

<div align="center">

⬅️ [🌍 多语言](Languages.md) &nbsp;·&nbsp; [📚 目录](Home.md) &nbsp;·&nbsp; [🚀 性能](Performance.md) ➡️

</div>
<!-- /nav:bottom -->
