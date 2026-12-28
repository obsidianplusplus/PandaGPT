<!-- nav:top -->
<div align="right">

🌐 [简体中文](../zh/Player-Insights.md) · **English** · [README](../../../README.en.md) · [Wiki home](Home.md)

</div>
<!-- /nav:top -->

# Player insights, collections and career analysis

Version 3.7.0 adds 64 read-only tools across eight skills for player-initiated conversations. They read the caller’s current Paper state and require no third-party plugin. See [Player workbench](Player-Workbench.md) for the existing gear comparison, potion and stack merge tools.

## Try a reproducible scenario

Ask `panda can I build a two-tier beacon base?` With six iron blocks, ten iron ingots and eight gold ingots, `beacon_base` should report 34 required and a gap of 28. Optional compression makes one more iron block. The eight gold ingots cannot be combined with leftover iron, so the gap becomes 27. Follow with `panda where can I take five iron blocks while keeping two?`. Since nothing moved, `withdraw_plan` should suggest four and report one missing. Neither tool transfers items or crafts blocks.

## Access and behavior

- Try `panda tools insight-kit` for examples, then send a natural question. Disable any group in `panda.agent.disabled_skills` and use `/pandaadmin reload`. All reads require `pandagpt.use` and the same online player and turn UUID. They are excluded from autonomous turns.
- Fourteen tools also require `panda.environment_awareness.enabled`. These are the entire `insight-world` group, `regen_diagnosis`, `fall_exposure`, `warden_alarm`, `locator_bounds`, `render_budget` and `recipe_unlock`. Disabling the module removes them from discovery.
- The Panda `slot` convention uses 0 or omission for the current main hand, 1–9 for the hotbar, 10–36 for the remaining storage, 37 for the offhand and 38–41 for head through feet. The main hand is counted once. Storage plans use 36 slots. Kit budgets include the offhand. Worn items are included where stated.
- `?` marks an optional field and `—` means no arguments. Integer bounds are inclusive. See [Tool reference](Tool-Reference.md) for schemas. A result exceeding 3800 Java characters is rejected in full. Missing data and hidden properties must not be reported as zero.
- Reads are point-in-time snapshots. Component checks stop when the tooltip hides a requested component. They omit custom data storage, book page text, map terrain, placed inventories and other players’ packs. Results can reach the configured model. Enable groups in line with your server’s data policy.

## Inventory layout and carried containers · `insight-pack`

| Tool | Arguments | Chat example | Behavior and limits |
|---|---|---|---|
| `pack_density` | — | panda Which materials occupy most of my storage slots? | Count occupied hotbar and backpack slots, single-unit slots and top eight materials by slots. |
| `stack_conflicts` | `item` | panda Which of my cobblestone stacks differ in metadata? | Group the selected material by isSimilar. Stack limits still apply. |
| `withdraw_plan` | `item, amount, reserve?` | panda Take 40 iron ingots but leave 20. Which slots should I use? | Prefer large stacks. Request 1–1000000 units with reserve 0–1000000, default 0. Check custom variants manually. |
| `quick_refill` | — | panda Which storage stacks can top up my hotbar? | Allocate from slots 10–36 to compatible hotbar stacks left to right, deducting each donation. Respect both inventory and item limits. |
| `cargo_sort` | `order?` | panda Sort my backpack by amount while keeping my hotbar intact | Choose material (default) or amount descending. Returns source slots in desired order starting at slot 10, with empty space at the end. No swap sequence. |
| `bundle_manifest` | `slot?` | panda Count the contents of my held bundle by item | Summarize non-empty bundle entries and units, at most 256 entries and 32 material names. No weight inference. |
| `box_manifest` | `slot?` | panda What materials are inside my carried shulker box? | Read the carried container component only. Up to 256 entries and 32 material names. No placed inventories or loot generation. |
| `palette_coverage` | `family` | panda Which wool colors am I missing for a complete palette? | Count 16 colors, absent colors and full palettes. Families are wool, concrete, concrete_powder, stained_glass, terracotta, carpet, dye, banner and bed. |

## Infrastructure and emergency supplies · `insight-kit`

The budgets below assume conventional materials and recipes. Custom recipes and items can change the result. Beacon cumulative totals are 9, 34, 83 and 164 blocks. A portal takes `2 × (inside width + inside height)` without corners, or four more with corners. Brewing counts fuel only. Blaze powder may also be an ingredient.

