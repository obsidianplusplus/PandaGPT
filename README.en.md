<div align="right">

🌐 [简体中文](README.md) · **English**

</div>

<div align="center">

# 🐼 PandaGPT

### A zero-command AI agent for Minecraft

**It sees, remembers, looks things up and reminds you. Players just talk.**

[![Paper](https://img.shields.io/badge/Paper-26.3-1f6feb?style=flat-square)](https://papermc.io/)
[![Java](https://img.shields.io/badge/Java-25-e76f00?style=flat-square&logo=openjdk&logoColor=white)](https://adoptium.net/)
[![Version](https://img.shields.io/badge/version-3.7.0-2ea44f?style=flat-square)](https://github.com/obsidianplusplus/PandaGPT)
[![Build](https://img.shields.io/github/actions/workflow/status/obsidianplusplus/PandaGPT/build.yml?style=flat-square&label=build)](https://github.com/obsidianplusplus/PandaGPT/actions)
<br/>
![Providers](https://img.shields.io/badge/provider_presets-20%2Bcustom-8957e5?style=flat-square)
![Integrations](https://img.shields.io/badge/plugin_integrations-73-d29922?style=flat-square)
![Skills](https://img.shields.io/badge/skills-135-0a7ea4?style=flat-square)
![Languages](https://img.shields.io/badge/languages-12-cf222e?style=flat-square)

[✨ Highlights](#-highlights) · [🎬 Demo](#-a-conversation) · [🚀 Quick start](#-quick-start) · [🤖 Models](#-supported-models) · [🧩 Features](#-features) · [🔌 Plugins](#-plugin-ecosystem) · [📚 Wiki](docs/wiki/en/Home.md) · [📝 Changelog](CHANGELOG.en.md)

</div>

---

## ✨ Highlights

<table>
<tr>
<td width="33%" valign="top">

### 🗣️ Zero commands
Try `panda help me get home` or `@Panda! What is this?`. Send `panda chat mode` for a 60-second window where chat goes to Panda. Use `exit chat` to return to the normal channel.

</td>
<td width="33%" valign="top">

### 🧠 A real agent
The first turn selects a small set from 426 tools and 135 skills using permissions, the current task and recent conversation. The model can discover more permitted tools during the turn. A session runtime lets the model maintain a plan, interpret current activity and schedule bounded rechecks by time or changed state.

</td>
<td width="33%" valign="top">

### 👁️ It can see
No client mod needed: the server reconstructs the player's view with raycasting and vanilla textures, so "that furnace over there" just works.

</td>
</tr>
<tr>
<td valign="top">

### 🔔 Knows when to stay quiet
Proactive tips are checked before they're sent, strictly rate-limited and deduplicated. Most of the time it chooses silence.

</td>
<td valign="top">

### 🔌 Knows your server
Includes 51 direct plugin integrations and 22 expansion profiles for claims, research, quests, minigames, statistics and performance.

</td>
<td valign="top">

### 🛡️ Safe by design
Every state change needs the player's confirmation and runs as that player. Work is bounded and backs off when the server is busy.

</td>
</tr>
</table>

## 3.7.0 · Inspect, calculate and look up plugin data

This release adds **260 tools, 55 skills and 35 plugin integrations**. Of the new tools, 176 work without third-party plugins and 84 depend on optional integrations. Examples, skills and the two discovery functions are counted separately.

| Guide | New tools | Try it in chat |
|---|---:|---|
| [Player insights](docs/wiki/en/Player-Insights.md) | 64 | `panda Which of my cobblestone stacks differ in metadata?` |
| [Crosshair checks](docs/wiki/en/Sight-Checks.md) | 65 | Aim at a hopper within eight blocks and ask `panda Is this hopper enabled and where does it feed?` |
| [Local calculators](docs/wiki/en/Local-Calculators.md) | 47 | `panda calc round_robin 9 3 12` gives 36 games, nine rounds and 216 minutes with synchronized rounds and no changeover |
| [13 direct adapters](docs/wiki/en/Community-Plugins.md) | 31 | `panda Have I unlocked the research for this Slimefun item?` |
| [22 expansion profiles](docs/wiki/en/Expansion-Plugins.md) | 53 | `panda Check my ping trend in Plan` requires the target plugin, PlaceholderAPI and its expansion |

Use `panda tools new` to browse eligible additions, `panda plugins` to filter by plugin and `panda calc` to select a template and edit its numbers. These menus and explicit calculations run locally. Free-form questions use the configured model and may send tool results to that provider.

Check an online player with `/pandaadmin integrations PlayerName`. Both new permissions default to operators. The 13 direct adapters require `pandagpt.community` and applicable upstream permissions. The 22 profiles require `pandagpt.pluginstats` and reserve their identifiers for the dedicated tools.

[Offline handbook in Chinese](docs/handbook-3.7.0.zh.html) · [426 tools and parameters](docs/wiki/en/Tool-Reference.md) · [All 73 integrations](docs/wiki/en/Plugin-Integrations.md) · [Upgrade steps](docs/wiki/en/Installation.md)

## Vision in 3.5.0

Use `panda vision` for suggestions and **`panda scan`** for a private 15×5 distance grid. Open chat and hover over a cell for block type, distance and coordinates. A local scan requires no model key and writes no PNG or long-term memory. It requires `pandagpt.vision` (operators by default).

| Goal | Try saying |
|---|---|
| Distant details | `panda Zoom in on the distant block under my crosshair` |
| Building feedback | `panda Use a clean view to critique the wood and stone colors` |
| Measure two targets | `panda How far apart are the chest on the left and the furnace on the right?` |
| Follow up | `panda What was in the top left corner of that scan?` |
| Check changes | `panda Look again and compare with the previous view` |

[Vision guide and three views](docs/wiki/en/Vision-and-Perception.md) · [Configuration](docs/wiki/en/Configuration.md)

Download the [offline viewer](docs/vision-viewer.html), open it locally and select a matching `metadata.json` and PNG files to inspect the scene and measure distances.

## More ideas

Send `panda examples` for a list tailored to your permissions. Click a suggestion to edit it in chat before sending.

| Task | Try saying |
|---|---|
| Expedition check | `panda Am I ready for the Nether? What am I missing?` |
| Material costs | `panda How many blocks for four walls around a 5×4 footprint, three high, with a 1×2 doorway?` |
| Storage | `panda How many empty 27-slot chests for 1800 cobblestone?` |
| Answer style | `panda style coach` or `panda style short` |
| Model selection | `panda models` lists options. `panda model fast` picks an enabled profile. |

Admins can inspect choices with `/pandaadmin models` and persist a server default with `/pandaadmin model <id>`, which reloads the plugin. Players need a configured `player_choices` list and `pandagpt.models`. Switching clears the temporary chat, plan and pending commands. See [model and data settings](docs/wiki/en/Model-Providers.md).

## 🎬 A conversation

```text
<Steve> panda how do I use that furnace on the left?
  👀 Looking…
[Panda] #3 on your left is a furnace (outlined with particles). Ore goes on top, fuel below,
        results on the right. You have 12 raw iron and 5 coal: enough for 12 ingots.

<Steve> panda I want an iron pickaxe
[Panda] Goal set. You still need 2 sticks; you have planks, so craft them at a table.

<Steve> panda design a small 7×7 cabin here
  🏗 Building a preview…
[Panda] The preview is in front of you (only you can see it). It needs 96 oak planks,
        24 cobblestone and 4 glass; you're 31 planks short. Shall I make that a goal?

               (night falls, Steve is 230 blocks away)
[Panda] It's getting dark. Home is 230 blocks north-east. Want me to guide you?

<Steve> panda take me home
[Panda] 🧭 home ↗ 230 blocks · height +8
```

### Upgrading from 3.2.0

Keep your data folder and replace the old JAR while the server is stopped. Run `/pandaadmin status` to check template overrides and `/pandaadmin status <player>` for player-specific eligibility. An existing `panda.cooldown: 5000` remains five seconds. Set `1000` to adopt the new default. See [installation](docs/wiki/en/Installation.md).

## 🚀 Quick start

> Requirements: **Paper 26.3** · **Java 25** · an API key for a model with tool calling

**1. Install**: put `PandaGPT-3.7.0.jar` in `plugins/` and restart.

**2. Add a key**: edit `plugins/PandaGPT/config.yml`

```yaml
panda:
  model_selection:
    provider: 'openai'     # openai gemini anthropic deepseek qwen moonshot zhipu doubao …
    openai:
      api_key: 'sk-...'    # or the PANDAGPT_OPENAI_API_KEY environment variable
```

**3. Reload**: `/pandaadmin reload`, then say `panda hello` in chat.

> 🖼️ The vanilla textures needed for vision are **downloaded from Mojang by the plugin itself**, with SHA-1 verification at every step. No scripts needed.

📖 Full guide: [Installation & Upgrading](docs/wiki/en/Installation.md)

## 🤖 Supported models

<table>
<tr><th>International</th><th>China</th><th>Other</th></tr>
<tr>
<td valign="top">

- **OpenAI** GPT
- **Google** Gemini
- **Anthropic** Claude (native API)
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

- **DeepSeek**
- **Qwen** (Alibaba Cloud Model Studio)
- **Kimi** (Moonshot AI)
- **Zhipu GLM**
- **Doubao** (Volcengine Ark)
- **SiliconFlow**
- **Tencent Hunyuan** (TokenHub)
- **StepFun**

</td>
<td valign="top">

- **OpenRouter** (one key, hundreds of models)
- **Any OpenAI-compatible endpoint** (vLLM, LiteLLM, One API…)

</td>
</tr>
</table>

Models without image input work too: with `vision` off, vision results reach the model as text. 📖 [Model Providers](docs/wiki/en/Model-Providers.md)

## 🧩 Features

| | Feature | Try saying |
|:---:|---|---|
| 🧭 | **Task plans and bounded follow-ups** | "Help me prepare for the Nether; follow up if useful" · "Leave that for now and look here" |
| 🧠 | **Game memory & distillation** | "why did I die last time?" · "remember this lesson" · "organize my memories" |
| 📍 | **Place memory & guidance** | "remember this as home" · "take me home" |
| 👁️ | **Vision & object pointing** | "what's in front of me?" · "how do I use that furnace on the left?" |
| ⚒️ | **Goals & real recipes** | "I want an iron pickaxe" · "what can I craft now?" |
| 🏗️ | **Ghost-block building preview** | "design a 7×7 cabin here" |
| ⏰ | **Reminders** | "remind me to harvest wheat in ten minutes" · "tell me to go home before dark" |
| 💀 | **Death recall** | "where did I just die? Is my stuff still there?" |
| 📊 | **Statistics & advancements** | "how many diamonds did I mine today?" · "what advancement next?" |
| 📝 | **Personal notes** | "note that I like Japanese-style builds" |
| 🗡️ | **Items & trades** | "how long will this sword last?" · "who sells Mending nearby?" |
| 📚 | **Server knowledge** | "can I claim land here?" |
| ⚡ | **Command proposals** | "take me to spawn" → click Confirm |
| 🔔 | **Proactive tips** | One useful sentence when materials are ready, you're far from home at night, or drops are about to despawn |

📖 [Talking to Panda](docs/wiki/en/Talking-to-Panda.md) · [Creative Features](docs/wiki/en/Creative-Features.md) · [Agent & Tools](docs/wiki/en/Agent-and-Tools.md)

## 🔌 Plugin ecosystem

The [integration matrix](docs/wiki/en/Plugin-Integrations.md) lists switches, requirements and examples. There are 51 direct integrations including PlaceholderAPI itself, plus 22 profiles that use named expansions.

- [New direct integrations](docs/wiki/en/Community-Plugins.md) · HuskClaims, HuskHomes, HuskTowns, Residence, GriefDefender, AdvancedRegionMarket, Parties, MarriageMaster, UltraCosmetics, Minepacks, Slimefun, BreweryX, Bolt
- [New expansion profiles](docs/wiki/en/Expansion-Plugins.md) · AdvancedAchievements, ajParkour, AlonsoLevels, Autorank, BasicQuests, BeautyQuests, BedWars1058, CombatLogX, DeluxeCombat, DungeonsXL, MobHunting, MyPet, Parkour, PvPManager, Rankup, ScreamingBedWars, Statz, TNTRun_reloaded, VotingPlugin, MineChess, spark, Plan
- Existing integrations include [maps and selections](docs/wiki/en/Atlas-Plugins.md), [clients and voice](docs/wiki/en/Network-Plugins.md), [economy and custom items](docs/wiki/en/Gameplay-Plugins.md), claims, permissions and quests.

## 🏗️ How it works

```mermaid
flowchart LR
    P["🎮 Player talks"] --> A["🧠 Agent<br/>system prompt + skill catalog"]
    A -->|load_skill| S["📜 135 skills"]
    A -->|tool calls| T["🛠️ 426 tools<br/>bounded concurrent reads"]
    T --> W["🌍 World · inventory · memory"]
    T --> I["🔌 Plugin APIs"]
    T --> V["👁️ Vision"]
    T -->|results & images| A
    A --> R["💬 Answer + confirm buttons"]
```

- **The task runtime** lets AI choose a plan, recheck conditions and routine proactive messages. Defaults allow 3 automatic follow-up turns per request, each potentially using multiple model calls. Working plans do not survive restart. 📖 [Agent Runtime](docs/wiki/en/Agent-Runtime.md)
- **Skills** are Markdown files you can edit, add or disable; only the catalog sits in the system prompt and full text loads on demand. 📖 [Skills & Prompts](docs/wiki/en/Skills-and-Prompts.md)
- **Bukkit access stays on the main thread**; model requests, file I/O and asynchronous waits use background workers. World sampling shares a default 2 ms soft budget per tick and backs off under load. 📖 [Performance](docs/wiki/en/Performance.md)
- **Commands are never executed automatically**; they can only be proposed and confirmed by the player. 📖 [Command Proposals](docs/wiki/en/Command-Proposals.md)

<div align="center">

![Official textures in a synthetic validation scene](docs/texture-preview.png)

<sub>Server-side raycast reconstruction with vanilla textures (synthetic validation scene, not a server screenshot)</sub>

</div>

## 📚 Documentation

<table>
<tr>
<td valign="top">

**Getting started**
- 📦 [Installation](docs/wiki/en/Installation.md)
- 🤖 [Model Providers](docs/wiki/en/Model-Providers.md)
- 💬 [Talking to Panda](docs/wiki/en/Talking-to-Panda.md)

</td>
<td valign="top">

**How it works**
- 🧠 [Agent & Tools](docs/wiki/en/Agent-and-Tools.md)
- 🧭 [Agent Runtime](docs/wiki/en/Agent-Runtime.md)
- 🧠 [Game Memory & Distillation](docs/wiki/en/Game-Memory.md)
- 📜 [Skills & Prompts](docs/wiki/en/Skills-and-Prompts.md)
- 🔔 [Proactive Assistant](docs/wiki/en/Proactive-Assistant.md)
- 👁️ [Vision & Perception](docs/wiki/en/Vision-and-Perception.md)

</td>
<td valign="top">

**Gameplay**
- ✨ [Creative Features](docs/wiki/en/Creative-Features.md)
- 🔌 [Plugin Integrations](docs/wiki/en/Plugin-Integrations.md)
- ⚡ [Command Proposals](docs/wiki/en/Command-Proposals.md)

</td>
<td valign="top">

**Operations**
- ⚙️ [Configuration](docs/wiki/en/Configuration.md)
- 🌍 [Languages](docs/wiki/en/Languages.md)
- 🔑 [Permissions & Admin](docs/wiki/en/Permissions-and-Admin.md)
- 🚀 [Performance](docs/wiki/en/Performance.md)
- 🛡️ [Privacy & Security](docs/wiki/en/Privacy-and-Security.md)
- ❓ [FAQ](docs/wiki/en/FAQ.md)
- 🛠️ [Development](docs/wiki/en/Development.md)

</td>
</tr>
</table>

## 🔑 Permissions

| Permission | Default | Purpose |
|---|:---:|---|
| `pandagpt.use` | everyone | Talk to Panda |
| `pandagpt.models` | OP | Select an admin-enabled model for the current session |
| `pandagpt.actions` | OP | Confirm command proposals |
| `pandagpt.vision` | OP | Vision and background observation |
| `pandagpt.vision.debug` | OP | Debug particles |
| `pandagpt.blockhistory` | OP | CoreProtect lookups |
| `pandagpt.community` | OP | Queries for 13 direct integrations, subject to upstream permissions |
| `pandagpt.pluginstats` | OP | Personal or aggregate data from 22 specific PlaceholderAPI expansions |
| `pandagpt.admin` | OP | `/pandaadmin reload · status · models · model · clearchat` |

## 🛠️ Building

```bash
mvn --batch-mode --no-transfer-progress clean verify
```

Output: `target/PandaGPT-3.7.0.jar`. 📖 [Development](docs/wiki/en/Development.md)

---

<div align="center">

<sub>Made with 🐼 for Minecraft servers · <a href="README.md">阅读中文版</a></sub>

</div>
