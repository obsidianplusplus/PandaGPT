<!-- nav:top -->
<div align="right">

🌐 **简体中文** · [English](../en/Home.md) · 📖 [README](../../../README.md)

</div>
<!-- /nav:top -->

<div align="center">

# 🐼 PandaGPT Wiki

**零命令的 Minecraft AI Agent：能看、能记、会查、会提醒，玩家只需要说话。**

Paper 26.3 · Java 25 · 20 个模型服务商预设和自定义接口 · 73 个插件集成 · 135 个技能 · 12 种语言

</div>

---

## 3.7.0 · 看现场、算用料、查插件

本版新增 **260 个工具、55 个技能、35 个插件适配**。其中 176 个工具无需第三方插件，另外 84 个按插件、权限和可用数据开放。示例、技能和两个工具发现入口不计入工具数。

| 专题 | 新增工具 | 可以直接试的问法 |
|---|---:|---|
| [玩家实况](Player-Insights.md) | 64 | `panda 为什么背包里的圆石不能放在一起？` |
| [准星检查](Sight-Checks.md) | 65 | 对准 8 格内的漏斗，问 `panda 这个漏斗被锁了吗，物品往哪里走？` |
| [本地试算](Local-Calculators.md) | 47 | `panda 试算 循环赛赛程量 9 3 12` 得到 36 场、9 轮、216 分钟。假设每轮打完再开始下一轮，不计换场 |
| [13 个直连插件](Community-Plugins.md) | 31 | `panda 这件 Slimefun 物品的研究我解锁了吗？` |
| [22 个指定扩展](Expansion-Plugins.md) | 53 | `panda 用 Plan 看我最近的延迟趋势`。需要目标插件、PlaceholderAPI 和对应扩展 |

发送 `panda 功能 新增` 浏览自己能用的新增工具，`panda 插件` 按插件查找。`panda 试算` 列出模板，点击后可以改数字。这些菜单和显式试算都在本地完成。自然提问会使用服主配置的模型，工具读数可能随对话发送。

服主可用 `/pandaadmin integrations 玩家名` 检查指定在线玩家。两个新增权限默认仅 OP。直连组要求 `pandagpt.community` 和上游要求的权限，扩展组要求 `pandagpt.pluginstats`。这 22 个扩展标识已从通用占位符查询中保留给专用工具。

[离线中文手册](../../handbook-3.7.0.zh.html) · [426 项工具与参数](Tool-Reference.md) · [全部 73 个插件](Plugin-Integrations.md) · [升级步骤](Installation.md)

## 🧭 从这里开始

| 我是… | 推荐阅读 |
|---|---|
| 🆕 **第一次安装的服主** | [安装与升级](Installation.md) → [模型服务商](Model-Providers.md) → [配置参考](Configuration.md) |
| 🎮 **想知道玩家能做什么** | [和 Panda 对话](Talking-to-Panda.md) → [创意功能](Creative-Features.md) |
| 🧠 **想定制 Agent 行为** | [Agent 与工具](Agent-and-Tools.md) → [智能体运行时](Agent-Runtime.md) → [技能与提示词](Skills-and-Prompts.md) |
| 🔌 **服务器装了很多插件** | [插件集成](Plugin-Integrations.md) |
| 🛡️ **关心安全、隐私与性能** | [命令提案](Command-Proposals.md) · [安全与隐私](Privacy-and-Security.md) · [性能](Performance.md) |
| 🛠️ **想参与开发** | [开发指南](Development.md) |

## 📚 全部页面

### 入门
- 📦 [安装与升级](Installation.md)：放入 JAR、填写密钥、自动下载官方纹理，三分钟上手
- 🤖 [模型服务商](Model-Providers.md)：OpenAI、Gemini、Claude、DeepSeek、通义千问、Kimi、智谱、豆包等 20 个预设和自定义接口
- 💬 [和 Panda 对话](Talking-to-Panda.md)：零命令的交互方式与大量对话示例

### 核心机制
- 🧠 [Agent 与工具](Agent-and-Tools.md)：多步工具调用循环与 426 个工具一览
- 🧭 [智能体运行时](Agent-Runtime.md)：AI 维护计划、判断活动状态并安排有限复查
- 🧠 [游戏记忆与记忆蒸馏](Game-Memory.md)：玩家需要时找回正确的事件、事实、计划与经验
- 📜 [技能与提示词](Skills-and-Prompts.md)：渐进式披露的技能系统，以及如何编写自己的技能
- 🔔 [主动式助手](Proactive-Assistant.md)：Panda 什么时候会主动开口，又为什么常常保持安静
- 👁️ [视觉与感知](Vision-and-Perception.md)：射线重建第一人称画面、对象编号、空间与实体观察、地点记忆

### 玩法与生态
- ✨ [创意功能](Creative-Features.md)：幽灵建筑预览、粒子导航、提醒、死亡回溯、笔记等
- 🔌 [插件集成](Plugin-Integrations.md)：Vault、PlaceholderAPI、LuckPerms、WorldGuard、Towny 等
- ⚡ [命令提案](Command-Proposals.md)：Agent 如何在玩家确认后代为执行命令

### 运维

- 📝 [更新日志](../../../CHANGELOG.md)：功能、配置变化与升级事项
- ⚙️ [配置参考](Configuration.md)：`config.yml` 每一项的含义
- 🌍 [多语言](Languages.md)：12 种内置语言与自定义翻译
- 🔑 [权限与管理命令](Permissions-and-Admin.md)
- 🚀 [性能](Performance.md)：每 tick 预算、负载退让与调优
- 🛡️ [安全与隐私](Privacy-and-Security.md)
- ❓ [常见问题](FAQ.md)
- 🛠️ [开发指南](Development.md)

## 🏗️ 一图看懂

```mermaid
flowchart LR
    P["🎮 玩家<br/>panda 帮我看看这是什么"] --> A["🧠 Agent<br/>系统提示 + 技能目录"]
    A -->|load_skill| S["📜 技能"]
    A -->|调用工具| T["🛠️ 426 个工具<br/>独立只读工具受控并发"]
    T --> W["🌍 世界 / 背包 / 记忆"]
    T --> I["🔌 外部插件 API"]
    T --> V["👁️ 视觉重建"]
    T -->|结果与图片| A
    A --> R["💬 一两句回答<br/>+ 可点击的确认按钮"]
```

<!-- nav:bottom -->
---

<div align="center">

[📚 目录](Home.md) &nbsp;·&nbsp; [📦 安装与升级](Installation.md) ➡️

</div>
<!-- /nav:bottom -->
