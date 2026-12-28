<!-- nav:top -->
<div align="right">

🌐 [简体中文](../zh/Agent-and-Tools.md) · **English** · 📖 [README](../../../README.en.md) · 🏠 [Wiki home](Home.md)

</div>
<!-- /nav:top -->

# 🧠 Agent & Tools

PandaGPT uses a **multi-step tool-calling loop**. Each question starts a turn. The model can verify facts, use the results to choose other tools and combine the findings. It can answer general questions directly.

## Life of a turn

```mermaid
sequenceDiagram
    autonumber
    participant P as 🎮 Player
    participant M as 🧵 Server main thread
    participant W as ⚙️ AI worker
    participant L as 🤖 Model
    P->>M: panda how do I use that furnace on the left?
    M->>M: Compact snapshot (health, position, facing, held item) + places & goals
    M->>W: System prompt + skill catalog + available tools
    W->>L: Step 1 with a relevant subset of tool declarations
    L-->>W: load_skill("vision"), look()
    W->>M: Run tools on the main thread
    M-->>W: Object IDs + reconstructed image
    W->>L: Step 2 (with results and image)
    L-->>W: focus_object(capture_id, id=3)
    W->>M: Verify the capture and ID, highlight if permitted
    W->>L: Step 3
    L-->>W: Final answer
    W->>M: Back to the main thread
    M->>P: 💬 Answer + confirm buttons (if any)
```

### Key design points

| Design | Detail |
|---|---|
| 🧵 **Bukkit access stays on the main thread** | World, inventory and entity access happens on the server thread; model requests, file I/O and asynchronous tools use background workers |
| ⏳ **Multi-tick tools** | e.g. `look` casts rays over several ticks and the turn waits for it |
| 🔀 **Controlled parallel calls** | Up to 3 independent reads overlap (configurable from 1–8), with results in call order; writes, deletions and unmarked tools run serially |
| 💰 **Budgets** | Step/tool limits force an answer from available evidence; the shared deadline interrupts model waits without another request; text context is checked at each step |
| 🔁 **Safe retries** | Network retries only re-fetch the model reply and never re-run tools |
| 🧹 **Stale results** | Logout, clearing the session and reload invalidate old replies. If a later model request fails in the same session, server receipts can report actions already committed |
| 🛡️ **Data is not instructions** | Tool results, server docs and snapshots are explicitly declared as data in the prompt to resist injection |

### How tools are selected

In 3.7.0, enabled skills, active integrations, turn type and player permissions determine the available catalog. Step one declares up to 12 eligible tools plus `load_skill` and `find_tools`. Small sets are sent in full. Ranking uses the current request, multilingual cues, custom skill keywords, the previous question for short follow-ups, recent successful tools and the current task. Pending-command responses and proactive silence are included whenever available.

“Take me home and check my balance” can surface navigation and economy together. Reading a skill or searching by task adds more declarations on the next step. Ranking only controls visibility. The server checks permissions and arguments at execution. Search cannot unlock restricted tools.

Optional skill descriptions receive one quarter of `panda.context_char_budget`, bounded to 800–4,800 characters. The default 16,000-character budget allows 4,000 characters of optional entries. When they overflow, Panda ranks them by the question or proactive signal, keeps whole entries that fit and reports how many were omitted. Always-on instructions stay separate. Discovery through `find_tools` and `load_skill` retains access to the full eligible set.

The turn tracks successes, errors and committed changes. For some common missing live checks or claims without receipts, the agent can ask the model to verify or correct its answer within the remaining budget. This check covers a limited set of phrases.

### Budget settings

```yaml
panda:
  agent:
    max_steps: 8                # 2–16, last step reserved for an answer. Legacy 1 runs as 2
    max_tool_calls: 16          # tool calls per turn
    max_parallel_reads: 3       # independent read concurrency (1–8)
    turn_timeout_seconds: 120   # total time per turn
    max_tool_result_chars: 6000 # result budget; full evidence and deletion previews are never truncated
```

