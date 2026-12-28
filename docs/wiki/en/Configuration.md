<!-- nav:top -->
<div align="right">

🌐 [简体中文](../zh/Configuration.md) · **English** · 📖 [README](../../../README.en.md) · 🏠 [Wiki home](Home.md)

</div>
<!-- /nav:top -->

# ⚙️ Configuration

The configuration lives in `plugins/PandaGPT/config.yml` (currently `config_version: 3`). After editing, run `/pandaadmin reload`: the plugin **fully validates and builds the new modules first** and swaps them in only when everything succeeds; on any error the running service is kept and the reason is shown in chat and the console.

> PandaGPT 3.7.0 keeps `config_version: 3`. Upgrades fill missing keys and retain existing values. An older `cooldown: 5000` still means five seconds. Set it to `1000` to use the new one-second default.

## Contents

[Language](#language) · [Agent](#agent) · [Conversation](#conversation) · [Model](#model) · [Requests](#requests) · [Game Memory](#game-memory-and-distillation) · [Perception](#perception) · [Vision](#vision) · [Features](#features) · [Integrations](#integrations) · [Commands](#commands) · [Logging](#logging) · [Proxy](#proxy)

## Language

| Key | Default | Meaning |
|---|---|---|
| `panda.language.default` | `zh_CN` | Language for the console and unmatched clients |
| `panda.language.per_player` | `true` | Show plugin messages in each player's client language |

See [Languages](Languages.md).

## Agent

| Key | Default | Range | Meaning |
|---|---|---|---|
| `panda.agent.max_steps` | 8 | 2–16 | Model steps per turn, reserving the last step for the answer. Legacy 1 runs as 2 |
| `panda.agent.max_tool_calls` | 16 | 1–48 | Tool calls per turn |
| `panda.agent.max_parallel_reads` | 3 | 1–8 | Concurrent independent reads; writes and unmarked tools remain sequential |
| `panda.agent.turn_timeout_seconds` | 120 | 10–600 | Total time per turn, including all model requests and tools |
| `panda.agent.max_tool_result_chars` | 6000 | 500–32000 | Tool result budget; oversized memory evidence is rejected, other truncation is labeled |
| `panda.agent.proactive` | `true` | | AI makes the final routine-message decision; disabled or failed turns stay silent |
| `panda.agent.runtime.enabled` | `true` | | Session plans and bounded checks. Disabling hides `runtime_status`, `update_plan`, `schedule_follow_up` and `stop_plan` |
| `panda.agent.runtime.follow_up_min_seconds` | 60 | 30–1800 | Minimum model-chosen delay; any single delay is at most 1800 seconds |
| `panda.agent.runtime.max_follow_ups` | 3 | 0–6 | Automatic follow-up turns per request; each may make multiple model calls, proactive turns cannot refill it, 0 disables task checks |
| `panda.agent.disabled_skills` | `[]` | | Disabled skills, e.g. `[commands, vision]` |

Each turn filters by skills, integrations, player permissions and turn type. The initial tool selection uses the question and conversation context automatically. Use [skill keywords](Skills-and-Prompts.md) to adjust local ranking and `/pandaadmin status <online-player>` to diagnose missing tools.

3.7.0 ships with 135 built-in skills and 426 tools. Startup and reload detect plugins first, load same-name skill overrides, apply `disabled_skills` and check all `requires` entries. Up to 256 skills may remain enabled after filtering. Each local skill file is limited to 16 KiB. Multiple skills can declare the same tool. To disable access through a plugin integration, use the integration settings below.

## Conversation

| Key | Default | Meaning |
|---|---|---|
| `panda.trigger_word` | `panda` | Case-insensitive name at the start of chat. Players may add `@`. Omit spaces and leading `@` from the setting |
| `panda.trigger_aliases` | `[]` | Optional aliases, e.g. `[熊猫, 小潘]`. Up to 12 names of 1–32 letters, numbers, underscores or hyphens |
| `panda.personality` | (Chinese persona) | Persona written into the system prompt |
| `panda.cooldown` | 1000 | Per-player cooldown (ms, 0–3600000). One different follow-up may queue during a turn or cooldown |
| `panda.cancel_chat_message` | `true` | Hide questions. Chat mode and complete memory deletion codes are always hidden |
| `panda.history_rounds` | 5 | Full Q&A rounds kept (0–50). Zero also disables recent tool candidate summaries |
| `panda.max_sessions` | 1000 | Session and working-task capacity; the oldest idle session may be evicted when full |
| `panda.session_ttl_seconds` | 1800 | Idle session expiry; clearing also cancels pending task checks |
| `panda.max_prompt_chars` | 2000 | Max characters per question |
| `panda.context_char_budget` | 16000 | Text budget per step. Tool declarations and images have a separate size estimate. Large images can fall back to observation text. Older history is evicted by round |
| `panda.max_output_tokens` | 1000 | Max output tokens per step |

For example, `panda帮我回家` matches and `pandastore` does not. Players can send `panda chat mode` or `panda 连续对话` and wait for confirmation. For 60 seconds, all regular chat goes to Panda without needing a prefix. Send `exit chat` or `退出对话` to leave early. Expiry, logout and reload restore ordinary chat. See [Talking to Panda](Talking-to-Panda.md).

## Model

```yaml
panda:
  model_selection:
    provider: 'gemini'
    <provider>:
      api_key: ''
      api_url: '...'
      model: '...'
      vision: true
```

See [Model Providers](Model-Providers.md) for 20 presets and the custom endpoint. Keys can also come from `PANDAGPT_<UPPERCASE_PROVIDER_ID>_API_KEY`.

`panda.model_selection.profiles` supports up to 32 named variants. `panda.model_selection.player_choices` enables up to eight player options, empty by default. Preset IDs and profile names work for both defaults and player choices. See [model examples](Model-Providers.md).

## Requests

| Key | Default | Range | Meaning |
|---|---|---|---|
| `panda.requests.workers` | 4 | 1–32 | AI worker threads |
| `panda.requests.queue_size` | 32 | 1–1000 | Queue size; requests are rejected when full |
| `panda.requests.connect_timeout_seconds` | 10 | 1–60 | Connect timeout |
| `panda.requests.timeout_seconds` | 45 | 1–180 | Overall request time including retries |
| `panda.requests.max_response_bytes` | 1048576 | 1 KiB–4 MiB | Response body cap |
| `panda.requests.retries` | 1 | 0–3 | Retries only for 429/502/503/504 and connection failures |

## Game memory and distillation

| Key | Default | Meaning |
|---|---|---|
| `panda.memory.enabled` | `true` | Game evidence and on-demand recall, independent of vision/perception |
| `panda.memory.distillation` | `true` | Independent indexes plus background semantic summaries/relationships; additional model requests |
| `panda.memory.distill_output_tokens` | 4096 | Semantic output budget, 512–8192 tokens, separate from chat |
| `panda.memory.recall_limit` | 6 | At most 1–12 relevant results per retrieval |
| `panda.memory.context_chars` | 1800 | Relevant-memory context budget, 256–4000 characters |

See [Game Memory & Distillation](Game-Memory.md).

## Perception

| Key | Default | Meaning |
|---|---|---|
| `panda.perception.enabled` | `true` | Master switch for perception, goals and place memory |
| `panda.perception.observe_seconds` | 30 | Interval of 32×18 background geometry observation |
| `panda.perception.scene_ttl_seconds` | 60 | Observation lifetime |
| `panda.perception.entity_radius` | 20 | Entity query radius |
| `panda.perception.max_entities` | 16 | Entities kept |
| `panda.perception.max_players` | 128 | Players with memory loaded at once |
| `panda.perception.proactive` | `true` | Perception proactive switch, including immediate alerts; off also prevents runtime checks |
| `panda.perception.suggestion_seconds` | 900 | Gap after routine delivery or model silence. Task checks and reminders are controlled separately |
| `panda.perception.routine_per_half_hour` | 2 | Routine event evaluations per half hour; 0 disables this source only, not scheduled task checks |

### On-demand environment queries

| Key | Default | Meaning |
|---|---|---|
| `panda.environment_awareness.enabled` | `true` | Controls `nearby_entities`, `world_conditions`, [9 field queries](Field-Engineering.md) and [14 environment-dependent player insights](Player-Insights.md) |
| `panda.environment_awareness.radius` | 20 | Maximum nearby entity radius (1–48 blocks) |
| `panda.environment_awareness.max_entities` | 8 | Entity result cap (0–32). Zero hides `nearby_entities` |
| `panda.environment_awareness.max_recipes` | 6 | Recipe cap for `find_recipes` and page size for `craftable_now` (0–16). Zero hides both tools |

## Vision

| Key | Default | Meaning |
|---|---|---|
| `panda.vision.enabled` | `true` | Scene tools and [65 crosshair checks](Sight-Checks.md) require this switch and `pandagpt.vision`. Particle outlines additionally require `pandagpt.vision.debug` |
| `panda.vision.width` / `height` | 160 / 90 | Capture resolution (16–320 / 16–180) |
| `panda.vision.vertical_fov` | 70 | Vertical field of view (30–110) |
| `panda.vision.max_distance` | 96 | Max ray distance (8–128) |
| `panda.vision.rays_per_tick` | 256 | Global rays per tick |
| `panda.vision.cells_per_tick` | 8192 | Global cells per tick |
| `panda.vision.time_budget_ms` | 2 | Soft time budget per tick (0.25–5) |
| `panda.vision.max_concurrent_captures` | 2 | Concurrent captures (1–4) |
| `panda.vision.timeout_ticks` | 200 | Cancel after this many ticks |
| `panda.vision.cooldown_seconds` | 10 | Per-player full-scene capture cooldown. A single crosshair ray is exempt |
| `panda.vision.movement_tolerance` | 0.35 | Allowed movement during capture (blocks) |
| `panda.vision.angle_tolerance` | 3 | Allowed head turn during capture (degrees) |
| `panda.vision.max_debug_particles` | 64 | Debug particle cap |
| `panda.vision.quick_cooldown_seconds` | 2 | Quick lens and local scan share this 1–3600 s cooldown, separate from normal and zoom |
| `panda.vision.zoom` | 3 | Magnification 1.5–5. Narrows the FOV and angle tolerance at the same range |
| `panda.vision.transparent_layers` | 2 | Glass or water layers to sample for color, 0–3. Off for crosshair, text-only, quick or high-load observations |
| `panda.vision.textures.fallback` | `true` | Use map colors when a pack is unavailable. Disable to require pack loading for textured images |
| `panda.vision.save_images` | `true` | Save the latest images to `captures/<UUID>/` |
| `panda.vision.textures.enabled` | `true` | Use real textures; off uses map colours |
| `panda.vision.textures.auto_download` | `true` | Download `vanilla-<version>.zip` from Mojang automatically |
| `panda.vision.textures.packs` | `[assets/vanilla-26.3.zip]` | 1–8 packs; later ones override earlier ones |
| `panda.vision.textures.cache_mib` | 64 | Decoded texture cache (8–256 MiB) |

`focus_object`, `recall_surroundings`, `search_scene`, `inspect_pixel`, `measure_scene` and `compare_scene` also require active perception. Specialized crosshair checks re-read a visible target within eight blocks and return text only. Disabling `vision.save_images` controls local storage only. Scene images can still reach a vision-capable provider.

## Features

| Key | Default | Meaning |
|---|---|---|
| `panda.features.preview_max_blocks` | 2048 | Ghost preview block cap (1–8192) |
| `panda.features.preview_seconds` | 180 | Seconds before a preview disappears (10–1800) |
| `panda.features.guidance_seconds` | 600 | Max particle guidance time (30–3600 seconds) |
| `panda.features.max_reminders` | 10 | Reminders per player (0–50). Zero disables reminders |
| `panda.features.map_url` | `''` | Web-map template with `{world}` `{x}` `{y}` `{z}`; must start with http(s):// |

## Integrations

| Key | Default | Meaning |
|---|---|---|
| `panda.integrations.disabled` | `[]` | [73 integration IDs](Plugin-Integrations.md), covering 51 direct APIs and 22 integrations using specific PlaceholderAPI expansions. Use IDs such as `[bluemap, geyser]` |
| `panda.integrations.placeholder_denylist` | `[ip, address, password, token, email, uuid]` | Case-insensitive substring match against the entire token. Generic lookups reject matching tokens individually. A dedicated tool becomes unavailable if any required field matches |
| `panda.integrations.block_history_days` | 7 | CoreProtect history window of 1–90 days. Requires `pandagpt.blockhistory` |

### Disabling selected integrations

Merge this into the existing `panda` section. Lists replace the old values. Retain previous exclusions and privacy fragments.

```yaml
panda:
  integrations:
    disabled: [marriagemaster, plan]
    placeholder_denylist: [ip, address, password, token, email, uuid, punishment_count]
  agent:
    disabled_skills: [mypet]
```

- `marriagemaster` disables a [direct community integration](Community-Plugins.md). `plan` disables one [integration using PlaceholderAPI](Expansion-Plugins.md). These groups respectively require `pandagpt.community` and `pandagpt.pluginstats`, both OP by default.
- Here `mypet` disables just the skill. Adding `punishment_count` blocks queries requiring that field. The denylist matches token names and cannot filter sensitive text inside returned values.
- Add `placeholders` to `integrations.disabled` to disable generic resolution and all 22 specialized integrations. To hide only the built-in generic skill, use `agent.disabled_skills` instead. Dedicated tools still check their own prerequisites. The generic resolver always rejects the 22 managed expansion prefixes.
- Run `/pandaadmin reload` after edits. Compare `/pandaadmin integrations` with `/pandaadmin integrations Alex` for an online player, then check `/pandaadmin status Alex`. Restart after changing plugin JARs. See [permissions and diagnostics](Permissions-and-Admin.md).

## Commands

Command proposals default to off. Enabling them still requires `pandagpt.actions`, an allowed command and explicit confirmation. Use the button or a prefixed reply such as `panda do it`. Questions about the command leave it pending. See [Command Proposals](Command-Proposals.md).

| Key | Default |
|---|---|
| `panda.command_awareness.enabled` | `true` |
| `panda.command_awareness.allow_execution` | `false` |
| `panda.command_awareness.executor` | `player` (only value) |
| `panda.command_awareness.max_executions` | 3 |
| `panda.command_awareness.confirmation_ttl_seconds` | 60 |
| `panda.command_awareness.allowed_commands` | `[help]` |
| `panda.command_awareness.blocked_commands` | `[op, deop, stop, restart, reload, execute, sudo, panda, pandaadmin]` |

## Logging

| Key | Default | Meaning |
|---|---|---|
| `panda.logging.enabled` | `true` | Log UUID, events and diagnostics including tool outcome, duration and counts |
| `panda.logging.conversations` | `false` | Log raw questions and answers only when enabled |
| `panda.logging.max_bytes` | 1048576 | Size of one log file |
| `panda.logging.files` | 3 | Rotated files kept |

## Proxy

| Key | Default | Meaning |
|---|---|---|
| `panda.proxy.enabled` | `false` | HTTP CONNECT proxy (not SOCKS) |
| `panda.proxy.host` / `port` | `localhost` / 10808 | |
| `panda.proxy.username` / `password` | `''` | Requires the JVM flag `-Djdk.http.auth.tunneling.disabledSchemes=` |

The proxy is used for both model requests and official texture downloads.

<!-- nav:bottom -->
---

<div align="center">

⬅️ [⚡ Command Proposals](Command-Proposals.md) &nbsp;·&nbsp; [📚 Contents](Home.md) &nbsp;·&nbsp; [🌍 Languages](Languages.md) ➡️

</div>
<!-- /nav:bottom -->