| Tool | Arguments | Chat example | Behavior and limits |
|---|---|---|---|
| `beacon_base` | `tiers?` | panda Can I build a four-tier beacon base from my stock? | For 1–4 tiers (default 4), sum odd squares starting at 3². Optionally compress groups of nine per mineral. Excludes payment and sky clearance. |
| `conduit_frame` | — | panda Do I have enough blocks to build a full conduit frame? | Compare three prismarine variants plus sea lanterns with 16 and 42 blocks. Show shell and heart deficits for one core. Water and placement unverified. |
| `library_budget` | `shelves?` | panda How many more supplies do I need for 15 bookshelves? | Target 1–64 shelves, default 15. Deduct shelves and books before applying six planks and three books per shelf, three paper and one leather per book. |
| `brewing_charge` | `bottles, steps?` | panda Fuel for 12 bottles with three brewing stages per batch? | For 1–10000 bottles of one recipe, allow three per batch with 1–16 stages, default 2. Assume 20 operations per powder and two powder per rod. Empty fuel gauge, ingredients excluded. |
| `portal_supply` | `width?, height?` | panda Do I have obsidian and ignition items for a 4 by 5 Nether portal interior? | Interior width 2–21, height 3–21, default 2×3. Compare deficits with and without corners. Exclude crying obsidian. Ignition position and wear unchecked. |
| `eye_supply` | `filled?, reserve?` | panda Three end portal sockets are filled. Can I cover the rest plus two spare eyes? | Supply 0–12 filled sockets and 0–256 spare eyes, both default 0. Deduct held eyes, then balance pearl and powder deficits including rods. |
| `armor_kit` | `tier` | panda Which iron armor pieces are missing and how many spare sets do I have? | Compare equipped and reserve pieces for leather, chainmail, copper, iron, golden, diamond or netherite. Material counts only. |
| `lifesaver_stock` | — | panda Is a death-protection item in either hand or only in storage? | Use death-protection components. Separate hand and reserve slots. No survival guarantee. |

## Tool and equipment components · `insight-components`

| Tool | Arguments | Chat example | Behavior and limits |
|---|---|---|---|
| `mining_component` | `slot?` | panda Inspect my mining tool speed, drop rules and durability cost per block | Report fallback speed, wear per block, creative breaking and up to eight rule summaries with coverage, speed and drop flags. Does not inspect the target. |
| `weapon_traits` | `slot?` | panda Inspect the kinetic and piercing traits of this spear | Summarize item reach overrides, guard disabling, kinetic cooldown and piercing behavior where components exist. |
| `guard_rules` | `slot?` | panda What are this shield's blocking delay and coverage angles? | Show startup in seconds, cooldown multiplier and up to eight horizontal coverage and reduction rules. No effective damage prediction. |
| `equip_fit` | `slot?` | panda Where does this item equip and can it be dispensed onto me? | Check slot, player type, swap, dispenser and shearing flags. Curses and permissions remain separate. |
| `repair_inputs` | `slot?` | panda Which repair ingredients work for this and what is the prior work value? | Report up to 12 compatible material IDs plus the repair-cost component. The anvil determines the final price. |
| `modifier_list` | `slot?` | panda Show this item's attribute bonuses by slot group | List up to 12 modifiers, operations, values and slot groups. Their sum does not imply a final attribute. |
| `enchant_profile` | — | panda Rank my carried items by base enchantability | Rank up to 16 of 41 carried and worn items by base enchantability with prior work values. Table eligibility can differ. |
| `consume_profile` | `slot?` | panda How long to consume this item and what container remains? | Read duration, animation, optional food values, cooldown and remainder. Additional effects counted only. No consumption. |

## Collections and visual design · `insight-collection`

| Tool | Arguments | Chat example | Behavior and limits |
|---|---|---|---|
| `banner_design` | `slot?` | panda List banner pattern layers in order | Show up to 16 color and pattern pairs in component order. Fall back to material for base color. |
| `armor_trims` | — | panda Catalog my carried armor trim patterns and materials | Scan all 41 slots, count distinct patterns and list up to 20 trimmed items, slots and material IDs. |
| `pot_motifs` | `slot?` | panda Which ingredients decorate each side of my carried pot? | Return front, back, left and right ingredient IDs. No placed orientation inferred. |
| `book_copy` | `slot?` | panda What generation is this book and can it be copied again? | Distinguish drafts and signed books. Show page count, generation and standard copy eligibility without exposing author or page text. |
| `model_layers` | `slot?` | panda Inspect custom model parameter counts and tooltip flags | Read model key and counts of floats, flags, strings and colors. No raw custom strings, textures or player skins. |
| `firework_palette` | `slot?` | panda What colors, fade and shapes does my firework use? | Show up to six rocket or star effects, eight RGB colors per color list, flicker and trail. |
| `map_copies` | — | panda How many duplicate filled maps do I carry? | Group by filled map ID and count extra copies. No coordinates, markers or terrain. |
| `disc_library` | — | panda How long are all my distinct jukebox tracks together? | Deduplicate song IDs and total one play each in seconds. List up to 20 counts. Metadata only. |

