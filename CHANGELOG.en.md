<div align="right">

🌐 [简体中文](CHANGELOG.md) · **English** · 📖 [README](README.en.md)

</div>

# Changelog

Player-facing and server-owner changes, configuration updates and upgrade notes, with the latest changes first.

## 3.7.0 · Inspect, calculate and look up plugin data

- Tools increase from 166 to 426 and skills from 80 to 135. Added 64 player insights, 65 crosshair checks, 47 calculators and 84 plugin tools. The 73 integrations comprise 51 direct adapters and 22 expansion profiles.
- Added `panda tools new` and `panda calc`. The prompt prioritizes relevant authorized skills and retains name-based guide discovery. Reading a nearby target can surface material-specific checks.
- Both `pandagpt.community` and `pandagpt.pluginstats` default to operators. The generic resolver now excludes the 22 managed expansion identifiers. Keep config version 3 and check custom skills and integration switches.

[Offline handbook in Chinese](docs/handbook-3.7.0.zh.html) · [426 tools and parameters](docs/wiki/en/Tool-Reference.md) · [All 73 integrations](docs/wiki/en/Plugin-Integrations.md) · [Upgrade steps](docs/wiki/en/Installation.md)

## 3.6.0 · Plugin coverage and searchable tools

- Added 19 optional integrations for 38 total. Seven cover maps, building and character state, six cover clients, HUDs and voice, and six cover gameplay plugins.
- Added 71 tools for 166 total. This includes 32 integration tools, 22 player tools and 17 field and engineering tools. Built-in skills increased from 53 to 80, with a loaded skill limit of 128.
- Added `panda tools [page] [query]`, `panda plugins` and `/pandaadmin integrations [player]`. Local BM25 retrieval ranks bilingual prompts. Successful reads can surface related declarations. Previous tool IDs are handled separately from prose.
- Disabled or replaced plugin instances invalidate existing bindings. New `pandagpt.maps`, `pandagpt.clientinfo`, `pandagpt.mythicmobs` and `pandagpt.mmoitems` permissions default to OP.
- Retains Java 25, Paper 26.3 and `config_version: 3`. Compiles against `26.3.build.278-stable`. Back up data, keep one plugin JAR, restart and check detection.
- Both versions of the [tool reference](docs/wiki/en/Tool-Reference.md) are checked against exported declarations and examples in CI.

## 3.5.0 · Vision and measurements

- Added `panda vision` and `panda scan`. Local scans show a private hover grid, local hazards and sampled visible entities in 12 languages.
- `look` supports quick, normal and zoom lenses with annotated, clean, spatial or text output. Text-only models skip PNG processing. Four new queries bring the catalog to 95 tools across 53 skills.
- Added support for 26.3 texture objects, bounded glass and water sampling, spaced labels and explicit map-color fallback.
- Filtered hidden entities and rechecked sent chunks on each sampling tick. Added rendering, sampling and scene tests. Custom `skills/vision.md` overrides should be reviewed for the four new tools.

## 3.4.0 · Expedition planning, building and model selection

- Add ten read-only tools covering expedition supplies, durability, food, portal conversion, routes, materials, batch costs, gathering, storage and fuel. Four tool skills and six scenario guides bring the totals to 91 registered tools and 53 skills.
- Add editable `panda examples` suggestions and automatic, short, detailed and coaching styles. Menus work without a model call.
- Add Hunyuan, StepFun, Together AI, Fireworks AI, Cerebras and SambaNova presets and named profiles sharing a provider's credentials.
- Add `/pandaadmin models` and `/pandaadmin model <id>`. Session-level model selection requires both `player_choices` and `pandagpt.models`. Switching clears temporary history and pending actions, keeping independent reminders and game memory.
- Update all 12 translations, bilingual guides and regression tests.

## 3.3.0 · Conversation and tool use

- Accept CJK text next to the trigger, punctuation, aliases, opt-in 60-second chat, an explicit stop and one queued follow-up. New installs use a 1000 ms cooldown. Existing values remain in effect. A legacy `max_steps: 1` now allows two steps.
- Select initial declarations per player. Expand available tools through `find_tools` and `load_skill`. Adding `inspect_target` and `stop_plan` brings the registry to 81 tools plus two discovery functions.
- Check common unsupported claims and live queries when budget permits. Preserve write receipts across provider failures. Retry reminders without resetting the deadline. Keep command proposals through clarifications and recheck their identity and permissions at dispatch.
- Distinguish standing locations from verified crosshair or scene targets. Add common Chinese item names, paged recipe checks and explicit partial results. Zero entity or recipe limits hide their respective queries.
- Bind player evidence on the server, improve paraphrase recall and preserve recent candidates briefly. Keep future checks through small talk. Queue signals separately and distinguish evaluation, silence and delivery.
- Replay DeepSeek tool protocol fields and flag Anthropic tool errors. Report template differences and player tool eligibility in admin status. Use new bundled templates for unchanged 3.2.0 copies while preserving overrides.

