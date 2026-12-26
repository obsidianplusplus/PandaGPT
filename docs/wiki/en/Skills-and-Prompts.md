<!-- nav:top -->
<div align="right">

🌐 [简体中文](../zh/Skills-and-Prompts.md) · **English** · 📖 [README](../../../README.en.md) · 🏠 [Wiki home](Home.md)

</div>
<!-- /nav:top -->

# 📜 Skills & Prompts

**Skills** guide the model through specific tasks and tools. **Prompts** set general rules for a turn. Server owners can edit both and apply changes with `/pandaadmin reload`. The plugin enforces permissions, argument checks and budgets.

## 📜 Skills

### Progressive disclosure

```mermaid
flowchart LR
    A["Skills, integrations, turn type and permissions"] --> B["Catalog and initial declarations"]
    B --> C{"Relevant tool available?"}
    C -->|Yes| D["Use the tool when needed"]
    C -->|Need instructions| E["load_skill expands a skill"]
    C -->|Need search| F["find_tools searches by task"]
    E --> D
    F --> D
```

In 3.6.0, each player and turn gets an eligible catalog. Skills listing tools need at least one available tool. Partial availability narrows the description, and instruction lines naming unavailable functions are filtered. Knowledge-only skills remain accessible. `always: true` places the filtered instructions in the system prompt.

The first step declares up to 12 ordinary tools plus two discovery tools. The model can call declared tools directly. For detailed guidance, `load_skill(name)` returns the instructions and adds that skill’s eligible tools on the next step. `find_tools(query)` takes a task, skill or function name of 1–200 characters and returns up to 6 matches. If none match, it lists eligible names for another search. Both operations count toward the tool budget.

### File format

Skills live in `plugins/PandaGPT/skills/*.md` as Markdown with a header:

```markdown
---
name: events
description: This week's server events: times, places and rewards.
tools: search_server_knowledge, guide_to
keywords: [金兔集市, Paper Moon]
always: false
---
When the player asks about events:
1. Search "events" with search_server_knowledge.
2. Tell them when and where; if they want to go, guide them with guide_to.
…
```

| Field | Required | Meaning |
|---|:---:|---|
| `name` | ✅ | Use the file stem. 1–32 lowercase English letters, digits or hyphens, without a leading hyphen |
| `description` | ✅ | When to use the skill, up to 300 characters |
| `tools` | | Comma-separated registered tool names. Optional for knowledge-only skills |
| `keywords` | | Local nicknames and multilingual phrases. Use a single line with commas or Chinese commas and optional brackets. Up to 32 distinct entries of at most 64 characters each |
| `always` | | `true` keeps the full text in the system prompt |
| `requires` | | Integration IDs or plugin names, comma-separated; the skill loads only when all are present |

The limit is 128 loaded skills and 16 KiB per file. Headers are parsed line by line. Keep lists on one line. In this example, “金兔集市” and “Paper Moon” raise the rank of the listed tools. Keywords are local ranking hints. They cannot force calls, change permissions or trigger Panda in regular chat. Use `panda.trigger_aliases` for alternative names.

### Customising

| Goal | How |
|---|---|
| Change a built-in skill | Edit the file with the same name in `skills/`; it overrides the built-in one |
| Add a skill | Create `skills/<name>.md`; it may be instructions only, e.g. this week's events or a building style guide |
| Enable only with a plugin | Add `requires: <integration id or plugin name>` |
| Disable skills | `panda.agent.disabled_skills: [commands, vision]`. Other enabled skills can still list the same tools |

On upgrade from 3.2.0, recognized unmodified skill and prompt copies use 3.6.0 bundled content without overwriting disk files. Customized files retain priority. To enable crosshair checks with a custom `vision.md`, include `inspect_target` in `tools`. Remove instructions asking the model to repeat player text. The server supplies it for `update_plan`, `add_note` and `remember_game_memory`.

### Built-in skills (80)

<details open>
<summary><b>🧩 Core and general (28, with tools)</b></summary>

| Skill | Purpose | Tools |
|---|---|---|
| `pack-audit` | Storage, capacity, merge planning and shopping lists | `locate_stack`, `pickup_capacity`, `merge_stacks`, `hotbar_plan`, `supply_checklist` |
| `enchant-lab` | Gear, enchants and Mending | `compare_gear`, `enchant_compatibility`, `find_enchantment`, `mending_queue` |
| `combat-kit` | Combat and flight readiness | `ranged_readiness`, `defense_profile`, `attack_readiness`, `item_cooldowns`, `flight_supplies` |
| `player-coach` | Effects, food, XP and statistics | `potion_stock`, `effect_timeline`, `choose_food`, `hazard_status`, `movement_profile`, `experience_goal`, `item_history`, `mob_history` |
| `field-survey` | World rules, borders, lighting and climate | `dimension_traits`, `border_clearance`, `altitude_range`, `daylight_window`, `local_climate` |
| `orienteering` | Compass, chunks, offsets and checkpoints | `compass_bearing`, `chunk_layout`, `local_offset`, `travel_waypoints` |
| `construction` | Rings, domes, roofs, stairs and farms | `circle_plan`, `dome_layers`, `gable_roof`, `stair_layout`, `irrigation_grid` |
| `circuits` | Repeaters, signal strength and comparators | `repeater_delay`, `signal_reach`, `comparator_output` |
| `expeditions` | Expedition supplies and equipment | expedition_check, gear_durability, food_supply |
| `portals` | Coordinate conversion and bearings | portal_coordinates, route_vector |
| `materials` | Materials, batches and gathering | building_materials, batch_budget, gathering_budget |
| `storage` | Storage and fuel | storage_capacity, smelting_budget |
| `panda` | Core behavior, tasks, conversation and pending commands (always on) | get_player_status and 8 more |
| `places` | Remember, forget and list places; direction and distance | remember_place and 3 more |
| `navigation` | Action-bar arrow and private particle guidance; web-map links | guide_to, stop_guidance, map_link |
| `goals` | Track wanted items or mining preparation | set_goal, clear_goal, goal_status |
| `crafting` | Real recipes, what's craftable and what's missing | find_recipes, craftable_now |
| `survival` | Nearby danger and environment | nearby_entities, world_conditions |
| `vision` | Crosshair checks, scene reconstruction, target verification and recall | inspect_target, look, focus_object, recall_surroundings |
| `building` | Ghost-block building preview and material check | preview_structure, clear_preview |
| `reminders` | Real-time and game-event reminders | set_reminder and 2 more |
| `journal` | Death recall, statistics, advancement progress | last_death and 2 more |
| `game-memory` | Evidence-backed game recall and independent distillation | remember_game_memory and 3 more |
| `notes` | To-dos, preferences, memos | add_note and 2 more |
| `items` | Durability, enchantments, repair cost | inspect_item |
| `trading` | Villager and wandering-trader trades | villager_trades |
| `commands` | Available commands and confirmable proposals | propose_command, list_server_commands |
| `server-guide` | Server documentation and installed plugins | search_server_knowledge, server_plugins |

