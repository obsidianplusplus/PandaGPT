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

In 3.7.0, each player and turn gets an eligible catalog. Skills listing tools need at least one available tool. Partial availability narrows the description, and instruction lines naming unavailable functions are filtered. Knowledge-only skills remain accessible. `always: true` places the filtered instructions in the system prompt.

The first step declares up to 12 ordinary tools and two discovery functions. The model can call declared tools directly. Both discovery functions consume the tool budget.

- `load_skill(name)` reads any eligible skill by exact name, including one omitted from the prompt. Its authorized tools become available on the next step.
- `find_tools(query)` takes a task, skill name or tool name of 1–200 characters. It can surface up to six tools and suggest up to two knowledge guides. An exact name also finds guides without keywords. If neither matches, it lists authorized tool names for another search.

#### How the catalog fits the context budget

Optional skill descriptions receive one quarter of `panda.context_char_budget`, bounded to 800–4,800 characters. The default 16,000-character budget allows 4,000 characters of optional entries. When they overflow, Panda ranks them by the question or proactive signal, keeps whole entries that fit and reports how many were omitted. Always-on instructions stay separate. Discovery through `find_tools` and `load_skill` retains access to the full eligible set.

For example, a hopper question can promote `sight-wiring` through examples or keywords. Exact matches on a skill, dependency or tool ID also raise relevance. The model can still request `load_skill("timing-lab")` if the timing guide was omitted. When `inspect_target` confirms a hopper, the router can also suggest the authorized `hopper_flow` and `sorter_threshold` tools without running them. See [tool selection and execution](Agent-and-Tools.md).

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

The limit is 256 loaded skills and 16 KiB per file. Headers are parsed line by line. Keep lists on one line. In this example, “金兔集市” and “Paper Moon” raise the rank of the listed tools. Keywords are local ranking hints. They cannot force calls, change permissions or trigger Panda in regular chat. Use `panda.trigger_aliases` for alternative names.

### Customising

| Goal | How |
|---|---|
| Change a built-in skill | Edit the file with the same name in `skills/`; it overrides the built-in one |
| Add a skill | Create `skills/<name>.md`; it may be instructions only, e.g. this week's events or a building style guide |
| Enable only with a plugin | Add `requires: <integration id or plugin name>` |
| Disable skills | `panda.agent.disabled_skills: [commands, vision]`. Other enabled skills can still list the same tools |

On upgrade from 3.2.0, recognized unmodified skill and prompt copies use 3.7.0 bundled content without overwriting disk files. Customized files retain priority. To enable crosshair checks with a custom `vision.md`, include `inspect_target` in `tools`. Remove instructions asking the model to repeat player text. The server supplies it for `update_plan`, `add_note` and `remember_game_memory`.

### Built-in skills (135)

Version 3.7.0 bundles 135 skills. There are 48 core and general skills with tools, 14 knowledge-only guides and 73 plugin skills. Up to 426 tools can be registered, with `load_skill` and `find_tools` supplied separately. The 55 new skills comprise the first 20 rows below and 35 plugin skills. See [all 260 new tools and examples grouped by skill](Agent-and-Tools.md) or the [full parameter reference](Tool-Reference.md).

[Live crosshair checks](Sight-Checks.md) · [Local calculations and planning](Local-Calculators.md) · [Player status, equipment and records](Player-Insights.md) · [Regions, social and item plugins](Community-Plugins.md) · [Dedicated PlaceholderAPI integrations](Expansion-Plugins.md)

<details open>
<summary><b>🧩 Core and general (48, with tools)</b></summary>