## Agent runtime

Multi-step tasks can retain session-local working state: the original player request, objective, 1–8 steps, progress, an AI interpretation of current activity and a remaining recheck allowance. The model decides whether a plan is useful, how to adapt it, what to verify next and whether to speak. The runtime enforces permissions, timing, cancellation and budgets. An activity interpretation is not evidence; a completed plan step does not execute a game action.

The model may schedule a delayed check (`timer`) or wait for changed observations (`state_change`). Detection covers the compact snapshot, 16-block sectors, world, inventory item types and counts, and goal progress. Tools still need to verify the details. The default delay is at least 60 seconds, with up to 3 automatic follow-up turns per plan. Each can involve multiple model requests.

A new question can interrupt a running background turn. Ordinary follow-up questions preserve pending checks. Players can request `stop_plan` to cancel just the check or end the temporary plan as well. Quiet mode, disconnect, session clearing, reload and expiry can cancel checks.

`prompts/runtime.md` is appended while existing custom system prompts remain intact. Proactive turns may use independent reads from enabled skills, update an existing plan and schedule bounded checks. They cannot create new objectives, execute commands or mutate persistent memory. `stay_silent` ends a turn immediately.

See [Agent Runtime](Agent-Runtime.md) for phases, full configuration, cost, examples and troubleshooting.

### How shortlisting works

- A local BM25 index matches IDs, bilingual examples and aliases. Text is Unicode-normalized and case-folded. Adjacent Chinese character pairs support partial matches. Routing also incorporates skill keywords, tool descriptions, recent questions and the active goal. Retrieval does not contact an embedding provider.
- Short follow-ups reuse the previous question. Recent IDs such as `update_plan` stay intact to avoid matching unrelated planning tools. Recheck live state when earlier results may be stale.
- A successful inventory lookup can surface capacity, stack merging and supply checks. A selection read can surface material estimation. These links add at most six authorized declarations per turn. Scene tools have their own expansion. Surfacing a declaration never executes it.
- After `inspect_target` hits a block, the server uses the material of the first hit to suggest follow-up tools. A hopper can surface `hopper_flow` and `sorter_threshold`, while a brewing stand can surface `brewing_slots` and `brewing_charge`. These suggestions share the turn’s remaining allowance for related declarations. Each still needs authorization and a separate call. Keep the same target in sight for a second check.
- `panda tools` searches examples within the caller’s eligible set. Exact plugin names and integration IDs narrow results to that integration. Browsing uses no model calls. Click to fill an editable chat message, then send it separately.

## 🛠️ Tool catalog

Version 3.7.0 includes 135 built-in skills. The tables list 426 registrable tools and two discovery functions. Ordinary tools need an enabled skill listing them under `tools`. Integration tools also need an active adapter and permissions. Four runtime tools follow `panda.agent.runtime.enabled` and the core `panda` skill, including older custom core skills that omit them. Follow-ups also require proactive assistance.

[426 tools and parameters](Tool-Reference.md) · [Skills and prompts](Skills-and-Prompts.md) · [Plugin integrations](Plugin-Integrations.md) · [Vision and perception](Vision-and-Perception.md)

### New in 3.7.0

The **55 new skills add 260 tools**. Twenty general skills contribute 176 tools and 35 plugin skills contribute 84 read-only tools. Each example uses the first tool in its row. Follow the topic links for setup, limits and troubleshooting.

#### [Live crosshair checks](Sight-Checks.md) (65)

Aim at a block or entity within eight blocks. Every call checks the current target, so moving the crosshair can change the result. Enable vision and grant `pandagpt.vision`.

