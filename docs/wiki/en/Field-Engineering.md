<!-- nav:top -->
<div align="right">

🌐 [简体中文](../zh/Field-Engineering.md) · **English** · 📖 [README](../../../README.en.md) · 🏠 [Wiki home](Home.md)

</div>
<!-- /nav:top -->

# Field surveys and engineering calculations

Try `panda How many blocks per layer for a radius 10 dome? Will it fit starting at Y=310?` Panda can count **11 layers and 581 blocks**, including the equator, then check the peak at Y=320 against the current world's build limit. If the highest legal block is at Y=319, the equator must start at or below Y=309. Check clearance and claim permissions separately before building.

## Getting started

- All 17 tools are read-only. In chat, prefix a question from the tables with the default trigger `panda`. The IDs and JSON arguments help administrators inspect calls. Players can use plain language.
- The nine tools in `field-survey` and `orienteering` use the player's location or world and require `panda.environment_awareness.enabled: true`. The eight calculators in `construction` and `circuits` use only their inputs. Check whether `panda.agent.disabled_skills` excludes the relevant skill and run `/pandaadmin reload` after editing it.
- Numeric arguments are integers with inclusive limits. An argument is required unless marked optional or given a default. Absolute `x` and `z` coordinates each range from −30,000,000 to 30,000,000 and must be supplied together. Coordinates stay in the current world without cross-dimension conversion.
- These tools never load distant chunks, place blocks or teleport players. Material counts cover placed pieces. Allow extra stock for crafting leftovers, waste, scaffolding and decoration.

## Surveying a site · `field-survey`

| Tool | Arguments | Ask Panda |
| --- | --- | --- |
| `dimension_traits` | None | How do beds and respawn anchors work in this dimension? |
| `border_clearance` | Optional `x` and `z`, default to the player's exact position | How close am I to the world border? |
| `altitude_range` | `height` 1–4,096, default 1. `base_y` −100,000 to 100,000, default to the block at your feet | Can an 80-block tower fit starting at my feet? |
| `daylight_window` | None | How long until sunset? |
| `local_climate` | None | Check local temperature, humidity and sky light. |

### Three checks before building

1. **Dimension rules.** `dimension_traits` reports the environment, bed and anchor rules, sleep percentage, fixed time, ceiling, skylight, coordinate scale, PvP game rule and logical height. Region plugins may override world rules. Use the build limits below for construction instead of `logical_height`.
2. **Horizontal limits.** For supplied block coordinates, `border_clearance` checks the center `(x + 0.5, z + 0.5)`. Measure Δx and Δz from the border center. Then `edge_clearance = size / 2 − max(abs(Δx), abs(Δz))`. Positive means inside, zero means on the edge and negative means outside. `closest_or_exceeded` favors the X axis on ties. `warning_distance` is the configured warning range. Check `world` and the optional `personal_display` separately. For a large footprint, test all four corners.
3. **Vertical limits.** Count the base as the first layer, so `top_inclusive = base_y + height − 1`. `fits_vertical_bounds` is true when both ends lie between `min_build_y` and `max_build_y`. The upper limit is Paper's `getMaxHeight() − 1`. `available_above_base_including_base` includes the base and returns zero for an out-of-bounds base.

### Time and light

