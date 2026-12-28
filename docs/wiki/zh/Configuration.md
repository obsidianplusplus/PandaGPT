<!-- nav:top -->
<div align="right">

🌐 **简体中文** · [English](../en/Configuration.md) · 📖 [README](../../../README.md) · 🏠 [Wiki 首页](Home.md)

</div>
<!-- /nav:top -->

# ⚙️ 配置参考

配置文件位于 `plugins/PandaGPT/config.yml`（当前版本 `config_version: 3`）。修改后执行 `/pandaadmin reload`：插件会**先完整校验并构建新的模块**，全部成功后才替换正在运行的服务；任何错误都会保留旧服务，并在聊天与控制台说明原因。

> PandaGPT 3.7.0 沿用 `config_version: 3`。升级会补齐缺项，保留已配置的值。例如旧文件中 `cooldown: 5000` 仍为 5 秒，如需新默认的 1 秒，请改为 `1000`。

## 目录

[语言](#语言) · [Agent](#agent) · [对话](#对话) · [模型](#模型) · [请求](#请求) · [游戏记忆与记忆蒸馏](#游戏记忆与记忆蒸馏) · [感知](#感知) · [视觉](#视觉) · [功能](#功能) · [集成](#集成) · [命令](#命令) · [日志](#日志) · [代理](#代理)

## 语言

| 键 | 默认 | 说明 |
|---|---|---|
| `panda.language.default` | `zh_CN` | 控制台与无法匹配的客户端使用的语言 |
| `panda.language.per_player` | `true` | 按玩家客户端语言显示插件消息 |

详见 [多语言](Languages.md)。

## Agent

| 键 | 默认 | 范围 | 说明 |
|---|---|---|---|
| `panda.agent.max_steps` | 8 | 2–16 | 每回合模型生成步数上限，最后一步用于回答。旧值 1 按 2 执行 |
| `panda.agent.max_tool_calls` | 16 | 1–48 | 每回合最多执行的工具调用数 |
| `panda.agent.max_parallel_reads` | 3 | 1–8 | 独立只读工具同时等待上限；写入与未标记工具串行 |
| `panda.agent.turn_timeout_seconds` | 120 | 10–600 | 每回合总时长，含全部模型请求与工具执行 |
| `panda.agent.max_tool_result_chars` | 6000 | 500–32000 | 单个结果字符预算；记忆证据超限拒绝，其他截断标明缺失上下文 |
| `panda.agent.proactive` | `true` | | 普通主动消息由 AI 最终决定；关闭或模型失败时保持安静 |
| `panda.agent.runtime.enabled` | `true` | | 会话内计划与有限复查。关闭会隐藏 `runtime_status`、`update_plan`、`schedule_follow_up` 和 `stop_plan` |
| `panda.agent.runtime.follow_up_min_seconds` | 60 | 30–1800 | AI 安排复查的最小延迟；单次延迟最多 1800 秒 |
| `panda.agent.runtime.max_follow_ups` | 3 | 0–6 | 每项请求最多自动复查回合数，每回合可多次请求模型；主动回合不能补充，0 关闭任务复查 |
| `panda.agent.disabled_skills` | `[]` | | 关闭的技能，例如 `[commands, vision]` |

每轮先按技能、集成、玩家权限与回合类型筛选，再按当前问题和上下文选择首批声明。默认路由不需要额外开关。可用 [技能关键词](Skills-and-Prompts.md) 提高特定工具的排序，管理员可用 `/pandaadmin status <在线玩家名>` 排查工具缺失原因。

3.7.0 随包提供 135 个内置技能、426 个工具。启动或重载时先探测插件，再读取同名技能覆盖、应用 `disabled_skills` 并检查全部 `requires` 条件。筛选后最多启用 256 个技能，每个本地技能文件最多 16 KiB。多个技能可以引用同一工具。若要关闭某个插件的数据访问，请使用下方集成开关。

## 对话

| 键 | 默认 | 说明 |
|---|---|---|
| `panda.trigger_word` | `panda` | 句首触发词，忽略大小写，可加 `@` 前缀。配置值不要含空格或以 `@` 开头 |
| `panda.trigger_aliases` | `[]` | 可选别名，例如 `[熊猫, 小潘]`。最多 12 项，每项 1–32 个字母、数字、下划线或连字符 |
| `panda.personality` | （中文人设） | 写入系统提示的人设 |
| `panda.cooldown` | 1000 | 每人间隔（毫秒，0–3600000）。处理中或冷却时可排队一条不同的补充 |
| `panda.cancel_chat_message` | `true` | 隐藏提问。连续对话与完整遗忘确认码始终隐藏 |
| `panda.history_rounds` | 5 | 保留的完整问答轮数（0–50）。0 也关闭近期工具候选摘要 |
| `panda.max_sessions` | 1000 | 会话与临时任务容量；满时可淘汰最久未使用的空闲会话 |
| `panda.session_ttl_seconds` | 1800 | 空闲会话过期时间；清除时也取消临时任务复查 |
| `panda.max_prompt_chars` | 2000 | 单次提问的最大字符数 |
| `panda.context_char_budget` | 16000 | 每步文本字符预算。工具声明和图片另有空间估算，过大的图片可能只保留文字观察，过旧的历史按轮淘汰 |
| `panda.max_output_tokens` | 1000 | 模型单步输出上限 |

例如 `panda帮我回家` 可以直接触发，`pandastore` 不会。玩家发送 `panda 连续对话` 或 `panda chat mode`，收到提示后可在 60 秒内省略前缀，期间普通聊天都交给 Panda。发送 `退出对话` 或 `exit chat` 提前退出，到期、离线或重载后恢复正常聊天。见[和 Panda 对话](Talking-to-Panda.md)。

## 模型

```yaml
panda:
  model_selection:
    provider: 'gemini'
    <服务商>:
      api_key: ''
      api_url: '...'
      model: '...'
      vision: true
```

20 种预设和自定义接口见[模型服务商](Model-Providers.md)。密钥也可通过环境变量 `PANDAGPT_<服务商编号大写>_API_KEY` 提供。

`panda.model_selection.profiles` 可配置最多 32 个模型别名。`panda.model_selection.player_choices` 是允许玩家自选的列表，最多 8 项，默认为空。服务商编号或配置别名都能作为默认值和可选项。详见[模型配置示例](Model-Providers.md)。

## 请求

| 键 | 默认 | 范围 | 说明 |
|---|---|---|---|
| `panda.requests.workers` | 4 | 1–32 | AI 工作线程数 |
| `panda.requests.queue_size` | 32 | 1–1000 | 排队上限，满时直接拒绝 |
| `panda.requests.connect_timeout_seconds` | 10 | 1–60 | 连接超时 |
| `panda.requests.timeout_seconds` | 45 | 1–180 | 单次请求总时长，含重试 |
| `panda.requests.max_response_bytes` | 1048576 | 1 KiB–4 MiB | 响应体上限 |
| `panda.requests.retries` | 1 | 0–3 | 仅对 429/502/503/504 与连接失败重试 |

## 游戏记忆与记忆蒸馏

| 键 | 默认 | 说明 |
|---|---|---|
| `panda.memory.enabled` | `true` | 游戏记忆、原始证据记录与按需召回；独立于视觉/感知开关 |
| `panda.memory.distillation` | `true` | 独立索引与后台语义摘要/经历关系；增加模型请求 |
| `panda.memory.distill_output_tokens` | 4096 | 蒸馏输出预算，512–8192 token，独立于聊天预算 |
| `panda.memory.recall_limit` | 6 | 一次最多返回 1–12 条相关记忆 |
| `panda.memory.context_chars` | 1800 | 每次提问附带相关记忆的字符预算，256–4000 |

详见[游戏记忆与记忆蒸馏](Game-Memory.md)。

## 感知

| 键 | 默认 | 说明 |
|---|---|---|
| `panda.perception.enabled` | `true` | 感知、目标与地点记忆总开关 |
| `panda.perception.observe_seconds` | 30 | 后台 32×18 几何观察的间隔 |
| `panda.perception.scene_ttl_seconds` | 60 | 观察有效期 |
| `panda.perception.entity_radius` | 20 | 实体查询半径 |
| `panda.perception.max_entities` | 16 | 保留的实体数 |
| `panda.perception.max_players` | 128 | 同时维护记忆的玩家数 |
| `panda.perception.proactive` | `true` | 感知主动功能开关；关闭后也不开始运行时复查，含即时风险提示 |
| `panda.perception.suggestion_seconds` | 900 | 普通建议送达或模型选择静默后的间隔。任务复查和提醒独立控制 |
| `panda.perception.routine_per_half_hour` | 2 | 每半小时普通事件候选评估次数；0 仅关闭此来源，不单独关闭任务复查 |

### 按需环境查询

| 键 | 默认 | 说明 |
|---|---|---|
| `panda.environment_awareness.enabled` | `true` | 控制 `nearby_entities`、`world_conditions`、[9 个实地查询](Field-Engineering.md)及 [14 个依赖环境的玩家分析](Player-Insights.md) |
| `panda.environment_awareness.radius` | 20 | 附近实体查询半径上限（1–48 格） |
| `panda.environment_awareness.max_entities` | 8 | 返回实体数量上限（0–32）。0 隐藏 `nearby_entities` |
| `panda.environment_awareness.max_recipes` | 6 | `find_recipes` 返回配方数和 `craftable_now` 每页数量上限（0–16）。0 隐藏这两个工具 |

## 视觉

| 键 | 默认 | 说明 |
|---|---|---|
| `panda.vision.enabled` | `true` | 场景工具与 [65 项准星检查](Sight-Checks.md)均需此开关和 `pandagpt.vision`。粒子标记另需 `pandagpt.vision.debug` |
| `panda.vision.width` / `height` | 160 / 90 | 采样分辨率（16–320 / 16–180） |
| `panda.vision.vertical_fov` | 70 | 垂直视场角（30–110） |
| `panda.vision.max_distance` | 96 | 射线最远距离（8–128） |
| `panda.vision.rays_per_tick` | 256 | 全局每 tick 射线上限 |
| `panda.vision.cells_per_tick` | 8192 | 全局每 tick 格子上限 |
| `panda.vision.time_budget_ms` | 2 | 每 tick 软时间预算（0.25–5） |
| `panda.vision.max_concurrent_captures` | 2 | 同时进行的采样数（1–4） |
| `panda.vision.timeout_ticks` | 200 | 超时取消 |
| `panda.vision.cooldown_seconds` | 10 | 每人完整场景采样冷却，准星单射线不占用这一冷却 |
| `panda.vision.movement_tolerance` | 0.35 | 采样期间允许的移动（格） |
| `panda.vision.angle_tolerance` | 3 | 采样期间允许的转头（度） |
| `panda.vision.max_debug_particles` | 64 | 调试粒子上限 |
| `panda.vision.quick_cooldown_seconds` | 2 | 快速镜头与本地扫视共用，1–3600 秒，独立于常规和变焦冷却 |
| `panda.vision.zoom` | 3 | 变焦倍率 1.5–5。缩窄视野并收紧转头容差，最远距离保持不变 |
| `panda.vision.transparent_layers` | 2 | 颜色采样可穿过的玻璃或水层数，0–3。准星、文字、快速和高负载模式不穿透 |
| `panda.vision.textures.fallback` | `true` | 资源包缺失或读取失败时使用地图色。关闭后加载包失败会中止纹理图片请求 |
| `panda.vision.save_images` | `true` | 保存最新一组图片到 `captures/<UUID>/` |
| `panda.vision.textures.enabled` | `true` | 使用真实纹理；关闭后使用地图色 |
| `panda.vision.textures.auto_download` | `true` | 自动从 Mojang 官方下载 `vanilla-<版本>.zip` |
| `panda.vision.textures.packs` | `[assets/vanilla-26.3.zip]` | 1–8 个资源包，后面的覆盖前面的 |
| `panda.vision.textures.cache_mib` | 64 | 解码纹理的缓存（8–256 MiB） |

`focus_object`、`recall_surroundings`、`search_scene`、`inspect_pixel`、`measure_scene` 和 `compare_scene` 还需要可用的感知模块。准星专项检查在 8 格内重新读取可见目标，只返回文字。关闭 `vision.save_images` 只影响本地文件保存，不会禁止向支持视觉的模型发送场景图片。

## 功能

| 键 | 默认 | 说明 |
|---|---|---|
| `panda.features.preview_max_blocks` | 2048 | 1–8192，幽灵预览的方块上限 |
| `panda.features.preview_seconds` | 180 | 10–1800，预览自动消失的秒数 |
| `panda.features.guidance_seconds` | 600 | 30–3600，粒子导航最长持续时间 |
| `panda.features.max_reminders` | 10 | 0–50，每人提醒上限；0 关闭 |
| `panda.features.map_url` | `''` | 网页地图模板，支持 `{world}` `{x}` `{y}` `{z}`；必须以 http(s):// 开头 |

## 集成

| 键 | 默认 | 说明 |
|---|---|---|
| `panda.integrations.disabled` | `[]` | [73 个集成编号](Plugin-Integrations.md)，其中 51 个直接对接、22 个依赖指定的 PlaceholderAPI 扩展。使用集成编号，例如 `[bluemap, geyser]` |
| `panda.integrations.placeholder_denylist` | `[ip, address, password, token, email, uuid]` | 完整变量名包含任一片段即拒绝，忽略大小写。通用解析器逐项拒绝，专用工具任一必需字段被拦截则整体不可用 |
| `panda.integrations.block_history_days` | 7 | CoreProtect 查询范围为 1–90 天，需 `pandagpt.blockhistory` |

### 按需关闭集成

将示例合并进已有的 `panda` 配置。列表会替换原值，请保留既有禁用项和隐私片段。

```yaml
panda:
  integrations:
    disabled: [marriagemaster, plan]
    placeholder_denylist: [ip, address, password, token, email, uuid, punishment_count]
  agent:
    disabled_skills: [mypet]
```

- `marriagemaster` 关闭一个[直接对接的社区插件](Community-Plugins.md)，`plan` 关闭一个[通过 PlaceholderAPI 读取的插件](Expansion-Plugins.md)。两个专题分别需要 `pandagpt.community` 与 `pandagpt.pluginstats`，默认 OP。
- `mypet` 在此只关闭技能。新增的 `punishment_count` 片段拦截使用该字段的查询。拒绝列表匹配变量名，无法过滤返回值中的敏感文本。
- 把 `placeholders` 加入 `integrations.disabled` 会同时关闭通用查询和 22 个专用集成。若只需隐藏内置的通用查询技能，可把 `placeholders` 加入 `agent.disabled_skills`。专用工具仍检查各自前置条件。通用解析器始终拒绝这 22 个受管扩展前缀。
- 修改后运行 `/pandaadmin reload`。先看 `/pandaadmin integrations`，再用 `/pandaadmin integrations Alex` 检查在线玩家，最后核对 `/pandaadmin status Alex`。更换插件 JAR 时完整重启。见[权限与排查步骤](Permissions-and-Admin.md)。

## 命令

命令提案默认关闭。启用后仍需 `pandagpt.actions`、允许列表和明确确认。玩家可点按钮或用带前缀的 `panda 执行吧`。追问命令用途时保留待确认项。见[命令提案](Command-Proposals.md)。

| 键 | 默认 |
|---|---|
| `panda.command_awareness.enabled` | `true` |
| `panda.command_awareness.allow_execution` | `false` |
| `panda.command_awareness.executor` | `player`（唯一可选值） |
| `panda.command_awareness.max_executions` | 3 |
| `panda.command_awareness.confirmation_ttl_seconds` | 60 |
| `panda.command_awareness.allowed_commands` | `[help]` |
| `panda.command_awareness.blocked_commands` | `[op, deop, stop, restart, reload, execute, sudo, panda, pandaadmin]` |

## 日志

| 键 | 默认 | 说明 |
|---|---|---|
| `panda.logging.enabled` | `true` | 记录 UUID、事件及工具调用状态、耗时与数量等诊断信息 |
| `panda.logging.conversations` | `false` | 显式开启后才记录原始问题与回答 |
| `panda.logging.max_bytes` | 1048576 | 单个日志文件大小 |
| `panda.logging.files` | 3 | 轮转保留的文件数 |

## 代理

| 键 | 默认 | 说明 |
|---|---|---|
| `panda.proxy.enabled` | `false` | HTTP CONNECT 代理（不是 SOCKS） |
| `panda.proxy.host` / `port` | `localhost` / 10808 | |
| `panda.proxy.username` / `password` | `''` | 使用时需在 JVM 参数加入 `-Djdk.http.auth.tunneling.disabledSchemes=` |

代理同时用于模型请求与官方纹理下载。

<!-- nav:bottom -->
---

<div align="center">

⬅️ [⚡ 命令提案](Command-Proposals.md) &nbsp;·&nbsp; [📚 目录](Home.md) &nbsp;·&nbsp; [🌍 多语言](Languages.md) ➡️

</div>
<!-- /nav:bottom -->