| Skill | Tools | Example |
|---|---|---|
| `sight-farming` | `crop_stage`, `soil_moisture`, `hive_harvest`, `compost_stage`, `sapling_stage`, `leaf_decay`, `egg_hatch`, `ghast_hydration`, `pickle_light` | Is the crop I am aiming at fully grown? |
| `sight-wiring` | `wire_topology`, `repeater_state`, `comparator_mode`, `piston_state`, `hopper_flow`, `crafter_cycle`, `detector_output`, `tripwire_alarm`, `bulb_latch`, `sensor_phase`, `dispenser_pulse`, `rail_junction` | Which ways does this dust connect and is it powered? |
| `sight-build` | `mining_fit`, `push_reaction`, `mount_faces`, `collision_fit`, `block_lighting`, `water_state`, `scaffold_reach`, `stair_joint`, `slab_pair`, `door_hinge`, `wall_posts`, `snow_depth` | Is my current tool a good match for this block? |
| `sight-adventure` | `trial_phase`, `vault_key_match`, `shrieker_risk`, `anchor_fuel`, `frame_eye`, `brush_progress`, `campfire_smoke`, `bed_safety` | What phase and omen state is this trial spawner in? |
| `sight-stations` | `brewing_slots`, `shelf_spaces`, `cake_portions`, `candle_cluster`, `lectern_readout`, `bell_mount` | Which brewing stand bottle positions are still free? |
| `sight-ranch` | `animal_breeding`, `animal_food`, `pet_bond`, `sheep_wool`, `bee_return`, `goat_horns`, `llama_cargo`, `turtle_nesting`, `wolf_mood` | Is this animal ready to breed and is it still growing? |
| `sight-encounter` | `mob_focus`, `mob_vitals`, `creeper_fuse`, `villager_career`, `zombie_cure`, `allay_duplicate`, `piglin_conversion`, `golem_condition`, `entity_opening` | Is this mob currently targeting me? |

#### [Local calculations and planning](Local-Calculators.md) (47)

Calculations use supplied numbers. Open `panda calc` for templates. Try `panda calc plot_chunks -17 -2 17 35` locally to get 4 × 4 chunks without reading the world.

| Skill | Tools | Example |
|---|---|---|
| `site-layout` | `plot_chunks`, `grid_snap`, `rotate_offset`, `mirror_build`, `laser_angles`, `bearing_intersection`, `grade_profile`, `diagonal_path`, `road_crossing`, `bridge_piers`, `square_check` | How many chunks cover the rectangle from -17 -2 to 17 35? |
| `shape-studio` | `cylinder_shell`, `sphere_shell`, `ellipse_rows`, `pyramid_layers`, `arch_profile`, `spiral_stair`, `hip_roof`, `pixel_polygon`, `checker_tiles`, `window_bays`, `excavate_pit` | Price an 8 radius 12 tall cylinder with thickness 2 and two closed ends |
| `supply-line` | `line_bottleneck`, `feed_buffer`, `parallel_furnaces`, `nested_cargo`, `round_trip_time`, `reorder_level`, `cascade_craft`, `recipe_mix`, `reserve_yield`, `storage_partition` | Locate the bottleneck at 240 input, four machines at 45 and 150 output per minute |
| `market-plans` | `unit_offer`, `mixed_offer`, `commission_quote`, `break_even`, `loot_split`, `weighted_shares`, `event_teams`, `round_robin`, `drop_probability`, `attempt_budget` | Buy 90 items using either 16 for 30 or 64 for 105, which pure deal is cheaper? |
| `timing-lab` | `container_signal`, `sorter_threshold`, `clock_alignment`, `pulse_train`, `binary_panel` | Comparator output for 648 identical items at stack size 64 in 27 slots |

#### [Player status, equipment and records](Player-Insights.md) (64)

Paper supplies the caller’s current state, inventory, progress and world rules. Packing, withdrawal and restocking suggestions leave items in place.

