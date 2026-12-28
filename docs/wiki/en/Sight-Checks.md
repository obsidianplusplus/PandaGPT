<!-- nav:top -->
<div align="right">

🌐 [简体中文](../zh/Sight-Checks.md) · **English** · 📖 [README](../../../README.en.md) · 🏠 [Wiki home](Home.md)

</div>
<!-- /nav:top -->

# Live crosshair checks

These 65 tools answer focused questions with a fresh server-thread read using [Paper block data](https://jd.papermc.io/paper/26.3/org/bukkit/block/data/BlockData.html) and the [entity API](https://jd.papermc.io/paper/26.3/org/bukkit/entity/Entity.html). Tool results reach the selected model as text. No image is uploaded.

Single-target creature checks require `pandagpt.vision`. The nearby list limit `max_entities` applies only to the list. Disable the `sight-ranch` and `sight-encounter` skills to turn off creature checks separately.

## Setup and troubleshooting

1. Enable `panda.vision.enabled`, grant `pandagpt.use` and `pandagpt.vision`, and enable the relevant skill. Only player-initiated conversations qualify. Search `panda tools hopper` for an example.
2. Aim within eight blocks. The ray first checks the loaded, sent chunk envelope with a two-block margin. Unsatisfied checks stop the query. Fluid inspection includes the first fluid surface. Other block tools ignore fluids.
3. Each call reacquires its target. Entity checks require a visible, tracked non-player in line of sight. A miss cannot establish safety. Moving between calls can change the target.
4. All functions take zero arguments. They do not accept coordinates, player names or entity IDs. Container contents, sign text, other identities and loot tables stay outside this interface.

**Acceptance check**　Aim at a repeater set to delay four. Expect four redstone ticks or eight game ticks. Retry on stone to check mismatch handling, then revoke vision access and verify that the tools disappear from the player menu.

### Follow up on an identified block

Start with `panda What block am I pointing at?`. When `inspect_target` identifies a block within eight blocks, the assistant can surface authorized tools for its material. A check must still run to produce a reading. A specific question can skip the initial identification.

| Target | Follow-up | Tool |
|---|---|---|
| Detector rail | Which way does this slope and is it powered? | `rail_junction` |
| Waxed oxidized copper bulb | Is it lit and is it receiving power? | `bulb_latch` |
| Suspicious gravel | How far along is brushing? | `brush_progress` |
| End portal frame | Does this one already have an eye? | `frame_eye` |
| Beacon | Can I afford four tiers? | `beacon_base` checks carried supplies only |

## Crops, hives and hatching · `sight-farming`

| Tool | Reading and boundary | Example |
|---|---|---|
| `crop_stage` | Read age, cap and stages left. Max age alone does not guarantee drops | panda Is the crop I am aiming at fully grown? |
| `soil_moisture` | Read farmland moisture and deficit, without inferring a water source | panda Is this farmland hydrated? |
| `hive_harvest` | Honey readiness and exit direction, no occupant or smoke check | panda Is this hive ready to harvest honey? |
| `compost_stage` | Distinguish filling, maturing and ready levels, never promise a number of inputs | panda Can I collect bone meal from this composter now? |
| `sapling_stage` | Read sapling growth stage and cap without a growth timer | panda Which growth stage is this sapling at? |
| `leaf_decay` | Evaluate leaf decay risk from persistence and support distance | panda Will these leaves decay without support? |
| `egg_hatch` | Crack stage and clutch size, with no exact hatch time | panda How many eggs and what hatch stage am I seeing? |
| `ghast_hydration` | Dried ghast waterlogging and hydration progress | panda How hydrated is this dried ghast block? |
| `pickle_light` | Sea pickle space, waterlogging and emitted light | panda How many more sea pickles fit and are they lit? |

## Wiring and mechanism diagnostics · `sight-wiring`

| Tool | Reading and boundary | Example |
|---|---|---|
| `wire_topology` | Per-side wire connections, rising edges and current dust power | panda Which ways does this dust connect and is it powered? |
| `repeater_state` | Actual repeater lock, facing, power and delay in redstone and game ticks | panda Is this repeater locked and what delay is set? |
| `comparator_mode` | Read comparator mode, direction and active flag, not analogue output | panda Is this comparator in subtract mode? |
| `piston_state` | Read piston base, extension and coordinate on the head side | panda Is this piston sticky and extended? |
| `hopper_flow` | Read hopper enabled flag and outlet coordinates, never contents | panda Is this hopper enabled and where does it feed? |
| `crafter_cycle` | Distinguish crafter trigger from active crafting and report orientation | panda Is this crafter triggered or crafting and how is it oriented? |
| `detector_output` | Current daylight detector polarity and analogue level | panda Is this daylight sensor inverted and what does it output? |
| `tripwire_alarm` | Tripwire attachment, disarm status, contacts and power | panda Is this tripwire attached, armed or active? |
| `bulb_latch` | Compare copper bulb input with latched light state | panda Is this copper bulb latched on after a pulse? |
| `sensor_phase` | Sculk phase, signal and waterlogging without tracing vibration sources | panda Is this sculk sensor listening or on cooldown? |
| `dispenser_pulse` | Dispenser trigger and launch cell, without item access | panda Check this dispenser trigger and launch face |
| `rail_junction` | Rail geometry, water and power where supported | panda Is this rail a slope or bend and is it powered? |

## Building, support and materials · `sight-build`

| Tool | Reading and boundary | Example |
|---|---|---|
| `mining_fit` | Estimate break ticks with the held item and check tool requirements, no loot or protection test | panda Is my current tool a good match for this block? |
| `push_reaction` | Inspect piston reaction and replaceability of one block, not an entire push chain | panda How does this material react to a piston? |
| `mount_faces` | Compare full, center and rigid support on all six faces | panda Which faces of this block provide full or central support? |
| `collision_fit` | Read passability and up to eight local collision boxes, not a path guarantee | panda Measure the collision bounds of this block |
| `block_lighting` | Compare emission with sky, block and combined light at the hit cell | panda Does this block emit light or receive it? |
| `water_state` | Trace fluids and distinguish source, flowing, falling and waterlogged states | panda Is this a source, flowing fluid or waterlogged block? |
| `scaffold_reach` | Compute support margin before the scaffolding distance limit | panda How much support distance remains on this scaffolding? |
| `stair_joint` | Stair corner, facing, half and waterlogging | panda Is this stair an inner or outer corner? |
| `slab_pair` | Slab half, double status and remaining half-space | panda Can I complete this slab pair and is it waterlogged? |
| `door_hinge` | Door hinge, half, facing, open and power flags, no actor attribution | panda Which side is the hinge and is this door powered? |
| `wall_posts` | Inspect each wall connection height and the post | panda Which wall sides are tall and is a post present? |
| `snow_depth` | Snow layers left and nominal visual height, separate from collision | panda How many snow layers are left to stack? |

## Ruins, trials and hazards · `sight-adventure`

| Tool | Reading and boundary | Example |
|---|---|---|
| `trial_phase` | Current trial spawner phase and ominous flag without loot predictions | panda What phase and omen state is this trial spawner in? |
| `vault_key_match` | Check held vanilla key kind against vault state and omen, not reward eligibility | panda Does my held key match this vault type? |
| `shrieker_risk` | Read summon eligibility, shrieking and fluid state without predicting a spawn | panda Can this sculk shrieker summon a warden? |
| `anchor_fuel` | Compare charges and dimension support. Warn against activating in unsupported dimensions | panda How many charges remain and does this dimension support anchors? |
| `frame_eye` | Check this single frame for an eye and orientation, not the whole portal | panda Does this end portal frame have an eye and which way does it face? |
| `brush_progress` | Report visible archaeology stage and remaining stages, never buried items | panda How far along is brushing this suspicious block? |
| `campfire_smoke` | Campfire flame, signal and water state, not smoke clearance to a hive | panda Is this campfire lit and producing signal smoke? |
| `bed_safety` | Bed support, occupancy and part, no guarantee that sleep is allowed | panda Is the targeted bed occupied and is this a bed-safe dimension? |

## Station and decoration states · `sight-stations`

| Tool | Reading and boundary | Example |
|---|---|---|
| `brewing_slots` | Visible brewing bottle occupancy and free positions, numbered from one, without contents | panda Which brewing stand bottle positions are still free? |
| `shelf_spaces` | Chiseled shelf occupied and empty slot numbers only, one-based | panda Show free slots on this chiseled bookshelf |
| `cake_portions` | Use maximum bites plus one as total cake portions | panda How many slices remain in this cake? |
| `candle_cluster` | Candle count, space, flame, water and light | panda How many more candles fit here and what light do they emit? |
| `lectern_readout` | Lectern book, facing and pulse flags without page access | panda Is the lectern occupied and pulsing? |
| `bell_mount` | Bell attachment, orientation and power, no actor attribution | panda How is this bell mounted and is it powered? |

## Breeding and animal care · `sight-ranch`

| Tool | Reading and boundary | Example |
|---|---|---|
| `animal_breeding` | Read breed readiness, signed age and love ticks. Age may be locked | panda Is this animal ready to breed and is it still growing? |
| `animal_food` | Test both held items for this animal's breeding diet without feeding | panda Will either held item work as breeding food for this animal? |
| `pet_bond` | Taming and own bond without owner identity, plus sitting when supported | panda Is this my own tamed pet and is it sitting? |
| `sheep_wool` | Sheep color and apparent shearing readiness from age and fleece | panda What wool color is this sheep and is it ready to shear? |
| `bee_return` | Nectar, sting and anger state without revealing a hive | panda Has this bee collected nectar and is it angry? |
| `goat_horns` | Goat horn sides, screaming trait and maturity | panda Which horns remain on this goat and is it screaming? |
| `llama_cargo` | Potential llama cargo slots at three per strength point, chest and caravan flags | panda How many chest slots could this llama carry and is it in a caravan? |
| `turtle_nesting` | Read nesting stages without revealing the turtle's home | panda Is this turtle carrying eggs or returning home? |
| `wolf_mood` | Wolf wetness, anger, interest and caller targeting | panda Is this wolf wet, angry or targeting me? |

## Encounters, villagers and threats · `sight-encounter`

| Tool | Reading and boundary | Example |
|---|---|---|
| `mob_focus` | Read awareness, aggression and whether the target is the caller only | panda Is this mob currently targeting me? |
| `mob_vitals` | Non-player health, absorption, fire and freeze counters at this instant | panda How much health does this creature have and is it burning or freezing? |
| `creeper_fuse` | Charge, fuse progress, ignition and configured radius. Never rely on a snapshot for timing | panda Check this creeper for charge, fuse progress and blast radius |
| `villager_career` | Villager profession, level, XP and restocks today, no prediction of the next restock | panda Show this villager's career, level and restocks today |
| `zombie_cure` | Check conversion before reading remaining cure ticks, omit actor identity | panda Is this zombie villager being cured and how many conversion ticks remain? |
| `allay_duplicate` | Allay dance and duplication eligibility with cooldown, no item use | panda Is the allay dancing and off duplication cooldown? |
| `piglin_conversion` | Check piglin immunity and conversion state before reading the timer | panda Is this piglin immune to zombification or converting? |
| `golem_condition` | Player-built flag and missing health using the current max-health attribute | panda Is this iron golem player-built and how much health is missing? |
| `entity_opening` | Current hitbox and minimum whole-block bounding dimensions, no path claim | panda What opening dimensions would fit this entity's current hitbox? |

[Tool index](Tool-Reference.md) · [Permissions](Permissions-and-Admin.md)
