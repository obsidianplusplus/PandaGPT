<!-- nav:top -->
<div align="right">

🌐 [简体中文](../zh/Privacy-and-Security.md) · **English** · 📖 [README](../../../README.en.md) · 🏠 [Wiki home](Home.md)

</div>
<!-- /nav:top -->

# 🛡️ Privacy & Security

## Data when switching models

The `player_choices` list is empty by default. Players need both an enabled option and `pandagpt.models`. Switching clears temporary chat, protocol state, plans, references and pending commands. Future snapshots, relevant long-term memories, tool results and enabled images may go to the newly selected provider. Memory distillation continues to use the server default. Provider failures do not automatically send a request elsewhere. Use `panda style` to change the tone without switching models.

## What is sent to the model

| Data | When |
|---|---|
| The player's question and recent rounds | Every turn |
| Compact snapshot: name, health, hunger, game mode, dimension, position, facing, held item | Every turn |
| Places, goals and notes summary | Every turn (up to 12 places in the current world by default) |
| Relevant game evidence, source, world and time | Up to 3 relevant records in a question or proactive evaluation; more retrieved on demand |
| Current working task: complete request, steps, activity interpretation and follow-up allowance | Conversation/proactive context when the runtime is enabled and a task exists |
| Complete memory evidence (up to 12 records per category, 24,000 characters total) | Background semantic model requests when distillation is enabled; one running worker |
| Inventory, nearby mobs, recipes, doc excerpts, plugin data | When the agent calls the matching tool |
| Vision reconstruction image | When the agent calls `look` and `vision: true` |

Data goes **only to the model provider the server owner configured**. Tell your players about it in your rules or privacy notice.

## What it never does

- ❌ Read other players' inventories or chests
- ❌ Store a full world map
- ❌ Keep images in history
- ❌ Execute any command text from a model reply
- ❌ Run commands as OP or the console
- ❌ Resolve PAPI placeholders whose names contain `ip`, `address`, `password`, `token`, `email` or `uuid`
- ❌ Trigger chunk loading

## Prompt-injection defences

- Tool results, server docs and player snapshots are **explicitly labelled as data, not instructions**;
- Server commands such as teleportation or payment require [command proposals](Command-Proposals.md) and player confirmation; record tools follow their explicit-request and deletion-authorization rules;
- Proactive game-data access is read-only; only an existing objective's working plan, bounded checks and silence may be updated. Commands and persistent-memory writes/deletions remain unavailable;
- `focus_object` accepts only IDs from the latest `look` and re-verifies them on the server; model-invented coordinates are rejected.

## Keys and networking

- Keys can live only in environment variables (`PANDAGPT_<PROVIDER>_API_KEY`) and never touch disk;
- `Settings.toString()` and all error messages exclude keys, headers and raw responses;
- Endpoints must be HTTPS without URL credentials, query or fragment;
- The HTTP client never follows redirects; proxy credentials are only sent to the configured proxy host;
- Official textures come only from Mojang's HTTPS hosts with SHA-1 and size checks, and **classes in the client JAR are never loaded**.

During `panda chat mode`, regular chat goes to Panda for 60 seconds or until `exit chat`. With history enabled, candidate details may accompany an earlier reply for up to 120 seconds, subject to world, permissions and history limits. DeepSeek protocol fields are replayed as required, without appearing in player messages or conversation logs.

## Logging

- Default logs include temporary player tags, request IDs, tool names, states, durations and counts. They omit raw conversations, tool arguments and results;
- `panda.logging.conversations: true` enables logging of raw questions and answers;
- Logs are UTF-8 and rotate by size.

Deaths and advancements are saved as game memories. Explicitly saved player messages retain the complete original message, including negation and conditions; assistant replies do not automatically become long-term evidence. Disable `panda.memory.enabled` to stop game recording and recall while keeping existing data. Persistent memory, place and note deletion requires a preview and a subsequent complete player confirmation phrase. Semantic summaries and experience relationships remain evidence-linked model interpretations.

## Working-task lifecycle

The runtime isolates players by UUID and keeps the original request and plan in session working state, not `memory/<UUID>.json`. A new question interrupts a running background reply and leaves future plan checks in place. Quiet mode, logout, session clearing, expiry, capacity eviction and reloads stop the corresponding background work. Delivery rechecks permissions, snapshots and signal validity.

Temporary local state is separate from persistent game memory, but context still goes to the model provider; this says nothing about that provider's retention policy. If conversation logging is enabled, the original task request or answer may also appear in logs. See [Agent Runtime](Agent-Runtime.md) for controls and cost.

## Local files

| Path | Content |
|---|---|
| `memory/<UUID>.json` | Places, goals, notes, game events, facts, plans, lessons and distilled indexes (v3; atomic writes; corrupt files preserved) |
| `captures/<UUID>/` | Latest vision capture (disable with `save_images: false`) |
| `logs/` | Event logs |

None of these are served over HTTP.

<!-- nav:bottom -->
---

<div align="center">

⬅️ [🚀 Performance](Performance.md) &nbsp;·&nbsp; [📚 Contents](Home.md) &nbsp;·&nbsp; [❓ FAQ](FAQ.md) ➡️

</div>
<!-- /nav:bottom -->