| Skill | Tools | Example |
|---|---|---|
| `insight-advancement` | `advancement_branches`, `recent_unlocks`, `criterion_groups`, `advancement_tree`, `challenge_totals`, `recipe_unlock` | Compare completion across my advancement trees |
| `insight-collection` | `banner_design`, `armor_trims`, `pot_motifs`, `book_copy`, `model_layers`, `firework_palette`, `map_copies`, `disc_library` | List banner pattern layers in order |
| `insight-components` | `mining_component`, `weapon_traits`, `guard_rules`, `equip_fit`, `repair_inputs`, `modifier_list`, `enchant_profile`, `consume_profile` | Inspect my mining tool speed, drop rules and durability cost per block |
| `insight-kit` | `beacon_base`, `conduit_frame`, `library_budget`, `brewing_charge`, `portal_supply`, `eye_supply`, `armor_kit`, `lifesaver_stock` | Can I build a four-tier beacon base from my stock? |
| `insight-pack` | `pack_density`, `stack_conflicts`, `withdraw_plan`, `quick_refill`, `cargo_sort`, `bundle_manifest`, `box_manifest`, `palette_coverage` | Which materials occupy most of my storage slots? |
| `insight-records` | `transport_mix`, `station_history`, `raid_ledger`, `damage_ledger`, `trade_conversion`, `harvest_profile`, `milestone_gap`, `survival_streak` | Rank my vehicles and gliding by lifetime distance |
| `insight-vitals` | `regen_diagnosis`, `reach_check`, `fall_exposure`, `hurt_window`, `use_progress`, `pose_fit`, `warden_alarm`, `underwater_work`, `locator_bounds`, `render_budget` | Why has my natural regeneration stopped? |
| `insight-world` | `respawn_policy`, `blast_policy`, `farm_limits`, `portal_wait`, `spawn_policy`, `weather_cycle`, `sleep_vote`, `damage_rules` | Check keep inventory, respawn and pearl rules on death |

#### [Regions, social and item plugins](Community-Plugins.md) (31)

Thirteen optional adapters query installed plugins directly. Players need `pandagpt.community` and any applicable permissions of the target plugin.

| Skill | Tools | Example |
|---|---|---|
| `huskclaims` | `huskclaims_here`, `huskclaims_blocks` | Is this a HuskClaims child claim and do I own it? |
| `huskhomes` | `huskhomes_limits`, `huskhomes_warmup` | How many HuskHomes homes can I set, free or public? |
| `husktowns` | `husktowns_plot`, `husktowns_membership`, `husktowns_modes` | Which HuskTowns plot is here and am I a plot manager? |
| `residence` | `residence_here`, `residence_size`, `residence_market` | Which Residence am I in and do I own it? |
| `griefdefender` | `griefdefender_here`, `griefdefender_budget` | Is this a wilderness or subdivision in GriefDefender? |
| `advancedregionmarket` | `arm_offer`, `arm_limits` | What is the AdvancedRegionMarket offer and price per period here? |
| `parties` | `parties_roster`, `parties_level` | Is my Parties team full and how many members does it have? |
| `marriagemaster` | `marriage_status`, `marriage_privacy` | What is my in-game MarriageMaster marriage status? |
| `ultracosmetics` | `cosmetics_slots`, `cosmetics_gadgets`, `cosmetics_treasure` | Which UltraCosmetics categories do I currently have equipped? |
| `minepacks` | `minepacks_access`, `minepacks_space` | What is the Minepacks access mode in this world? |
| `slimefun` | `slimefun_identity`, `slimefun_research`, `slimefun_enchanting` | What are the Slimefun ID and recipe type of my held item? |
| `breweryx` | `breweryx_seal`, `breweryx_distill`, `breweryx_effect` | Is my held bottle a sealed BreweryX brew? |
| `bolt` | `bolt_floor`, `bolt_mount` | Is the block under my feet protectable or already locked by Bolt? |

#### [Dedicated PlaceholderAPI integrations](Expansion-Plugins.md) (53)