## Character diagnostics · `insight-vitals`

| Tool | Arguments | Chat example | Behavior and limits |
|---|---|---|---|
| `regen_diagnosis` | — | panda Why has my natural regeneration stopped? | Compare max health, hunger, saturation, exhaustion, regen intervals and rule. Use 18 food points as a standard survival reference. |
| `reach_check` | `distance?` | panda Are block and entity interactions within my five-block reach? | Read interaction ranges and optionally compare an integer distance of 0–1024 blocks. No occlusion or item-specific checks. |
| `fall_exposure` | `drop?` | panda How far beyond my safe fall threshold is an eight-block drop? | Compare current fall distance or a 0–4096 block hypothetical drop with safe fall attribute, gravity, multiplier and damage rule. No safety guarantee. |
| `hurt_window` | — | panda Check my post-hit protection ticks and embedded arrows | Read hit cooldown, normal maximum, last damage and embedded arrows and stingers. No attacker identity or damage immunity claim. |
| `use_progress` | — | panda Which hand is actively using an item and for how long? | Show active hand, material, elapsed and remaining ticks, blocking and Riptide. Use time can differ from charge time. |
| `pose_fit` | `width?, height?` | panda Does my current pose fit a 16 by 24 opening measured in sixteenths? | Width and height in sixteenths of a block, 1–4096 each, default 16×32. Compares current bounding box, not collision or pose changes. |
| `warden_alarm` | — | panda Check my Warden warning level and cooldown | Read personal warning level, cooldown, elapsed counter and spawn rule. No nearby shrieker or Warden lookup. |
| `underwater_work` | — | panda Why am I mining so slowly underwater? | Combine immersion, swimming, breathing, oxygen, water movement, mining efficiency and break speed. No block-specific timing. |
| `locator_bounds` | — | panda Diagnose my locator bar send and receive ranges | Check world rule, personal transmit and receive ranges and sneaking. No other player location. Equipment and filters still apply. |
| `render_budget` | — | panda Compare client and server view distances and sent chunks | Report client distance, server-side personal distance, simulation distance and count of sent chunks. No FPS or latency measurement. |

## World policy and mechanics · `insight-world`

Timers use game ticks, nominally 20 per second at 20 TPS. Protection regions, event handlers and server configuration can change actual behavior.

| Tool | Arguments | Chat example | Behavior and limits |
|---|---|---|---|
| `respawn_policy` | — | panda Check keep inventory, respawn and pearl rules on death | Check retention, instant respawn, pearl cleanup, death chat, spawn radius and forgiveness. |
| `blast_policy` | — | panda Compare how TNT and mob explosions decay drops | Compare TNT, block and mob explosion drop decay with TNT, griefing and block drops rules. |
| `farm_limits` | — | panda Check random ticks, cramming and farm constraints | Read random ticks, vines, water and lava conversion, cramming, griefing and simulation distance. |
| `portal_wait` | — | panda Check my Nether portal cooldown and entry delay rules | Compare current mode, personal cooldown, creative and regular delays and entry rule. No destination lookup. |
| `spawn_policy` | — | panda Are spawners, monster spawns or drops disabled here? | Read difficulty, spawning participation, general and monster rules, spawners and two drop flags. No light or cap sampling. |
| `weather_cycle` | — | panda Will the weather cycle and do I have a personal override? | Report weather progression, rain, thunder, cycle counters, forced clear counter and personal override. |
| `sleep_vote` | `eligible` | panda How many sleepers are needed for seven eligible players? | Given 1–100000 eligible players, round the percentage up with a minimum of one. Check beds, spectator status and personal exemption. No player enumeration. |
| `damage_rules` | — | panda Which environmental hazards and PvP damage are enabled? | Report fire, freezing, drowning, falls, PvP, void and fire-spread radius. No safety guarantee. |

## Career analyses · `insight-records`

