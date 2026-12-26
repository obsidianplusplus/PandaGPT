<div align="right">

🌐 [简体中文](README.md) · **English**

</div>

<div align="center">

# 🐼 PandaGPT

### A zero-command AI agent for Minecraft

**It sees, remembers, looks things up and reminds you. Players just talk.**

[![Paper](https://img.shields.io/badge/Paper-26.3-1f6feb?style=flat-square)](https://papermc.io/)
[![Java](https://img.shields.io/badge/Java-25-e76f00?style=flat-square&logo=openjdk&logoColor=white)](https://adoptium.net/)
[![Version](https://img.shields.io/badge/version-3.6.0-2ea44f?style=flat-square)](https://github.com/obsidianplusplus/PandaGPT)
[![Build](https://img.shields.io/github/actions/workflow/status/obsidianplusplus/PandaGPT/build.yml?style=flat-square&label=build)](https://github.com/obsidianplusplus/PandaGPT/actions)
<br/>
![Providers](https://img.shields.io/badge/provider_presets-20%2Bcustom-8957e5?style=flat-square)
![Integrations](https://img.shields.io/badge/plugin_integrations-38-d29922?style=flat-square)
![Skills](https://img.shields.io/badge/skills-80-0a7ea4?style=flat-square)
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
The first turn selects a small set from 166 tools and 80 skills using permissions, the current task and recent conversation. The model can discover more permitted tools during the turn. A session runtime lets the model maintain a plan, interpret current activity and schedule bounded rechecks by time or changed state.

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
Hooks into 38 plugins such as Vault, LuckPerms, WorldGuard, Towny and Essentials, and reaches many more through PlaceholderAPI.

</td>
<td valign="top">

### 🛡️ Safe by design
Every state change needs the player's confirmation and runs as that player. Work is bounded and backs off when the server is busy.

</td>
</tr>
</table>

## 3.6.0 · Find tools that are available to you

This release adds **71 tools, 19 integrations and 27 skills**. The 22 player tools and 17 field and engineering tools work without third-party plugins. Another 32 tools depend on installed integrations.

| In chat | Result |
|---|---|
| `panda tools` or `panda tools 2` | Browse six eligible examples per page. Click to fill the chat input |
| `panda tools redstone` or `panda tools WorldEdit` | Search by topic or browse a specific integration. Hover over a prompt for its tool ID |
| `panda plugins` | List integrations with usable tools. Click a name and send to see its examples |
| `panda which stacks can I merge to free space?` | Get a suggested sequence and space estimate. You move the items yourself |
| `panda how many blocks per layer for a radius 12 dome?` | Estimate each layer and the total number of blocks |

Menu browsing runs locally. Sending an actual question lets the model choose permitted tools. Admins can run `/pandaadmin integrations PlayerName` to check detection and access. Menu labels cover 12 languages. Examples use Chinese or English.

[Offline handbook in Chinese](docs/handbook-3.6.0.zh.html) (download and open in a browser) · [166 tools and parameters](docs/wiki/en/Tool-Reference.md) · [Player tools](docs/wiki/en/Player-Workbench.md) · [Field and engineering](docs/wiki/en/Field-Engineering.md) · [Maps and selections](docs/wiki/en/Atlas-Plugins.md) · [Clients and voice](docs/wiki/en/Network-Plugins.md) · [Economy and RPG](docs/wiki/en/Gameplay-Plugins.md) · [All integrations](docs/wiki/en/Plugin-Integrations.md)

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

**1. Install**: put `PandaGPT-3.6.0.jar` in `plugins/` and restart.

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

Install a plugin and it just works; missing plugins hide themselves. No configuration:

| 💰 Vault | 🧩 PlaceholderAPI | 🎖️ LuckPerms | 🛡️ WorldGuard | 🏡 GriefPrevention | 🏰 Towny |
|:---:|:---:|:---:|:---:|:---:|:---:|
| **🗺️ Lands** | **🏠 EssentialsX** | **🕵️ CoreProtect** | **⚔️ mcMMO** | **✨ AuraSkills** | **🧑 Citizens** |
| **🛒 Shopkeepers** | **📜 Quests** | **🏝️ BentoBox** | **🎨 ItemsAdder** | **🧰 Oraxen** | **⛏️ Jobs Reborn** |
| **🌐 Multiverse-Core 5** | **➕ PAPI expansions** | | | | |

Native adapters now cover NPCs, shop trading sessions, quest stages, islands, custom items, professions and multiple worlds. Other gameplay plugins can still use PlaceholderAPI and server docs. 📖 [Plugin Integrations](docs/wiki/en/Plugin-Integrations.md)

## 🏗️ How it works

```mermaid
flowchart LR
    P["🎮 Player talks"] --> A["🧠 Agent<br/>system prompt + skill catalog"]
    A -->|load_skill| S["📜 80 skills"]
    A -->|tool calls| T["🛠️ 166 tools<br/>bounded concurrent reads"]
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
| `pandagpt.admin` | OP | `/pandaadmin reload · status · models · model · clearchat` |

## 🛠️ Building

```bash
mvn --batch-mode --no-transfer-progress clean verify
```

Output: `target/PandaGPT-3.6.0.jar`. 📖 [Development](docs/wiki/en/Development.md)

---

<div align="center">

<sub>Made with 🐼 for Minecraft servers · <a href="README.md">阅读中文版</a></sub>

</div>