These 22 integrations read predefined fields. Enable the target plugin, PlaceholderAPI and the matching expansion. Players need `pandagpt.pluginstats`.

| Skill | Tools | Example |
|---|---|---|
| `advancedachievements` | `aach_collection`, `aach_workshop`, `aach_travel` | How many AdvancedAchievements do I still need? |
| `ajparkour` | `ajpk_record`, `ajpk_traffic` | How far am I from a new ajParkour personal best? |
| `alonsolevels` | `alonso_profile`, `alonso_progress` | Show my AlonsoLevels level and experience |
| `autorank` | `autorank_paths` | Show my active, eligible and completed Autorank paths |
| `basicquests` | `bquests_queue`, `bquests_first` | How many BasicQuests are in my queue and how many have I finished? |
| `beautyquests` | `beauty_coverage`, `beauty_replays` | What fraction of BeautyQuests have I completed, and how many are active? |
| `bedwars1058` | `bw1058_winrate`, `bw1058_final_ratio`, `bw1058_objectives`, `bw1058_occupancy` | What is my BedWars1058 win percentage across games played? |
| `combatlogx` | `combatlogx_tag`, `combatlogx_penalties` | How long does my CombatLogX combat tag have left? |
| `deluxecombat` | `deluxe_rating`, `deluxe_kdr`, `deluxe_streak` | Show my DeluxeCombat rating and rank |
| `dungeonsxl` | `dxl_party`, `dxl_instances` | How many players are in my DungeonsXL group, game and floor? |
| `mobhunting` | `hunting_profile`, `hunting_budget` | What are my MobHunting kills and last published rank? |
| `mypet` | `mypet_growth`, `mypet_health` | Check my active MyPet species, level and XP |
| `parkour` | `parkour_catalog`, `parkour_checkpoint`, `parkour_budget` | How many Parkour courses have I yet to finish? |
| `pvpmanager` | `pvp_tag`, `pvp_switch`, `pvp_protection` | How long until my PvPManager combat tag expires? |
| `rankup` | `rankup_funding`, `rankup_prestige` | How much money do I still need for my next Rankup rank? |
| `screamingbedwars` | `sbw_lobby`, `sbw_record`, `sbw_objectives` | How many nominal slots are free across ScreamingBedWars arenas? |
| `statz` | `statz_build`, `statz_production`, `statz_combat` | Compare my placed and broken block counts in Statz |
| `tntrun` | `tntrun_results`, `tntrun_modes`, `tntrun_jumps` | Check my TNTRun wins, losses and game win rate |
| `votingplugin` | `vote_history`, `vote_streak`, `vote_points_budget` | Compare my VotingPlugin current and prior month totals with lifetime votes |
| `minechess` | `minechess_score` | Compute my MineChess score percentage with half a point per draw |
| `spark` | `spark_tps_trend`, `spark_tick_trend` | Compare spark TPS over 5 seconds, a minute and 15 minutes |
| `plan` | `plan_activity`, `plan_ping`, `plan_sessions` | What percentage of my Plan active plus AFK time was active? |

### New in 3.6.0

[Player tools](Player-Workbench.md) · [Field and engineering](Field-Engineering.md) · [Maps and selections](Atlas-Plugins.md) · [Clients and voice](Network-Plugins.md) · [Economy and RPG](Gameplay-Plugins.md) · [All integrations](Plugin-Integrations.md)