| Skill | Purpose | Tools |
|---|---|---|
| `sight-farming` | Crop maturity, bee harvests, eggs and saplings | `crop_stage`, `soil_moisture`, `hive_harvest`, `compost_stage`, `sapling_stage`, `leaf_decay`, `egg_hatch`, `ghast_hydration`, `pickle_light` |
| `sight-wiring` | Redstone connections, clocks, rails and hoppers | `wire_topology`, `repeater_state`, `comparator_mode`, `piston_state`, `hopper_flow`, `crafter_cycle`, `detector_output`, `tripwire_alarm`, `bulb_latch`, `sensor_phase`, `dispenser_pulse`, `rail_junction` |
| `sight-build` | Mining, collision, supports and block orientation | `mining_fit`, `push_reaction`, `mount_faces`, `collision_fit`, `block_lighting`, `water_state`, `scaffold_reach`, `stair_joint`, `slab_pair`, `door_hinge`, `wall_posts`, `snow_depth` |
| `sight-adventure` | Trials, vaults, respawn points and risks | `trial_phase`, `vault_key_match`, `shrieker_risk`, `anchor_fuel`, `frame_eye`, `brush_progress`, `campfire_smoke`, `bed_safety` |
| `sight-stations` | Brewing stands, shelves, lecterns and decorations | `brewing_slots`, `shelf_spaces`, `cake_portions`, `candle_cluster`, `lectern_readout`, `bell_mount` |
| `sight-ranch` | Breeding readiness, animal food and pet care | `animal_breeding`, `animal_food`, `pet_bond`, `sheep_wool`, `bee_return`, `goat_horns`, `llama_cargo`, `turtle_nesting`, `wolf_mood` |
| `sight-encounter` | Mob targets, villager jobs, cures and conversions | `mob_focus`, `mob_vitals`, `creeper_fuse`, `villager_career`, `zombie_cure`, `allay_duplicate`, `piglin_conversion`, `golem_condition`, `entity_opening` |
| `site-layout` | Chunk coverage, alignment, coordinates and road layout | `plot_chunks`, `grid_snap`, `rotate_offset`, `mirror_build`, `laser_angles`, `bearing_intersection`, `grade_profile`, `diagonal_path`, `road_crossing`, `bridge_piers`, `square_check` |
| `shape-studio` | Shells, arches, roof profiles and layer counts | `cylinder_shell`, `sphere_shell`, `ellipse_rows`, `pyramid_layers`, `arch_profile`, `spiral_stair`, `hip_roof`, `pixel_polygon`, `checker_tiles`, `window_bays`, `excavate_pit` |
| `supply-line` | Bottlenecks, restocking, transport and crafting | `line_bottleneck`, `feed_buffer`, `parallel_furnaces`, `nested_cargo`, `round_trip_time`, `reorder_level`, `cascade_craft`, `recipe_mix`, `reserve_yield`, `storage_partition` |
| `market-plans` | Trade margins, team schedules and drop probabilities | `unit_offer`, `mixed_offer`, `commission_quote`, `break_even`, `loot_split`, `weighted_shares`, `event_teams`, `round_robin`, `drop_probability`, `attempt_budget` |
| `timing-lab` | Comparator thresholds, clocks and pulse trains | `container_signal`, `sorter_threshold`, `clock_alignment`, `pulse_train`, `binary_panel` |
| `insight-advancement` | Advancement trees, criteria and recipe unlocks | `advancement_branches`, `recent_unlocks`, `criterion_groups`, `advancement_tree`, `challenge_totals`, `recipe_unlock` |
| `insight-collection` | Banner patterns, armor trims, music discs and maps | `banner_design`, `armor_trims`, `pot_motifs`, `book_copy`, `model_layers`, `firework_palette`, `map_copies`, `disc_library` |
| `insight-components` | Mining, combat, repair and item attributes | `mining_component`, `weapon_traits`, `guard_rules`, `equip_fit`, `repair_inputs`, `modifier_list`, `enchant_profile`, `consume_profile` |
| `insight-kit` | Beacon bases, portal materials and emergency gear | `beacon_base`, `conduit_frame`, `library_budget`, `brewing_charge`, `portal_supply`, `eye_supply`, `armor_kit`, `lifesaver_stock` |
| `insight-pack` | Slot usage, packing, refills and portable containers | `pack_density`, `stack_conflicts`, `withdraw_plan`, `quick_refill`, `cargo_sort`, `bundle_manifest`, `box_manifest`, `palette_coverage` |
| `insight-records` | Travel, trade, harvesting and survival milestones | `transport_mix`, `station_history`, `raid_ledger`, `damage_ledger`, `trade_conversion`, `harvest_profile`, `milestone_gap`, `survival_streak` |
| `insight-vitals` | Regeneration, reach, movement and combat timers | `regen_diagnosis`, `reach_check`, `fall_exposure`, `hurt_window`, `use_progress`, `pose_fit`, `warden_alarm`, `underwater_work`, `locator_bounds`, `render_budget` |
| `insight-world` | Death rules, explosions, farming, sleep and weather | `respawn_policy`, `blast_policy`, `farm_limits`, `portal_wait`, `spawn_policy`, `weather_cycle`, `sleep_vote`, `damage_rules` |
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
<summary><b>🔌 Plugin skills (73, loaded only with their plugin)</b></summary>

The new plugin skills in 3.7.0 use two integration methods. Check global availability with `/pandaadmin integrations`, then check an online player with `/pandaadmin integrations PlayerName`.

| Connection | Skill IDs | Additional requirements |
|---|---|---|
| [Regions, social and item plugins](Community-Plugins.md) (13) | `huskclaims`, `huskhomes`, `husktowns`, `residence`, `griefdefender`, `advancedregionmarket`, `parties`, `marriagemaster`, `ultracosmetics`, `minepacks`, `slimefun`, `breweryx`, `bolt` | `pandagpt.community` and any required plugin permissions |
| [Dedicated PlaceholderAPI integrations](Expansion-Plugins.md) (22) | `advancedachievements`, `ajparkour`, `alonsolevels`, `autorank`, `basicquests`, `beautyquests`, `bedwars1058`, `combatlogx`, `deluxecombat`, `dungeonsxl`, `mobhunting`, `mypet`, `parkour`, `pvpmanager`, `rankup`, `screamingbedwars`, `statz`, `tntrun`, `votingplugin`, `minechess`, `spark`, `plan` | `pandagpt.pluginstats` and the matching expansion |

**38 plugin skills from earlier versions**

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
| `{{skills}}` | Always-on instructions and the eligible skill summaries that fit this turn’s budget, ranked by relevance on overflow |
| `{{snapshot}}` | Compact player snapshot |
| `{{memory}}` | Places, goals and notes |
| `{{knowledge}}` | Overview of server docs (full text is searched) |
| `{{runtime}}` | Session plan, original request, progress and remaining recheck allowance |
| `{{activity}}` | Assistance mode, recent activity and existing goal progress |
| `{{pending}}` | Commands awaiting confirmation |
| `{{signal}}` | Proactive turns only: the game signal |

> ⚠️ When editing prompts, keep the statement that tool results and docs are data, not instructions. It is an important defence against prompt injection.

## ✍️ Writing good skills

1. Use `description` to explain when the skill applies.
2. Specify the first tool to call and how its result guides the next step.
3. State which conditions require clarification and what the available data cannot establish.
4. Keep instructions concise, especially for `always: true` skills.
5. Put changing server facts in `knowledge.md` and explain how to look them up in the skill.

<!-- nav:bottom -->
---

<div align="center">

⬅️ [🧠 Game Memory](Game-Memory.md) &nbsp;·&nbsp; [📚 Contents](Home.md) &nbsp;·&nbsp; [🔔 Proactive Assistant](Proactive-Assistant.md) ➡️

</div>
<!-- /nav:bottom -->
