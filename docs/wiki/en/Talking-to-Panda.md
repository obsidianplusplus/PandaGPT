<!-- nav:top -->
<div align="right">

🌐 [简体中文](../zh/Talking-to-Panda.md) · **English** · 📖 [README](../../../README.en.md) · 🏠 [Wiki home](Home.md)

</div>
<!-- /nav:top -->

# 💬 Talking to Panda

> Start with `panda` or `@panda` in chat. These examples use the default name. Available features depend on your server settings and permissions.

## Choose examples, style and model

- `panda examples` or `panda help` lists suggestions for the tools available to you. Click to edit before sending.
- `panda style` lists four styles. Use `panda style short` for conclusions, `panda style detailed` for explanations, `panda style coach` for one step at a time and `panda style auto` to reset. Style changes preserve the conversation.
- `panda models` shows your choices. With permission, use `panda model fast` for a profile named fast or `panda model default` to return to the default. Switching clears temporary chat, plans and pending commands. Reminders and long-term memory remain. Related game records may be sent to the new provider.
- Menu and style controls run locally. Leaving the server, reloading, session expiry or clearing sessions resets these preferences.

## Trigger rules

- The name matches only at the beginning, case-insensitively. Try `panda hi`, `@Panda! look here` or `Panda: where am I?`. Chinese, Japanese and Korean text can follow directly, as in `panda帮我回家`. Neither `pandastore` nor a mid-sentence mention triggers Panda.
- Admins can change `panda.trigger_word` or add names with `panda.trigger_aliases: [熊猫, 小潘]`. Aliases default to an empty list.
- Questions are hidden by default (`cancel_chat_message: true`). Chat events already cancelled by another plugin are ignored.
- Each player has one turn in progress at a time. New configurations default to a one-second cooldown. During a turn or cooldown you can queue one different follow-up for later processing.

### Chat mode

Send `panda chat mode` or `panda 连续对话` and wait for confirmation. **For 60 seconds, all regular chat goes privately to Panda**, even on servers with public questions. Try “What about the second one?” or “Take me there.” Recent candidates help resolve references. Live facts such as positions and items still need verification.

Send `exit chat` or `退出对话` to leave early. After expiry, disconnect or plugin reload, ordinary chat resumes. Use the prefix again for questions and command confirmations. Public chat such as “do it” cannot confirm a command. For memory deletion, use the exact `panda 确认遗忘 <UUID>` shown in the preview. The complete confirmation code is hidden even when sent on its own.

While a turn runs, the action bar shows what Panda is doing, e.g. `👀 Looking…`, `🏗 Building a preview…`, `💰 Checking your balance…`.

## Examples

### 🧭 Places and navigation

| You say | Panda |
|---|---|
| `panda remember my current location as home` | Saves the position where you are standing as "home" |
| `panda remember this chest` | Verifies the chest before saving its exact block. If the observation fails, your standing position stays unsaved |
| `panda where's my home?` | Distance, height difference and which way to turn |
| `panda take me home` | Starts particle guidance with an action-bar arrow; ends on arrival |
| `panda what places do you remember?` | Lists places in the current world |
| `panda forget the mine entrance` | Deletes that place |

### 👁️ Seeing and understanding

| You say | Panda |
|---|---|
| `panda what am I pointing at?` | Checks your crosshair with a single ray. Requires vision access |
| `panda how do I use that furnace on the left?` | Inspects the scene and verifies the furnace before explaining. Particle outlines require debug permission |
| `panda is it safe around here?` | Checks mobs, time and light against your health and gear |
| `panda what was here a moment ago?` | Recalls the latest background observation |

### ⚒️ Crafting and goals

| You say | Panda |
|---|---|
| `panda track my progress toward crafting an iron pickaxe` | Sets a goal and checks server recipes against your inventory |
| `panda what can I craft right now?` | Suggests options from checked recipes and inventory materials |
| `panda I'm going mining` | Checks torches, pickaxes and food, and reminds you when you leave home |

### 🏗️ Creative and everyday

| You say | Panda |
|---|---|
| `panda design a 7×7 wooden cabin here` | Previews it with ghost blocks only you can see and lists missing materials |
| `panda remind me to harvest wheat in ten minutes` | Real-time reminder |
| `panda tell me to go home before dark` | Game-event reminder (sunset / nightfall / sunrise) |
| `panda where did I just die? Is my stuff still there?` | Death location, cause, drops and time left, and can guide you back |
| `panda note that I like Japanese-style builds` | Long-term note that later advice takes into account |
| `panda how long will this sword last?` | Durability, enchantments, repair cost |
| `panda who nearby sells Mending?` | Lists visible villager and wandering-trader trades |
| `panda how many diamonds did I mine today?` | Session and lifetime statistics |
| `panda which advancement should I go for next?` | Unfinished advancements, closest first |

### 🏙️ Server and plugins

| You say | Panda |
|---|---|
| `panda can I claim land here?` | Answers only from `knowledge.md` and installed plugins, never invents |
| `panda how much money do I have? Can I afford a diamond sword?` | Reads your Vault balance |
| `panda whose land is this?` | Queries WorldGuard / GriefPrevention / Towny / Lands |
| `panda what do I need for the next rank?` | Reads LuckPerms promotion tracks |
| `panda who broke my chest?` | Queries CoreProtect block history (permission required) |
| `panda teleport me to spawn` | Can propose `/spawn` if enabled, allowed and permitted. Review the command, then click the button or send `panda do it` |

### 🤫 Managing the conversation

| You say | Effect |
|---|---|
| `panda don't disturb me` | Quiet mode: no proactive tips, goal bar hidden |
| `panda you can remind me again` | Back to assist mode |
| `panda forget our conversation` | Clears chat history; places, goals and notes stay |

## When you say nothing

- 🛏️ Sleeping in a bed or using a respawn anchor saves your respawn point as "home". A home you named yourself takes priority.
- 🔔 The [Proactive Assistant](Proactive-Assistant.md) may say one short sentence at worthwhile moments (goal materials ready, far from home at nightfall, drops about to despawn after a death), but stays quiet most of the time.
- ⚠️ Urgent local risks such as drops or lava appear in the action bar immediately, without waiting for the model.
- 👀 Low-frequency background observation of nearby geometry for later recall; it **never calls the model** and costs nothing.

## Multi-step tasks and follow-ups

Try `panda help me prepare for the Nether; check equipment and supplies and follow up if useful`. The model can keep a plan and choose bounded checks later or after changed observations. It still decides whether new evidence warrants a message. Simple questions need no ongoing plan. Follow-up turns use the model; working plans do not survive restart.

A new question takes priority over a running background turn. Ordinary follow-up questions leave scheduled checks in place. Try `panda stop checking in` to cancel the next check or `panda end this temporary plan` to end both. Timed reminders and tracked goals are managed separately. See [Agent Runtime](Agent-Runtime.md).

## Answer language

Panda answers in the language you asked in; when unclear it uses your client language. The plugin's own messages follow your client language too; see [Languages](Languages.md).

<!-- nav:bottom -->
---

<div align="center">

⬅️ [🤖 Model Providers](Model-Providers.md) &nbsp;·&nbsp; [📚 Contents](Home.md) &nbsp;·&nbsp; [🧠 Agent & Tools](Agent-and-Tools.md) ➡️

</div>
<!-- /nav:bottom -->