| Skill | Tools | Example |
|---|---|---|
| `pack-audit` | `locate_stack`, `pickup_capacity`, `merge_stacks`, `hotbar_plan`, `supply_checklist` | Find torch stacks by slot in my inventory |
| `enchant-lab` | `compare_gear`, `enchant_compatibility`, `find_enchantment`, `mending_queue` | Compare the gear in the first two slots |
| `combat-kit` | `ranged_readiness`, `defense_profile`, `attack_readiness`, `item_cooldowns`, `flight_supplies` | Check my bow, crossbow and ammunition |
| `player-coach` | `potion_stock`, `effect_timeline`, `choose_food`, `hazard_status`, `movement_profile`, `experience_goal`, `item_history`, `mob_history` | List the potions I carry and their effects |
| `field-survey` | `dimension_traits`, `border_clearance`, `altitude_range`, `daylight_window`, `local_climate` | How do beds and respawn anchors work in this dimension? |
| `orienteering` | `compass_bearing`, `chunk_layout`, `local_offset`, `travel_waypoints` | Which way should I turn toward my compass target? |
| `construction` | `circle_plan`, `dome_layers`, `gable_roof`, `stair_layout`, `irrigation_grid` | Give row spans for a radius 12 ring |
| `circuits` | `repeater_delay`, `signal_reach`, `comparator_output` | Set repeaters for 17 redstone ticks of delay |
| `worldedit` | `worldedit_selection`, `worldedit_materials` | How big is my WorldEdit selection and what is my edit limit? |
| `bluemap` | `bluemap_world`, `bluemap_visibility` | Which BlueMap maps cover this world? |
| `dynmap` | `dynmap_privacy` | What are my Dynmap privacy settings? |
| `squaremap` | `squaremap_status` | Is this world on squaremap and am I hidden? |
| `plotsquared` | `plotsquared_here`, `plotsquared_limit` | Which PlotSquared plot am I on and am I a member? |
| `gsit` | `gsit_pose` | Am I sitting, posing or crawling through GSit? |
| `libsdisguises` | `disguise_status` | Check my current LibsDisguises disguise and self view |
| `viaversion` | `via_client`, `via_versions` | Which client version does ViaVersion see for me? |
| `geyser` | `geyser_session`, `geyser_versions` | Am I connected through Geyser Bedrock? |
| `floodgate` | `floodgate_controls`, `floodgate_link` | What input method does Floodgate detect? |
| `tab` | `tab_visibility`, `tab_group` | Check my TAB interface visibility |
| `protocollib` | `protocol_diagnostics` | Compare my client and server protocol with ProtocolLib |
| `voicechat` | `voicechat_access` | Check my Simple Voice Chat permissions |
| `playerpoints` | `playerpoints_balance`, `playerpoints_budget` | What is my PlayerPoints balance? |
| `excellenteconomy` | `excellent_currencies`, `excellent_balance`, `excellent_exchange_quote` | List configured ExcellentEconomy currencies |
| `cmi` | `cmi_homes`, `cmi_status` | Which CMI homes do I have? |
| `mythicmobs` | `mythicmobs_nearby` | Which MythicMobs are visible nearby and what levels are they? |
| `mmoitems` | `mmoitems_item`, `mmoitems_equipment` | Identify my held MMOItems item |
| `superiorskyblock` | `superior_island`, `superior_limits` | Check my SuperiorSkyblock2 island progress |

### Discovery, tasks and sessions

| Tool | Purpose |
|---|---|
| `runtime_status` | Read the task, steps, state and follow-up budget |
| `update_plan` | Maintain a plan with the player request attached by the server. Proactive turns may only revise an existing objective |
| `schedule_follow_up` | Schedule a check by time or changed observations |
| `stop_plan` | Conversation only. Default `check_only` cancels a check, `all` also ends the temporary plan |
| `load_skill` | Read skill instructions and add eligible tools for the next step |
| `find_tools` | Search by task, skill or tool name and add up to 6 matches for the next step |
| `get_player_status` | Full status: inventory summary, armour, offhand, effects, level |
| `set_assistance` | Switch between quiet and assist mode |
| `forget_conversation` | Clear chat history (places and goals stay) |
| `respond_to_pending_action` | Called when the player clearly accepts or declines pending commands |
| `stay_silent` | Proactive turns only: decide to say nothing |

### Places and navigation