| Tool | Arguments | Chat example | Behavior and limits |
|---|---|---|---|
| `transport_mix` | — | panda Rank my vehicles and gliding by lifetime distance | Rank eight riding, transport and gliding counters. Convert centimetres to metres. Excludes walking. |
| `station_history` | — | panda Which workstations have I interacted with most often? | Rank 13 workstation interaction totals. Counts do not establish output. |
| `raid_ledger` | — | panda How many raids have I won or triggered? | Separate wins, triggers and bell rings. Wins may come from another player's event, so no win rate. |
| `damage_ledger` | — | panda Compare my lifetime shield, absorption and resistance counters | Compare seven raw damage counters. No summation or heart conversion because counters may overlap. |
| `trade_conversion` | — | panda What is my average number of trades per villager talk? | Divide total transactions by talks. Zero talks gives undefined. Multiple trades can happen per talk. |
| `harvest_profile` | — | panda Rank mined ores after grouping deepslate variants | Merge tracked stone and deepslate variants and total deepslate separately. Nether ores remain separate. No drop prediction. |
| `milestone_gap` | `metric, goal` | panda How far am I from a lifetime 500 fish milestone? | Interval 1–1000000000. Show gap, completed cycles and next multiple. Use jumps, breeding, fish, trades, raid_wins, enchantments, kills, targets, records or flower_pots. |
| `survival_streak` | — | panda Compare time since my last death and rest | Compare ticks since death and rest with lifetime play ticks. Split normal and straw bed sleeps. No phantom prediction. |

## Advancement relationships and recipe discovery · `insight-advancement`

Only `minecraft` advancements with a display and no hidden flag are included. Branch, recent and frame summaries inspect at most 3072 registry entries and 256 visible advancements. `partial=true` means the sample is incomplete. Display hierarchy does not enforce advancement prerequisites. Use vanilla keys, with `minecraft` assumed when omitted.

| Tool | Arguments | Chat example | Behavior and limits |
|---|---|---|---|
| `advancement_branches` | — | panda Compare completion across my advancement trees | Group completed and visible counts by root, up to 16 groups. Bucket hidden roots under other. |
| `recent_unlocks` | `limit?` | panda List my five most recent advancement completions | Return 1–12 entries, default 5. Sort by latest awarded criterion and omit dates. This may postdate first completion. Skip records above 128 awards. |
| `criterion_groups` | `id` | panda Which criteria are alternatives for story/mine_stone? | Require one alternative per group. Cap at 256 groups, 512 options and 256 awarded criteria. Sample six pending groups with five safe IDs each. |
| `advancement_tree` | `id` | panda Show ancestors and children of story/mine_stone | Follow up to 12 levels including the target. Examine 48 children and show up to 12. Stop at unavailable ancestors. |
| `challenge_totals` | — | panda Compare my advancement frame counts and unfinished challenges | Group by display frame and show up to six unfinished challenge IDs from the visible sample. |
| `recipe_unlock` | `recipe` | panda Is minecraft:crafting_table discovered in my recipe book? | Check exact vanilla recipe registration, personal discovery and limited crafting. No ingredient or station verification. |

## Acceptance checks

1. Reproduce the two-tier beacon example as a regular player. Switch main and offhand and make sure the hotbar sample is counted once.
2. Carry differently named stacks of the same material. Verify `stack_conflicts` and donor allocations in `quick_refill`. Move the stacks and ask again. No query may change inventory.
3. Compare `repair_inputs` and `modifier_list` with item information. Hidden components should produce an unavailable result. Toggle the environment module to check visibility of `sleep_vote`.
4. Seven eligible players at 50% require four sleepers. A percentage above 100 reports an impossible target by count. Try `panda tools insight-advancement` and compare criterion groups with your own visible advancement.

## API and further reading

[Paper 26.3 DataComponentTypes](https://jd.papermc.io/paper/26.3/io/papermc/paper/datacomponent/DataComponentTypes.html) · [Player](https://jd.papermc.io/paper/26.3/org/bukkit/entity/Player.html) · [GameRules](https://jd.papermc.io/paper/26.3/org/bukkit/GameRules.html) · [Statistic](https://jd.papermc.io/paper/26.3/org/bukkit/Statistic.html) · [AdvancementRequirement](https://jd.papermc.io/paper/26.3/org/bukkit/advancement/AdvancementRequirement.html) · [Minecraft · Blaze Powder](https://www.minecraft.net/ja-jp/article/taking-inventory--blaze-powder) · [Minecraft · Stronghold](https://www.minecraft.net/en-us/article/stronghold)

[Permissions and admin](Permissions-and-Admin.md) · [Wiki home](Home.md)