## Unreleased · 2026-10-15

- Added a session agent runtime: model-maintained plans and activity interpretations, with bounded rechecks by time or changed state. Added `runtime_status`, `update_plan` and `schedule_follow_up`; total tools: 79.
- AI makes the final routine proactive-message decision; unavailable models stay silent. Evaluations include recent conversation and relevant memories, with independent integration reads filtered by skills and permissions.
- New questions preempt background turns; quiet mode, logout, expiry and changed observations suppress stale delivery. `stay_silent` ends the turn immediately.
- Shared turn deadlines now cover model waits and cancel requests; each step checks text context limits and reports oversized evidence explicitly.
- Added `panda.agent.runtime`: default minimum delay 60 seconds, up to 3 automatic follow-up turns per player request, each potentially making multiple model calls. Working plans do not survive restart; command and deletion authorization remains required.
- Added `prompts/runtime.md`, appended while preserving existing custom system prompt files.

### Documentation

- Added a bilingual [Agent Runtime guide](docs/wiki/en/Agent-Runtime.md) covering phases, one-shot conditions, switches, cost, transient state and troubleshooting, linked from the Wiki home, sidebar and page navigation.
- Updated installation, privacy, performance, development, player examples and FAQs; clarified that three checks budget turns rather than requests/cost, and corrected skill counts, threading and proactive-tool registration guidance.

## Unreleased · 2026-10-14

### Added

- Added 8 ecosystem adapters: Citizens, Shopkeepers, Quests, BentoBox, ItemsAdder, Oraxen, Jobs Reborn and Multiverse-Core 5, with 12 independent read tools and 8 on-demand skills. Totals: 19 integrations, 43 skills and 76 tools.
- New adapters validate native public API signatures before activation; incompatible plugins are skipped with a warning.

- **Game memory**: retrieve experiences, facts and preferences, plans and lessons when the player actually needs the right record.
- **Memory distillation**: four independent pipelines for episodes, facts, plans and lessons, each with its own deduplication rules and capacity budget, reading original evidence directly.
- Persistent server-observed deaths and advancements, with existing places, personal notes and the current crafting goal included in retrieval.
- The `game-memory` skill and four tools: `remember_game_memory`, `recall_game_memory`, `distill_memory` and `forget_game_memory`.
- Bilingual [Game Memory & Distillation documentation](docs/wiki/en/Game-Memory.md). Built-in skills increase to 35 and tools to 64.

### Behavior and reliability

- Isolate evidence by player UUID. Default retrieval covers the current world and global personal memories; other worlds require an explicit wider search.
- New memory writes must quote the current player message exactly. Assistant answers, guesses and unexecuted command proposals cannot become player evidence.
- Return original text, source, time, world, position, pipeline and status. Missing matches return unknown rather than an unrelated recent record.
- Superseded facts, plans and lessons appear only in historical queries. Expired records and completed or cancelled plans are excluded from active retrieval.
- Changed places require verification. Historical records cannot prove current chest contents or that death drops still exist.
- Forgetting removes linked places, notes and older versions of the same topic, preventing later distillation from recreating them. Use `clear_goal` for the current crafting goal.
- New memory mutation tools report success after persistence. Failed loads, corrupt files, unsupported formats and unavailable queues return failures.
- Release memory caches when players leave, including players without an initialized perception state.

### Configuration and capacity

| Configuration | Default | Description |
|---|---|---|
| `panda.memory.enabled` | `true` | Game memory and recall, independent of vision/perception |
| `panda.memory.distillation` | `true` | Distillation switch; disabling it searches raw evidence |
| `panda.memory.recall_limit` | `6` | Maximum results per retrieval, accepting `1–12` |
| `panda.memory.context_chars` | `1800` | Relevant-memory context budget, accepting `256–4000` characters |

- Attach at most three relevant game memories to each question.
- Retain at most 96 evidence records per category and 24 indexed cards per pipeline. Older raw evidence remains searchable while retained.
- Use extractive distillation and keyword retrieval with English words and Chinese bigrams, without extra model requests.

### Upgrade notes

- Replace the plugin JAR and restart the server. The project version remains `3.2.0`; this section records unreleased changes.
- Read legacy v1 memory files and upgrade to v2 on the next successful write. Do not downgrade upgraded data to plugins supporting only v1.
- Existing customized prompts are preserved. Merge the updated memory retrieval rules into customized `prompts/system.md` files.
- Relevant memories are sent to the configured model provider as context or tool results; [Privacy & Security](docs/wiki/en/Privacy-and-Security.md) has been updated.

### Validation

- The feature build and all 145 automated tests passed, including 14 new memory tests.
- Coverage includes restart recovery, player/world isolation, fact updates, plan completion, deletion followed by distillation, retrieval boundaries and corrupt-file protection.
- Plugin JAR generated; conversational behavior has not yet been tested on a live Minecraft server.