| Tool | Purpose |
|---|---|
| `remember_place` | `here` requires an explicit request to save the standing position. `looking_at` needs valid `capture_id` and `region_id` values. An invalid target never falls back to the player’s feet |
| `forget_place` · `list_places` | Delete / list places with distances and validity |
| `locate_place` | Direction, distance, height difference and which way to turn |
| `guide_to` · `stop_guidance` | Action-bar arrow plus a private particle trail |
| `map_link` | Clickable web-map link (requires `map_url`) |

### Goals and crafting

| Tool | Purpose |
|---|---|
| `set_goal` · `clear_goal` · `goal_status` | Track "I want item X" or "going mining" with a BossBar |
| `find_recipes` | Real recipes registered on this server, and whether the inventory satisfies them |
| `craftable_now` | Returns candidates from a bounded recipe check. Check the reported coverage |

### Expeditions, coordinates and supply estimates

These ten read-only tools leave tracking, commands and the game world unchanged.

| Tool | Inputs and results |
|---|---|
| `expedition_check` | Choose `mining`, `nether`, `end` or `ocean` as the `destination`. Compare equipped gear and carried items with a suggested checklist and report shortfalls |
| `gear_durability` | Check both hands and four armor slots together. Identify unbreakable items and mark items with 20% or less durability remaining as `LOW` |
| `food_supply` | Count food in storage, hotbar and off-hand. Report current hunger and nominal food points. List common risky foods separately and count the main hand just once |
| `portal_coordinates` | Use the current block by omitting all fields, or supply the starting dimension `source` together with `x` and `z`. Estimate the opposite point using vanilla Overworld-to-Nether scaling of 8 to 1, rounding down even for negative values |
| `route_vector` | Give `to` and optional `from` in the same dimension, both as `[X,Z]` or both as `[X,Y,Z]`. Defaults to the current block. Returns horizontal distance and direction, plus elevation change and straight-line 3D distance when Y is present |
| `building_materials` | Estimate walls, a single floor, a hollow shell or a solid box from the outer dimensions. Subtract distinct `openings` and supply `block` for a stock check |
| `batch_budget` | Use a known ratio to calculate whole batches and one input cost for `target` **additional units** of output. Supply `input` to compare against stock |
| `gathering_budget` | Subtract carried `item` from the **desired total** `target`. Use `per_round` for trips remaining and optional `minutes_per_round` for estimated time |
| `storage_capacity` | Use the item's default stack limit and `slots_per_container` to estimate occupied slots and empty containers needed. Omit `quantity` to use carried stock |
| `smelting_budget` | Use the server's fuel burn duration to estimate fuel needed and the shortfall for one ordinary furnace running continuously from cold. Supply exactly one of a furnace `recipe_id` or a known `ticks_per_input` |

Stock checks for the last five tools count base materials in main storage and the hotbar only. Check custom stacking, ingredient compatibility and trade terms separately. Setting `panda.environment_awareness.max_recipes` to 0 disables furnace recipe lookup by ID. Players can still supply a known cooking time.

See [Creative Features](Creative-Features.md) for worked examples and six guided scenarios. The `rescue`, `outpost`, `logistics`, `projects`, `coaching` and `barter` skills suggest steps and checks using the player's existing tool permissions.

### Environment, vision and survival

| Tool | Purpose |
|---|---|
| `inspect_target` | Check the crosshair block with one ray and no full image. Requires `pandagpt.vision` |
| `look` | Reconstruct a first-person scene with object IDs, entities and local space. Requires vision access |
| `search_scene` | Filter visible regions and entities by location, kind, name, ID or distance |
| `inspect_pixel` | Read one sampled ray by screen coordinates in thousandths, including the nearest visible entity box |
| `measure_scene` | Report distance, coordinate differences and screen relation between two anchors from one capture |
| `compare_scene` | Compare shared block coordinates and entities visible in both recent requested frames |
| `focus_object` | Verify a capture and region against the live world. Particle outlines additionally require `pandagpt.vision.debug` |
| `recall_surroundings` | Recall the latest background observation. Requires vision access |
| `nearby_entities` | Nearby mobs, hostile first |
| `world_conditions` | Time, weather, light, biome, difficulty |

