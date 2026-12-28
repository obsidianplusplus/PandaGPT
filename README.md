<div align="right">

🌐 **简体中文** · [English](README.en.md)

</div>

<div align="center">

# 🐼 PandaGPT

### 零命令的 Minecraft AI Agent

**能看 · 能记 · 会查 · 会提醒，玩家只需要说话。**

[![Paper](https://img.shields.io/badge/Paper-26.3-1f6feb?style=flat-square)](https://papermc.io/)
[![Java](https://img.shields.io/badge/Java-25-e76f00?style=flat-square&logo=openjdk&logoColor=white)](https://adoptium.net/)
[![Version](https://img.shields.io/badge/version-3.7.0-2ea44f?style=flat-square)](https://github.com/obsidianplusplus/PandaGPT)
[![Build](https://img.shields.io/github/actions/workflow/status/obsidianplusplus/PandaGPT/build.yml?style=flat-square&label=build)](https://github.com/obsidianplusplus/PandaGPT/actions)
<br/>
![Providers](https://img.shields.io/badge/模型预设-20%2B自定义-8957e5?style=flat-square)
![Integrations](https://img.shields.io/badge/插件集成-73-d29922?style=flat-square)
![Skills](https://img.shields.io/badge/技能-135-0a7ea4?style=flat-square)
![Languages](https://img.shields.io/badge/语言-12-cf222e?style=flat-square)

[✨ 亮点](#-亮点) · [🎬 体验](#-一段对话) · [🚀 快速开始](#-快速开始) · [🤖 模型](#-支持的模型) · [🧩 功能](#-功能全景) · [🔌 插件](#-插件生态) · [📚 Wiki](docs/wiki/zh/Home.md) · [📝 更新日志](CHANGELOG.md)

</div>

---

## ✨ 亮点

<table>
<tr>
<td width="33%" valign="top">

### 🗣️ 零命令
直接说 `panda帮我带路` 或 `@Panda！看看这个`。用 `panda 连续对话` 开启 60 秒续聊，期间普通聊天会发给 Panda。发送 `退出对话` 恢复公屏聊天。

</td>
<td width="33%" valign="top">

### 🧠 真正的 Agent
从 426 个工具和 135 个技能中，按权限、现场和最近对话选择首轮工具。需要时模型可以继续搜索和展开技能。会话内运行时支持 AI 维护任务计划、解释当前活动状态，并按时间或状态变化安排有限次数的主动复查。

</td>
<td width="33%" valign="top">

### 👁️ 看得见
不需要客户端模组，在服务器端用射线与原版纹理重建玩家眼前的画面，指着说“那个熔炉”也能懂。

</td>
</tr>
<tr>
<td valign="top">

### 🔔 懂分寸
主动提醒先核实再开口，严格限频、去重，大多数时候选择安静。

</td>
<td valign="top">

### 🔌 懂你的服务器
支持 51 项插件直连及 22 项指定扩展，涵盖领地、研究、任务、统计、小游戏和服务器性能。

</td>
<td valign="top">

### 🛡️ 安全可控
所有改变状态的操作都需要玩家确认，以玩家身份执行；工作量有界，服务器忙时自动退让。

</td>
</tr>
</table>

## 3.7.0 · 看现场、算用料、查插件

本版新增 **260 个工具、55 个技能、35 个插件适配**。其中 176 个工具无需第三方插件，另外 84 个按插件、权限和可用数据开放。示例、技能和两个工具发现入口不计入工具数。

| 专题 | 新增工具 | 可以直接试的问法 |
|---|---:|---|
| [玩家实况](docs/wiki/zh/Player-Insights.md) | 64 | `panda 为什么背包里的圆石不能放在一起？` |
| [准星检查](docs/wiki/zh/Sight-Checks.md) | 65 | 对准 8 格内的漏斗，问 `panda 这个漏斗被锁了吗，物品往哪里走？` |
| [本地试算](docs/wiki/zh/Local-Calculators.md) | 47 | `panda 试算 循环赛赛程量 9 3 12` 得到 36 场、9 轮、216 分钟。假设每轮打完再开始下一轮，不计换场 |
| [13 个直连插件](docs/wiki/zh/Community-Plugins.md) | 31 | `panda 这件 Slimefun 物品的研究我解锁了吗？` |
| [22 个指定扩展](docs/wiki/zh/Expansion-Plugins.md) | 53 | `panda 用 Plan 看我最近的延迟趋势`。需要目标插件、PlaceholderAPI 和对应扩展 |

发送 `panda 功能 新增` 浏览自己能用的新增工具，`panda 插件` 按插件查找。`panda 试算` 列出模板，点击后可以改数字。这些菜单和显式试算都在本地完成。自然提问会使用服主配置的模型，工具读数可能随对话发送。

服主可用 `/pandaadmin integrations 玩家名` 检查指定在线玩家。两个新增权限默认仅 OP。直连组要求 `pandagpt.community` 和上游要求的权限，扩展组要求 `pandagpt.pluginstats`。这 22 个扩展标识已从通用占位符查询中保留给专用工具。

[离线中文手册](docs/handbook-3.7.0.zh.html) · [426 项工具与参数](docs/wiki/zh/Tool-Reference.md) · [全部 73 个插件](docs/wiki/zh/Plugin-Integrations.md) · [升级步骤](docs/wiki/zh/Installation.md)

## 3.5.0 视觉升级

输入 `panda 视觉` 查看适合当前模型的示例。输入 **`panda 扫视`**，聊天栏会显示一张仅自己可见的 15×5 距离图。打开聊天框，鼠标悬停在格子上即可读方块、距离和坐标。扫视本身无需模型密钥，不写入 PNG 或长期记忆。需要 `pandagpt.vision` 权限，默认仅 OP。

| 玩家想做什么 | 可以直接说 |
|---|---|
| 放大远处细节 | `panda 放大准星附近，远处的那个方块是什么？` |
| 看建筑外观 | `panda 用干净画面看看这面墙，木头和石砖的配色协调吗？` |
| 测量两侧目标 | `panda 画面左边的箱子和右边的熔炉相距几格？` |
| 追问同一画面 | `panda 刚才扫视里左上角是什么？` |
| 比较两次观察 | `panda 再看一次，和刚才的画面比有什么变化？` |

[视觉指南与三种视图](docs/wiki/zh/Vision-and-Perception.md) · [配置与权限](docs/wiki/zh/Configuration.md)

下载 [离线视觉查看器](docs/vision-viewer.html) 后在浏览器打开，选择同一组 `metadata.json` 和 PNG 即可检查画面和两点距离。

## 更多玩法

发 `panda 玩法` 打开按权限生成的示例列表。点选只会填入聊天框，你可以先改数字再发。

| 想做的事 | 试着说 |
|---|---|
| 出发前检查 | `panda 我这身能下界吗？先说最缺什么` |
| 计算用料 | `panda 围一圈 5×4、高 3 的圆石墙，留 1×2 的门洞，要多少圆石？` |
| 装箱和运输 | `panda 1800 个圆石分装到 27 格的空箱，要几个箱子？` |
| 定制回答 | `panda 风格 教练` 或 `panda 风格 简洁` |
| 选择模型 | `panda 模型` 查看选项，`panda 切换模型 fast` 使用已开放的配置 |

服主可用 `/pandaadmin models` 查看可选模型，`/pandaadmin model <编号>` 切换全服默认配置并重载。玩家自选默认关闭，需要配置 `player_choices` 和 `pandagpt.models` 权限。切换会清空临时对话、计划和待确认命令。详见[模型配置与数据范围](docs/wiki/zh/Model-Providers.md)。

## 🎬 一段对话

```text
<Steve> panda 左边那个熔炉怎么用？
  👀 正在看…
[Panda] 你左边的 #3 是熔炉（已用粒子圈出）。上面放矿石，下面放燃料，右边取成品。
        你背包里有 12 个粗铁和 5 个煤，够烧 12 个铁锭。

<Steve> panda 我想做一把铁镐
[Panda] 已设为目标。还差 2 根木棍；你有木板，在工作台上合成就行。

<Steve> panda 在这里给我设计一个 7×7 的小木屋
  🏗 正在搭建预览…
[Panda] 预览已放在你面前（只有你看得见）。需要 96 个橡木木板、24 个圆石、4 块玻璃，
        你还差 31 个木板。要我把它设为目标吗？

               （天黑了，Steve 还在 230 格外）
[Panda] 天黑了，家在东北方 230 格，要我带路吗？

<Steve> panda 带我回家
[Panda] 🧭 家 ↗ 230 格 · 高差 +8
```

### 从 3.2.0 升级

保留现有数据目录，停服替换旧 JAR 后重启。用 `/pandaadmin status` 检查旧版默认模板与自定义覆盖，用 `/pandaadmin status 玩家名` 检查可用能力。旧配置中的 `panda.cooldown: 5000` 仍为 5 秒，改成 `1000` 可采用新默认值。详见[升级说明](docs/wiki/zh/Installation.md)。

## 🚀 快速开始

> 环境：**Paper 26.3** · **Java 25** · 一个支持工具调用的模型 API 密钥

**1. 安装**：把 `PandaGPT-3.7.0.jar` 放进 `plugins/` 并重启。

**2. 填写密钥**：编辑 `plugins/PandaGPT/config.yml`

```yaml
panda:
  model_selection:
    provider: 'deepseek'   # openai gemini anthropic deepseek qwen moonshot zhipu doubao …
    deepseek:
      api_key: 'sk-...'    # 或使用环境变量 PANDAGPT_DEEPSEEK_API_KEY
```

**3. 重载**：`/pandaadmin reload`，然后在聊天里说 `panda 你好`。

> 🖼️ 视觉所需的原版纹理由插件**自动从 Mojang 官方下载**，并逐层校验 SHA-1，无需任何脚本。

📖 详细步骤：[安装与升级](docs/wiki/zh/Installation.md)

## 🤖 支持的模型

<table>
<tr><th>国际</th><th>国内</th><th>其他</th></tr>
<tr>
<td valign="top">

- **OpenAI** GPT
- **Google** Gemini
- **Anthropic** Claude（原生接口）
- **Azure** OpenAI
- **xAI** Grok
- **Mistral** AI
- **Groq**
- **Together AI**
- **Fireworks AI**
- **Cerebras**
- **SambaNova**

</td>
<td valign="top">

- **DeepSeek** 深度求索
- **通义千问**（阿里云百炼）
- **Kimi**（月之暗面）
- **智谱 GLM**
- **豆包**（火山方舟）
- **硅基流动**
- **腾讯混元**（TokenHub）
- **阶跃星辰**

</td>
<td valign="top">

- **OpenRouter**（一个密钥，数百个模型）
- **任意 OpenAI 兼容接口**（vLLM、LiteLLM、One API…）

</td>
</tr>
</table>

不支持图片的模型也能用：关闭 `vision` 后，视觉结果以文字形式交给模型。📖 [模型服务商](docs/wiki/zh/Model-Providers.md)

## 🧩 功能全景

| | 功能 | 你可以这样说 |
|:---:|---|---|
| 🧭 | **任务计划与有限复查** | “帮我准备去下界，有需要再跟进” · “先别管那个，帮我看看这里” |
| 🧠 | **游戏记忆与记忆蒸馏** | “上次我为什么死了？” · “记住这次教训” · “整理我的记忆” |
| 📍 | **地点记忆与导航** | “记住这里是我家” · “带我回家” |
| 👁️ | **视觉重建与对象指认** | “我面前这是什么？” · “左边那个熔炉怎么用？” |
| ⚒️ | **目标与真实配方** | “我想做一把铁镐” · “我现在能做什么？” |
| 🏗️ | **幽灵建筑预览** | “在这里设计一个 7×7 的木屋” |
| ⏰ | **提醒** | “十分钟后提醒我收麦子” · “天黑前叫我回家” |
| 💀 | **死亡回溯** | “我刚死在哪？东西还在吗？” |
| 📊 | **统计与成就** | “我今天挖了多少钻石？” · “下一步做什么成就？” |
| 📝 | **个人笔记** | “记一下我喜欢中式建筑” |
| 🗡️ | **物品与交易** | “这把剑还能用多久？” · “附近谁卖经验修补？” |
| 📚 | **服务器资料** | “本服能圈地吗？” |
| ⚡ | **命令提案** | “帮我回出生点” → 点击确认 |
| 🔔 | **主动提醒** | 材料齐了、入夜远离家、死亡后物品将消失时，说一句有用的话 |

📖 [和 Panda 对话](docs/wiki/zh/Talking-to-Panda.md) · [创意功能](docs/wiki/zh/Creative-Features.md) · [Agent 与工具](docs/wiki/zh/Agent-and-Tools.md)

## 🔌 插件生态

[集成清单](docs/wiki/zh/Plugin-Integrations.md)按插件列出开关、使用前提和示例。共 51 项直接集成，包含 PlaceholderAPI 本身，另有 22 项依赖指定扩展。

- [本版新增直连](docs/wiki/zh/Community-Plugins.md)　HuskClaims、HuskHomes、HuskTowns、Residence、GriefDefender、AdvancedRegionMarket、Parties、MarriageMaster、UltraCosmetics、Minepacks、Slimefun、BreweryX、Bolt
- [本版新增扩展](docs/wiki/zh/Expansion-Plugins.md)　AdvancedAchievements、ajParkour、AlonsoLevels、Autorank、BasicQuests、BeautyQuests、BedWars1058、CombatLogX、DeluxeCombat、DungeonsXL、MobHunting、MyPet、Parkour、PvPManager、Rankup、ScreamingBedWars、Statz、TNTRun_reloaded、VotingPlugin、MineChess、spark、Plan
- 既有适配覆盖 [地图与选区](docs/wiki/zh/Atlas-Plugins.md)、[互通与语音](docs/wiki/zh/Network-Plugins.md)、[经济和自定义物品](docs/wiki/zh/Gameplay-Plugins.md)，以及领地、权限、任务等插件。

## 🏗️ 工作原理

```mermaid
flowchart LR
    P["🎮 玩家说话"] --> A["🧠 Agent<br/>系统提示 + 技能目录"]
    A -->|load_skill| S["📜 135 个技能"]
    A -->|调用工具| T["🛠️ 426 个工具<br/>独立只读工具受控并发"]
    T --> W["🌍 世界 · 背包 · 记忆"]
    T --> I["🔌 插件 API"]
    T --> V["👁️ 视觉重建"]
    T -->|结果与图片| A
    A --> R["💬 回答 + 确认按钮"]
```

- **任务运行时**让 AI 决定计划、复查条件与普通主动消息；默认每项请求最多 3 个自动复查回合，每回合可多次调用模型。临时计划不跨重启保存。📖 [智能体运行时](docs/wiki/zh/Agent-Runtime.md)
- **技能**是 Markdown 文件，服主可以修改、新增或关闭；系统提示只放目录，模型按需加载全文。📖 [技能与提示词](docs/wiki/zh/Skills-and-Prompts.md)
- **Bukkit 访问在服务器主线程进行**，模型请求、文件 I/O 与异步等待在后台处理；世界采样共享每 tick 默认 2 ms 的软预算，负载高时退让。📖 [性能](docs/wiki/zh/Performance.md)
- **命令永远不会被自动执行**，只能提案并由玩家确认。📖 [命令提案](docs/wiki/zh/Command-Proposals.md)

<div align="center">

![官方纹理的人工场景验证图](docs/texture-preview.png)

<sub>服务器端射线重建 + 原版纹理（人工构造的验证场景，非服务器截图）</sub>

</div>

## 📚 文档

<table>
<tr>
<td valign="top">

**入门**
- 📦 [安装与升级](docs/wiki/zh/Installation.md)
- 🤖 [模型服务商](docs/wiki/zh/Model-Providers.md)
- 💬 [和 Panda 对话](docs/wiki/zh/Talking-to-Panda.md)

</td>
<td valign="top">

**核心机制**
- 🧠 [Agent 与工具](docs/wiki/zh/Agent-and-Tools.md)
- 🧭 [智能体运行时](docs/wiki/zh/Agent-Runtime.md)
- 🧠 [游戏记忆与记忆蒸馏](docs/wiki/zh/Game-Memory.md)
- 📜 [技能与提示词](docs/wiki/zh/Skills-and-Prompts.md)
- 🔔 [主动式助手](docs/wiki/zh/Proactive-Assistant.md)
- 👁️ [视觉与感知](docs/wiki/zh/Vision-and-Perception.md)

</td>
<td valign="top">

**玩法与生态**
- ✨ [创意功能](docs/wiki/zh/Creative-Features.md)
- 🔌 [插件集成](docs/wiki/zh/Plugin-Integrations.md)
- ⚡ [命令提案](docs/wiki/zh/Command-Proposals.md)

</td>
<td valign="top">

**运维**
- ⚙️ [配置参考](docs/wiki/zh/Configuration.md)
- 🌍 [多语言](docs/wiki/zh/Languages.md)
- 🔑 [权限与管理](docs/wiki/zh/Permissions-and-Admin.md)
- 🚀 [性能](docs/wiki/zh/Performance.md)
- 🛡️ [安全与隐私](docs/wiki/zh/Privacy-and-Security.md)
- ❓ [常见问题](docs/wiki/zh/FAQ.md)
- 🛠️ [开发指南](docs/wiki/zh/Development.md)

</td>
</tr>
</table>

## 🔑 权限一览

| 权限 | 默认 | 用途 |
|---|:---:|---|
| `pandagpt.use` | 所有人 | 和 Panda 说话 |
| `pandagpt.models` | OP | 在服主开放的选项中切换当前会话模型 |
| `pandagpt.actions` | OP | 确认命令提案 |
| `pandagpt.vision` | OP | 视觉重建与后台观察 |
| `pandagpt.vision.debug` | OP | 调试粒子 |
| `pandagpt.blockhistory` | OP | 查询 CoreProtect 记录 |
| `pandagpt.community` | OP | 新增的 13 个直连插件查询，仍需符合上游权限 |
| `pandagpt.pluginstats` | OP | 22 个指定 PlaceholderAPI 扩展的本人或汇总数据 |
| `pandagpt.admin` | OP | `/pandaadmin reload · status · models · model · clearchat` |

## 🛠️ 构建

```bash
mvn --batch-mode --no-transfer-progress clean verify
```

产物：`target/PandaGPT-3.7.0.jar`。📖 [开发指南](docs/wiki/zh/Development.md)

---

<div align="center">

<sub>Made with 🐼 for Minecraft servers · <a href="README.en.md">Read in English</a></sub>

</div>