`daylight_window` takes the nonnegative remainder of world time divided by 24,000. It labels ticks 0–11,999 as day, 12,000–12,999 as sunset, 13,000–22,999 as night and 23,000–23,999 as sunrise. `ticks_until_day`, `ticks_until_sunset`, `ticks_until_night` and `ticks_until_sunrise` each point to the **next occurrence**. At tick 12,000 there are 24,000 game ticks until the next sunset and 1,000 until night. Fixed time, disabled advancement or an unknown advancement rule gives `countdown_available=false`. Sleep, time changes and lag can alter the real wait. See [Minecraft Wiki on the daylight cycle](https://minecraft.wiki/w/Daylight_cycle).

`local_climate` separates temperature, humidity, `sky_light` and `block_light`. Check `world_storm` against the player's `personal_override`. Only the block at your feet is sampled. The Y level must be valid and the chunk must be loaded and sent to the player. If you see `Current block is outside sampled bounds.` after teleporting, retry at a valid height once the chunk arrives. One sample cannot establish snow or spawning conditions for a whole area.

## Bearings and coordinates · `orienteering`

| Tool | Arguments | Ask Panda |
| --- | --- | --- |
| `compass_bearing` | None | Which way should I turn toward my compass target? |
| `chunk_layout` | Optional `x` and `z`, default to the current block | Where are the edges of this chunk? |
| `local_offset` | `forward` and `right` each −30,000 to 30,000, `right` defaults to 0. `up` −4,096 to 4,096, default 0 | What are the coordinates ten ahead and four right from here? |
| `travel_waypoints` | Destination `x` and `z`. Leg length `interval` 1–100,000. `offset` 0–100,000,000, default 0 | Divide the trip to X800 Z-300 into legs of at most 100 blocks. |

- **Turning.** `compass_bearing` uses the player's same-world Bukkit compass target. It does not inspect a held item, lodestone or recovery compass. Target yaw is `atan2(−Δx, Δz)` converted to degrees. A positive `turn_right_degrees_signed` means turn right and a negative value means left. Below 0.01 blocks horizontally the only result is `at_target_xz=true`. Missing or cross-world targets produce `No same-world compass target.`
- **Negative coordinates.** For each axis, `chunk_layout` uses floor division by 16 for chunk coordinates, a nonnegative remainder modulo 16 for local coordinates and floor division by 512 for region coordinates. X=−1 lies in chunk −1 at local X=15, bounded by −16 and −1. `at_current_y_section` always uses the player's current block Y divided by 16 and rounded down.
- **Relative positions.** `local_offset` uses horizontal yaw α in radians and ignores pitch. For forward f, right r and up u, `x′ = x − f sin α − r cos α`, `z′ = z + f cos α − r sin α` and `y′ = y + u`. `xyz` keeps fractional coordinates and `block_xyz` rounds each axis down. Facing south, ten ahead and four right subtracts 4 from X and adds 10 to Z.
- **Waypoints.** `travel_waypoints` splits the straight line from your exact position to the destination into `legs = ceil(horizontal distance / interval)` equal parts. Java `Math.round` rounds each endpoint, so actual gaps can slightly exceed the requested interval. Each page has up to 16 points. The start is omitted, the last page includes the destination and arriving yields an empty list. With `terrain_checked=false`, check ravines, lava and borders yourself.

For a trip from (0, 0) to (1,800, 0), `{"x":1800,"z":0,"interval":100}` gives 18 legs. Page one ends at X=1,600 with `next_offset=16`. Stay still and add `"offset":16` to the same arguments for the final two points. Stop at `next_offset=-1`. Moving changes the origin, so restart at `offset=0` after moving.

For player locations, world borders, game rules and block readings, see the [Paper 26.3 API](https://jd.papermc.io/paper/26.3/).

## Construction and farming · `construction`

| Tool | Arguments | Ask Panda |
| --- | --- | --- |
| `circle_plan` | `radius` 1–64. `thickness` 1 through radius + 1, default 1 | Give row spans for a radius 12 ring. |
| `dome_layers` | `radius` 1–48. `thickness` 1 through radius + 1, default 1 | Count blocks per layer for a radius 10 dome. |
| `gable_roof` | `width` 2–10,000, `length` 1–10,000. `overhang` 0–16, default 0 | Count stairs for a 9 by 15 gable roof. |
| `stair_layout` | `rise` 1–4,096. `width` 1–4,096, default 1. `landing_every` 0–4,096, default 0. Optional `available_run` 1–1,000,000 | Plan stairs rising 18, three wide, with landings every six steps. |
| `irrigation_grid` | `width` and `depth` each 1–512 | Where should water go in a 23 by 16 farm? |

### Reading rings and domes

Use one center block as the origin. For radius r and thickness t, the diameter is `2r + 1`. Use `d² = x² + z²` for a circle and `d² = x² + y² + z²` with `y ≥ 0` for an upper hemisphere. Keep points with `d² ≤ r²`. When `t ≤ r`, remove points with `d² ≤ (r − t)²`. Set `t = r + 1` for a solid shape.

- A radius 12 ring of thickness 1 spans 25 blocks and uses **64 blocks**. Each `rows_abs_z_min_abs_x_max_abs_x` entry gives absolute Z, minimum absolute X and maximum absolute X. For `[10,5,6]`, place blocks at X=−6, −5, 5 and 6 on both rows Z=±10. Count axis points once when mirroring.
- A radius 10 dome of thickness 1 yields `layers_bottom_up` of `[64,56,52,68,48,64,52,60,56,60,1]` from equator to peak. It uses **581 blocks** without a separate base disk. Counts can rise and fall between adjacent layers because the grid uses whole blocks.

### Roofs, stairs and irrigation

- **45° gable roof.** With the same overhang e on all four sides, span `W = width + 2e` and ridge length `L = length + 2e`. Each slope uses `floor(W / 2) × L` stairs. Odd spans add L full ridge blocks. Even spans have no separate ridge. A 9 × 15 roof without overhang uses **120 stairs and 15 ridge blocks**, excluding end walls.
- **Straight stairs.** Each step rises one block. For rise n and a one-row landing every k steps, add `floor((n − 1) / k)` rows. Set k=0 for none. The top gets no extra landing. `run` equals rise plus landing rows. Only supplying `available_run` produces `fits`. A rise of 18 with width 3 and a landing every 6 steps needs **20 rows, 54 stairs and 6 landing blocks**.
- **Flat irrigation grid.** Start at corner (0, 0), splitting each positive axis into sections of at most 9 cells. For each section take `start + floor((length − 1) / 2)`. Place water at **every combination** of X and Z offsets. A 23 × 16 plot yields X `[4,13,20]` and Z `[4,12]`, giving **6 same-level water sources and 362 planting cells**. This assumes normal hydration without freezing, evaporation or paths. See [Minecraft Wiki on farmland](https://minecraft.wiki/w/Farmland).

## Redstone calculations · `circuits`

| Tool | Arguments | Ask Panda |
| --- | --- | --- |
| `repeater_delay` | `redstone_ticks` 1–1,000,000 | Set repeaters for 17 redstone ticks of delay. |
| `signal_reach` | `dust` 1–1,000,000. `first_power` 1–15, default 15 | How many repeaters power the end of 40 redstone dust pieces? |
| `comparator_output` | `rear`, `left` and `right` each 0–15. Both sides default to 0 | What does a comparator with rear 12 and side 5 output in both modes? |

1. **Delay chain.** For t redstone ticks, the minimum is `ceil(t / 4)` repeaters. Set `floor(t / 4)` repeaters to four ticks each, then add one at the remainder setting if nonzero. With 17 redstone ticks, 4 + 4 + 4 + 4 + 1 gives **5 repeaters and 34 game ticks**. At 20 TPS that takes about 1.7 seconds. Account for other component delays separately. See [Minecraft Wiki on repeaters](https://minecraft.wiki/w/Repeater).
2. **Straight dust line.** Let d count pieces of dust and p be the actual strength on the first piece. Without repeaters the last piece has `max(0, p − d + 1)`. Keeping it powered takes at least `ceil(max(0, d − p) / 15)` inserted repeaters. For d=40, p=15, place 15 dust, a repeater, 15 dust, a repeater and 10 dust. This occupies **42 positions**. Repeaters add both length and delay. See [Minecraft Wiki on redstone dust](https://minecraft.wiki/w/Redstone_Dust).
3. **Steady comparator output.** Take `s = max(left, right)`. Compare mode outputs rear when `rear ≥ s` and zero otherwise. Subtract mode gives `max(0, rear − s)`. Rear 12, left 5 and right 0 give **12 and 7**, respectively. See [Minecraft Wiki on comparators](https://minecraft.wiki/w/Redstone_Comparator).

These calculations assume the supplied inputs. Verify branches, locking, nearby power sources, update order and short pulses on the actual circuit.

[Tool catalog](Agent-and-Tools.md) · [Skills and prompts](Skills-and-Prompts.md) · [Configuration](Configuration.md)