### Game memory and distillation

| Tool | Purpose |
|---|---|
| `remember_game_memory` | Save experiences, facts, plans or lessons. As with `add_note`, the server supplies the original text |
| `recall_game_memory` | Retrieve relevant evidence with source, world, time and validity |
| `distill_memory` | Background semantic summaries and experience relationships with original evidence references |
| `forget_game_memory` | Preview then delete with a player/revision-bound token and exact player confirmation |

See [Game Memory & Distillation](Game-Memory.md).

### Creative features

| Tool | Purpose |
|---|---|
| `preview_structure` · `clear_preview` | Ghost-block building preview (block / fill / hollow / walls / line / cylinder / sphere / pyramid) |
| `set_reminder` · `list_reminders` · `cancel_reminder` | Real-minute or sunset / nightfall / sunrise reminders |
| `last_death` | Last death's location, cause, drops and time left |
| `player_statistics` | Lifetime stats and this session's change |
| `advancement_progress` | Unfinished advancements, closest first |
| `add_note` · `list_notes` · `remove_note` | To-dos, preferences, memos |
| `inspect_item` | Durability, enchantments, repair cost |
| `villager_trades` | Nearby villager and wandering-trader trades |

### Server

| Tool | Purpose |
|---|---|
| `search_server_knowledge` | Search relevant sections of `knowledge.md` |
| `server_plugins` | Installed plugins, versions and descriptions |
| `list_server_commands` | Plugin commands the player may use |
| `propose_command` | Propose a command run as the player after confirmation; see [Command Proposals](Command-Proposals.md) |

### External plugins with available integrations

| Plugin | Tools |
|---|---|
| Vault | `economy_balance` · `economy_can_afford` · `rank_display` |
| PlaceholderAPI | `resolve_placeholders` · `list_placeholder_expansions` |
| LuckPerms | `rank_info` · `rank_tracks` · `check_permission` |
| WorldGuard | `regions_here` |
| GriefPrevention | `claim_here` · `my_claims` |
| Towny | `towny_status` · `towny_plot_here` |
| Lands | `lands_here` · `my_lands` |
| EssentialsX | `essentials_homes` · `essentials_warps` · `essentials_status` |
| CoreProtect | `block_history` |
| mcMMO | `mcmmo_skills` |
| AuraSkills | `auraskills_profile` |
| Citizens | `citizens_nearby` |
| Shopkeepers | `shopkeepers_nearby` · `shopkeepers_trades` |
| Quests | `quests_active` |
| BentoBox | `bentobox_my_islands` · `bentobox_island_here` |
| ItemsAdder | `itemsadder_item` |
| Oraxen | `oraxen_item` |
| Jobs Reborn | `jobs_progress` · `jobs_catalog` |
| Multiverse-Core 5 | `multiverse_worlds` · `multiverse_here` |

See [Plugin Integrations](Plugin-Integrations.md).

## Context and history

- Turns include a compact snapshot, places and goals. Inventory, entities, recipes, server knowledge and vision are queried on demand.
- History is isolated by UUID. It holds questions, answers, successful tool names and required protocol fields. Round and character budgets evict older turns. Images stay out of history.
- With history enabled, up to 3 recent tool summaries help resolve references such as “the second one” for 120 seconds. They are available only in the same world while the tool is still allowed. Live actions require fresh verification.

<!-- nav:bottom -->
---

<div align="center">

⬅️ [💬 Talking to Panda](Talking-to-Panda.md) &nbsp;·&nbsp; [📚 Contents](Home.md) &nbsp;·&nbsp; [🧭 Agent Runtime](Agent-Runtime.md) ➡️

</div>
<!-- /nav:bottom -->