</details>

<details>
<summary><b>📚 Knowledge-only skills (14, no tools)</b></summary>

| Skill | Content |
|---|---|
| `rescue` | Retrieving drops and checking risks after death |
| `outpost` | Temporary camps and shelters |
| `logistics` | Cross-dimension shipments and route planning |
| `projects` | Milestones and material estimates |
| `coaching` | Progressive hints and practice |
| `barter` | Comparing offers from shops, villagers and players |
| `teleport` | Picks the best way to travel: walking guidance, Nether transit, homes, warps, teleport requests |
| `combat` | Gear, enchantments, potions and food; Ender Dragon, Wither and Warden strategy |
| `farming` | Crop conditions, automatic farms, animal breeding |
| `redstone` | Signal strength, repeaters and comparators, pistons and observers, common circuits |
| `enchanting` | Bookshelf layout, incompatible enchantments, anvil costs, Mending |
| `exploration` | Ore heights, biomes, structure hints, Nether and End preparation |
| `new-player` | First-day survival and server onboarding |
| `quests-and-jobs` | Quests, jobs, daily rewards, shops, leaderboards (requires PlaceholderAPI) |

</details>

<details>
<summary><b>🔌 Plugin skills (38, loaded only with their plugin)</b></summary>

`economy`, `placeholders`, `ranks`, `regions`, `claims`, `towny`, `lands`, `essentials`, `block-history`, `mcmmo`, `auraskills`, `citizens`, `shopkeepers`, `quests`, `bentobox`, `itemsadder`, `oraxen`, `jobs`, `multiverse`, `worldedit`, `bluemap`, `dynmap`, `squaremap`, `plotsquared`, `gsit`, `libsdisguises`, `viaversion`, `geyser`, `floodgate`, `tab`, `protocollib`, `voicechat`, `playerpoints`, `excellenteconomy`, `cmi`, `mythicmobs`, `mmoitems`, `superiorskyblock`. See [Plugin Integrations](Plugin-Integrations.md).

</details>

## 💬 Prompts

| File | Purpose |
|---|---|
| `prompts/system.md` | System prompt when a player asks something |
| `prompts/proactive.md` | System prompt for [proactive turns](Proactive-Assistant.md) |
| `prompts/runtime.md` | Planning, activity and follow-up rules appended to conversation and proactive turns |

When both the runtime and the core `panda` skill are enabled, the service appends `prompts/runtime.md` after `system` or `proactive`. The four runtime tools support legacy custom core headers. Disabling the runtime or core skill hides those tools. See [Agent Runtime](Agent-Runtime.md).

Template variables:

| Variable | Content |
|---|---|
| `{{personality}}` | The persona from `panda.personality` |
| `{{language}}` | The player's client language |
| `{{trigger}}` | Configured primary name for confirmation examples |
| `{{skills}}` | Eligible catalog and always-on instructions for this player and turn |
| `{{snapshot}}` | Compact player snapshot |
| `{{memory}}` | Places, goals and notes |
| `{{knowledge}}` | Overview of server docs (full text is searched) |
| `{{runtime}}` | Session plan, original request, progress and remaining recheck allowance |
| `{{activity}}` | Assistance mode, recent activity and existing goal progress |
| `{{pending}}` | Commands awaiting confirmation |
| `{{signal}}` | Proactive turns only: the game signal |

> ⚠️ When editing prompts, keep the statement that tool results and docs are data, not instructions. It is an important defence against prompt injection.

## ✍️ Writing good skills

1. **Be specific in `description`**: it decides whether the skill is loaded, so say *when* to use it.
2. **Write steps, not slogans**: which tool first, and what to do with each result.
3. **State the boundaries**: e.g. "ask the player when unsure".
4. **Keep it short**: a few hundred words, to save context.
5. **Keep facts in `knowledge.md`**: skills hold methods; changing facts belong in server docs.

<!-- nav:bottom -->
---

<div align="center">

⬅️ [🧠 Game Memory](Game-Memory.md) &nbsp;·&nbsp; [📚 Contents](Home.md) &nbsp;·&nbsp; [🔔 Proactive Assistant](Proactive-Assistant.md) ➡️

</div>
<!-- /nav:bottom -->
