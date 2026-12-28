<!-- nav:top -->
<div align="right">

🌐 [简体中文](../zh/Home.md) · **English** · 📖 [README](../../../README.en.md)

</div>
<!-- /nav:top -->

<div align="center">

# 🐼 PandaGPT Wiki

**A zero-command Minecraft AI agent that sees, remembers, looks things up and reminds you. Players just talk.**

Paper 26.3 · Java 25 · 20 provider presets and a custom endpoint · 73 plugin integrations · 135 skills · 12 languages

</div>

---

## 3.7.0 · Inspect, calculate and look up plugin data

This release adds **260 tools, 55 skills and 35 plugin integrations**. Of the new tools, 176 work without third-party plugins and 84 depend on optional integrations. Examples, skills and the two discovery functions are counted separately.

| Guide | New tools | Try it in chat |
|---|---:|---|
| [Player insights](Player-Insights.md) | 64 | `panda Which of my cobblestone stacks differ in metadata?` |
| [Crosshair checks](Sight-Checks.md) | 65 | Aim at a hopper within eight blocks and ask `panda Is this hopper enabled and where does it feed?` |
| [Local calculators](Local-Calculators.md) | 47 | `panda calc round_robin 9 3 12` gives 36 games, nine rounds and 216 minutes with synchronized rounds and no changeover |
| [13 direct adapters](Community-Plugins.md) | 31 | `panda Have I unlocked the research for this Slimefun item?` |
| [22 expansion profiles](Expansion-Plugins.md) | 53 | `panda Check my ping trend in Plan` requires the target plugin, PlaceholderAPI and its expansion |

Use `panda tools new` to browse eligible additions, `panda plugins` to filter by plugin and `panda calc` to select a template and edit its numbers. These menus and explicit calculations run locally. Free-form questions use the configured model and may send tool results to that provider.

Check an online player with `/pandaadmin integrations PlayerName`. Both new permissions default to operators. The 13 direct adapters require `pandagpt.community` and applicable upstream permissions. The 22 profiles require `pandagpt.pluginstats` and reserve their identifiers for the dedicated tools.

[Offline handbook in Chinese](../../handbook-3.7.0.zh.html) · [426 tools and parameters](Tool-Reference.md) · [All 73 integrations](Plugin-Integrations.md) · [Upgrade steps](Installation.md)

## 🧭 Start here

| I am… | Read |
|---|---|
| 🆕 **A server owner installing it for the first time** | [Installation](Installation.md) → [Model Providers](Model-Providers.md) → [Configuration](Configuration.md) |
| 🎮 **Curious what players can do** | [Talking to Panda](Talking-to-Panda.md) → [Creative Features](Creative-Features.md) |
| 🧠 **Customising the agent** | [Agent & Tools](Agent-and-Tools.md) → [Agent Runtime](Agent-Runtime.md) → [Skills & Prompts](Skills-and-Prompts.md) |
| 🔌 **Running lots of plugins** | [Plugin Integrations](Plugin-Integrations.md) |
| 🛡️ **Focused on safety, privacy and performance** | [Command Proposals](Command-Proposals.md) · [Privacy & Security](Privacy-and-Security.md) · [Performance](Performance.md) |
| 🛠️ **Contributing code** | [Development](Development.md) |

## 📚 All pages

### Getting started
- 📦 [Installation & Upgrading](Installation.md): drop in the JAR, add a key, official textures download themselves
- 🤖 [Model Providers](Model-Providers.md): OpenAI, Gemini, Claude, DeepSeek, Qwen, Kimi, GLM, Doubao and more (20 presets plus custom)
- 💬 [Talking to Panda](Talking-to-Panda.md): how the zero-command interface works, with lots of examples

### How it works
- 🧠 [Agent & Tools](Agent-and-Tools.md): the multi-step tool loop and all 426 tools
- 🧭 [Agent Runtime](Agent-Runtime.md): model-maintained plans, activity interpretations and bounded checks
- 🧠 [Game Memory & Distillation](Game-Memory.md): recover the right event, fact, plan or lesson when needed
- 📜 [Skills & Prompts](Skills-and-Prompts.md): progressively disclosed skills and how to write your own
- 🔔 [Proactive Assistant](Proactive-Assistant.md): when Panda speaks up unprompted, and why it usually stays quiet
- 👁️ [Vision & Perception](Vision-and-Perception.md): raycast first-person reconstruction, object IDs, space and entity observation, place memory

### Gameplay & ecosystem
- ✨ [Creative Features](Creative-Features.md): ghost-block building previews, particle guidance, reminders, death recall, notes and more
- 🔌 [Plugin Integrations](Plugin-Integrations.md): Vault, PlaceholderAPI, LuckPerms, WorldGuard, Towny and more
- ⚡ [Command Proposals](Command-Proposals.md): how the agent runs commands only after the player confirms

### Operations

- 📝 [Changelog](../../../CHANGELOG.en.md): features, configuration changes and upgrade notes
- ⚙️ [Configuration](Configuration.md): every `config.yml` option explained
- 🌍 [Languages](Languages.md): 12 built-in languages and custom translations
- 🔑 [Permissions & Admin](Permissions-and-Admin.md)
- 🚀 [Performance](Performance.md): per-tick budgets, load shedding and tuning
- 🛡️ [Privacy & Security](Privacy-and-Security.md)
- ❓ [FAQ](FAQ.md)
- 🛠️ [Development](Development.md)

## 🏗️ The big picture

```mermaid
flowchart LR
    P["🎮 Player<br/>panda what is this?"] --> A["🧠 Agent<br/>system prompt + skill catalog"]
    A -->|load_skill| S["📜 Skills"]
    A -->|tool calls| T["🛠️ 426 tools<br/>bounded concurrent reads"]
    T --> W["🌍 World / inventory / memory"]
    T --> I["🔌 Plugin APIs"]
    T --> V["👁️ Vision reconstruction"]
    T -->|results & images| A
    A --> R["💬 A one- or two-sentence answer<br/>+ clickable confirm buttons"]
```

<!-- nav:bottom -->
---

<div align="center">

[📚 Contents](Home.md) &nbsp;·&nbsp; [📦 Installation](Installation.md) ➡️

</div>
<!-- /nav:bottom -->
