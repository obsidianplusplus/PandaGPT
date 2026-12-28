<!-- nav:top -->
<div align="right">

🌐 [简体中文](../zh/Local-Calculators.md) · **English** · 📖 [README](../../../README.en.md) · 🏠 [Wiki home](Home.md)

</div>
<!-- /nav:top -->

# Local calculations and project planning

All 47 calculators support natural questions and a local mode. Ask `panda how many round-robin games for nine teams?` or run `panda calc round_robin 9 3 12` locally for 36 games, nine rounds and 216 minutes with synchronized rounds and no arena changeover.

## Local mode without a model

- `panda calc` lists up to six eligible templates. Use `panda calc 2` to change pages or `panda calc storage` to filter them. Click a template and edit the numbers before sending.
- `panda calc plot_chunks` shows the input order and ranges. `panda calc plot_chunks -17 -2 17 35` returns 4 × 4 chunks.
- Supply decimal integers in the listed order, separated by spaces or commas. Chinese commas, enumeration commas and leading separators in pasted examples are also accepted. Bounds are inclusive. Fractional results are rounded to four places where needed. Invalid inputs show a reusable example.
- Requires `pandagpt.use`. Control skills via `panda.agent.disabled_skills`. Explicit calculation calls no model and reads no inventory or world data. It cannot buy, place or dispatch commands. Model calls use the same validators and functions.
- These are assumption-based estimates. Prices and odds come from inputs. No route, claim, placement or loot table is inspected.

## Survey and layout · `site-layout`

### `plot_chunks`

Count inclusive chunks touched by a rectangular XZ footprint, including negatives.

Inputs in order `x1` [-30000000, 30000000] · `z1` [-30000000, 30000000] · `x2` [-30000000, 30000000] · `z2` [-30000000, 30000000]

Local example `panda calc plot_chunks -17 -2 17 35`

Natural prompt `panda How many chunks cover the rectangle from -17 -2 to 17 35?`

### `grid_snap`

Snap a coordinate to the nearest point of a grid with custom origin, ties toward lower.

Inputs in order `coordinate` [-30000000, 30000000] · `origin` [-30000000, 30000000] · `spacing` [1, 10000]

Local example `panda calc grid_snap -31 3 16`

Natural prompt `panda Snap -31 to a grid starting at 3 spaced every 16 blocks`

### `rotate_offset`

Rotate an XZ offset clockwise on a north-up map by quarter turns.

Inputs in order `dx` [-30000000, 30000000] · `dz` [-30000000, 30000000] · `turns` [0, 3]

Local example `panda calc rotate_offset 12 -4 1`

Natural prompt `panda Rotate offset 12 east 4 north clockwise by 90 degrees`

### `mirror_build`

Mirror an XZ point across an axis-aligned or diagonal line through a pivot.

Inputs in order `x` [-30000000, 30000000] · `z` [-30000000, 30000000] · `pivot_x` [-30000000, 30000000] · `pivot_z` [-30000000, 30000000] · `axis` [0, 3]

Local example `panda calc mirror_build 9 12 2 4 2`

Natural prompt `panda Reflect 9 12 across the positive diagonal through 2 4`

### `laser_angles`

Calculate Minecraft yaw and pitch for a relative XYZ displacement measured from the eyes.

Inputs in order `dx` [-30000000, 30000000] · `dy` [-30000000, 30000000] · `dz` [-30000000, 30000000]

Local example `panda calc laser_angles 24 8 -16`

Natural prompt `panda What yaw and pitch point to an offset of 24 8 -16 from my eyes?`

### `bearing_intersection`

Intersect two forward Minecraft yaw rays to estimate XZ. Reject near-parallel and behind-origin results.

Inputs in order `x1` [-30000000, 30000000] · `z1` [-30000000, 30000000] · `yaw1` [-360, 360] · `x2` [-30000000, 30000000] · `z2` [-30000000, 30000000] · `yaw2` [-360, 360]

Local example `panda calc bearing_intersection 0 0 -45 100 0 45`

Natural prompt `panda Intersect bearings -45 from 0 0 and 45 from 100 0`

### `grade_profile`

Distribute a signed elevation change over a run using evenly rounded cumulative heights.

Inputs in order `run` [1, 96] · `rise` [-96, 96]

Local example `panda calc grade_profile 24 7`

Natural prompt `panda Distribute a rise of 7 over 24 horizontal blocks`

### `diagonal_path`

Generate a connected 8-neighbor raster line from origin to relative XZ.

Inputs in order `dx` [-64, 64] · `dz` [-64, 64]

Local example `panda calc diagonal_path 17 6`

Natural prompt `panda Give pixel offsets for a line 17 east and 6 south`

### `road_crossing`

Count two perpendicular rectangular road strips with one full overlap and no end caps.

Inputs in order `length_a` [1, 10000] · `width_a` [1, 10000] · `length_b` [1, 10000] · `width_b` [1, 10000]

Local example `panda calc road_crossing 61 5 44 3`

Natural prompt `panda How much paving for a 61 by 5 road crossing a 44 by 3 road?`

### `bridge_piers`

Place end supports and evenly distribute bridge piers under a maximum clear center span.

Inputs in order `span` [1, 10000] · `gap` [1, 10000] · `width` [1, 10000] · `height` [1, 10000]

Local example `panda calc bridge_piers 73 12 4 8`

Natural prompt `panda Lay out piers across 73 blocks with a maximum gap of 12 and 4 by 8 blocks per pier`

### `square_check`

Check whether two measured diagonals are consistent with a rectangular plan within a given tolerance in hundredths of a block.

Inputs in order `width` [1, 10000] · `depth` [1, 10000] · `diag_a` [1, 2000000] · `diag_b` [1, 2000000] · `tolerance` [0, 10000]

Local example `panda calc square_check 30 40 5000 4970 10`

Natural prompt `panda Check diagonals 50 and 49.7 against a 30 by 40 plan within 0.1 blocks`

## Solid shapes and profiles · `shape-studio`

### `cylinder_shell`

Count integer lattice cells in cylindrical walls of chosen thickness with optional end caps.

Inputs in order `radius` [1, 128] · `height` [1, 10000] · `thickness` [1, 128] · `caps` [0, 2]

Local example `panda calc cylinder_shell 8 12 2 2`

Natural prompt `panda Price an 8 radius 12 tall cylinder with thickness 2 and two closed ends`

### `sphere_shell`

Exact solid or hollow sphere lattice counts and per-layer upper half, symmetric across equator.

Inputs in order `radius` [1, 64] · `thickness` [1, 65]

Local example `panda calc sphere_shell 9 1`

Natural prompt `panda Count a full sphere of radius 9 with a one-block shell`

### `ellipse_rows`

List exact raster row widths of a filled ellipse using semi-axes along X and Z.

Inputs in order `radius_x` [1, 128] · `radius_z` [1, 96]

Local example `panda calc ellipse_rows 12 7`

Natural prompt `panda List ellipse row widths with semi-axes 12 and 7`

### `pyramid_layers`

Square stepped pyramid courses with custom inset on every side.

Inputs in order `base` [1, 255] · `inset` [1, 64]

Local example `panda calc pyramid_layers 29 2`

Natural prompt `panda Compare solid and rim-only 29 wide pyramids inset by two per course`

### `arch_profile`

Generate a parabolic arch profile and bridge vertical gaps between adjacent columns.

Inputs in order `span` [2, 96] · `rise` [1, 96] · `depth` [1, 10000]

Local example `panda calc arch_profile 16 7 3`

Natural prompt `panda Design a parabolic arch 16 across, 7 high and 3 deep`

### `spiral_stair`

Square helical step offsets around a central column and headroom between turns.

Inputs in order `radius` [1, 10] · `rise` [1, 4096]

Local example `panda calc spiral_stair 2 25`

Natural prompt `panda Plan a square spiral stair of radius 2 rising 25 blocks`

### `hip_roof`

Rectangular hip roof with each course inset by one and a filled ridge.

Inputs in order `width` [2, 512] · `depth` [2, 512]

Local example `panda calc hip_roof 11 19`

Natural prompt `panda Count hip roof corner positions and ridge blocks for 11 by 19`

### `pixel_polygon`

Rounded XZ vertices of a regular polygon starting north with clockwise rotation.

Inputs in order `sides` [3, 32] · `radius` [1, 10000] · `rotation` [-360, 360]

Local example `panda calc pixel_polygon 8 13 0`

Natural prompt `panda Mark a regular octagon with radius 13 starting north`

### `checker_tiles`

Count two alternating square tile colors on a rectangle including edge fragments.

Inputs in order `width` [1, 10000] · `depth` [1, 10000] · `tile` [1, 10000]

Local example `panda calc checker_tiles 23 18 4`

Natural prompt `panda How many blocks per color for a 23 by 18 checkerboard of 4 by 4 tiles?`

### `window_bays`

Maximize identical windows with fixed gaps, edge piers and centered leftovers.

Inputs in order `length` [1, 10000] · `height` [1, 10000] · `window` [1, 10000] · `glass_height` [1, 10000] · `gap` [1, 10000] · `edge` [1, 10000]

Local example `panda calc window_bays 39 7 4 3 2 2`

Natural prompt `panda Fit 4 by 3 windows in a 39 by 7 wall with gaps and margins of two`

### `excavate_pit`

Count excavated rectangular layers and interior lining without double counting floor.

Inputs in order `width` [1, 10000] · `depth` [1, 10000] · `height` [1, 10000]

Local example `panda calc excavate_pit 19 24 9`

Natural prompt `panda Excavate a 19 by 24 pit nine deep and line the inside`

## Supply chains and throughput · `supply-line`

### `line_bottleneck`

Compare supply per minute, processing capacity and output transport, all in common units.

Inputs in order `input` [1, 10000] · `machines` [1, 10000] · `rate` [1, 10000] · `output` [1, 10000]

Local example `panda calc line_bottleneck 240 4 45 150`

Natural prompt `panda Locate the bottleneck at 240 input, four machines at 45 and 150 output per minute`

### `feed_buffer`

Size the input buffer for downstream downtime, then calculate catch-up time under continued input.

Inputs in order `inflow` [1, 10000] · `minutes` [1, 10000] · `recovery` [1, 10000] · `stack` [1, 99]

Local example `panda calc feed_buffer 96 8 160 64`

Natural prompt `panda Buffer 96 items per minute during eight minutes down, then drain at 160 with stacks of 64`

### `parallel_furnaces`

Distribute items across furnaces with whole fuel units paid separately per furnace.

Inputs in order `items` [1, 1000000] · `furnaces` [1, 10000] · `seconds` [1, 10000] · `fuel_capacity` [1, 10000]

Local example `panda calc parallel_furnaces 385 8 10 8`

Natural prompt `panda Split 385 items among eight furnaces at 10 seconds each and eight items per fuel`

### `nested_cargo`

Minimize shulker boxes in a single inventory by mixing boxed and loose stacks.

Inputs in order `items` [1, 1000000] · `stack` [1, 99] · `slots` [1, 10000]

Local example `panda calc nested_cargo 12000 64 22`

Natural prompt `panda Carry 12000 items in stacks of 64 with 22 free slots using as few shulkers as possible`

### `round_trip_time`

Account for loading, unloading and returns except the last trip.

Inputs in order `items` [1, 1000000] · `capacity` [1, 10000] · `outbound` [1, 10000] · `inbound` [1, 10000] · `handling` [1, 10000]

Local example `panda calc round_trip_time 2300 576 120 90 30`

Natural prompt `panda Time 2300 units at 576 per trip, 120s out, 90s back and 30s handling with no final return`

### `reorder_level`

Compute a reorder point, time to safety stock and whole-batch refill target.

Inputs in order `stock` [0, 1000000] · `consumption` [1, 10000] · `lead` [1, 10000] · `safety` [0, 1000000] · `batch` [1, 10000]

Local example `panda calc reorder_level 430 25 14 120 64`

Natural prompt `panda Check 430 stock at 25 per minute with a 14 minute lead, 120 safety and batches of 64`

### `cascade_craft`

Reverse a two-stage craft with intermediate inventory and whole batches at both stages.

Inputs in order `goal` [1, 10000] · `out` [1, 10000] · `intermediate` [1, 10000] · `stored` [0, 1000000] · `batch` [1, 10000] · `raw` [1, 10000]

Local example `panda calc cascade_craft 47 4 3 7 6 5`

Natural prompt `panda Plan 47 finished items at 3 parts to 4 outputs with 7 parts on hand and 5 raw per 6 parts`

### `recipe_mix`

Find maximum runs from two independently limited ingredients and shortages for the next run.

Inputs in order `stock_a` [0, 1000000] · `need_a` [1, 10000] · `stock_b` [0, 1000000] · `need_b` [1, 10000] · `yield_each` [1, 10000]

Local example `panda calc recipe_mix 80 7 95 4 3`

Natural prompt `panda Maximize batches with 80 A and 95 B at 7 A plus 4 B per three products`

### `reserve_yield`

Backsolve raw units for a target with a whole-percent retention floor and reserve.

Inputs in order `goal` [1, 10000] · `reserve` [0, 1000000] · `loss_pct` [0, 99]

Local example `panda calc reserve_yield 600 64 12`

Natural prompt `panda How much input for 600 kept plus 64 reserve with 12 percent loss?`

### `storage_partition`

Separate stack and container ceilings for three incompatible nonmixing stock lines.

Inputs in order `a` [1, 10000] · `b` [1, 10000] · `c` [1, 10000] · `slots` [1, 10000]

Local example `panda calc storage_partition 900 72 114 27`

Natural prompt `panda Compare segregated and mixed 27-slot storage for 900 stack-64, 72 stack-16 and 114 singles`

## Trading, groups and probability · `market-plans`

### `unit_offer`

Compare two pack deals using actual whole-pack purchase cost for a target.

Inputs in order `target` [1, 10000] · `size_a` [1, 10000] · `price_a` [1, 10000] · `size_b` [1, 10000] · `price_b` [1, 10000]

Local example `panda calc unit_offer 90 16 30 64 105`

Natural prompt `panda Buy 90 items using either 16 for 30 or 64 for 105, which pure deal is cheaper?`

### `mixed_offer`

Minimize total payment using both bundle sizes, then minimize excess quantity.

Inputs in order `target` [1, 10000] · `size_a` [1, 10000] · `price_a` [1, 10000] · `size_b` [1, 10000] · `price_b` [1, 10000]

Local example `panda calc mixed_offer 90 16 30 64 105`

Natural prompt `panda Find the cheapest mix of 16 for 30 and 64 for 105 for at least 90 items`

### `commission_quote`

Round the percentage fee up per sale and subtract a flat listing cost.

Inputs in order `price` [1, 10000] · `rate_pct` [0, 100] · `flat` [0, 1000000]

Local example `panda calc commission_quote 1350 6 10`

Natural prompt `panda Net proceeds on 1350 with a six percent rounded-up fee and 10 flat cost`

### `break_even`

Recover fixed cost with a whole-unit sales margin or identify a nonviable price.

Inputs in order `fixed` [1, 10000] · `variable` [0, 1000000] · `price` [1, 10000]

Local example `panda calc break_even 5200 32 48`

Natural prompt `panda Recover a 5200 setup cost at 32 cost and 48 sale price per item`

### `loot_split`

Reserve a common pool and distribute indivisible loot among equal participants.

Inputs in order `items` [1, 1000000] · `pool` [0, 1000000] · `members` [1, 10000]

Local example `panda calc loot_split 271 30 7`

Natural prompt `panda Split 271 drops seven ways after reserving 30 for the guild`

### `weighted_shares`

Split a whole amount by three contribution weights with largest remainders.

Inputs in order `total` [1, 10000] · `a` [1, 10000] · `b` [1, 10000] · `c` [1, 10000]

Local example `panda calc weighted_shares 101 5 3 2`

Natural prompt `panda Divide 101 coins by contribution weights 5 to 3 to 2`

### `event_teams`

Fit a roster into as few teams as possible within inclusive minimum and maximum sizes.

Inputs in order `players` [1, 10000] · `minimum` [1, 10000] · `maximum` [1, 10000]

Local example `panda calc event_teams 29 4 6`

Natural prompt `panda Partition 29 players into groups of four to six with fewest teams`

### `round_robin`

Plan a single round-robin tournament with parallel arenas and a barrier between rounds.

Inputs in order `teams` [2, 1024] · `arenas` [1, 10000] · `minutes` [1, 10000]

Local example `panda calc round_robin 9 3 12`

Natural prompt `panda Schedule nine teams round-robin on three arenas at twelve minutes per match`

### `drop_probability`

At least one success over independent trials using a chance per 10000.

Inputs in order `chance_bp` [0, 10000] · `attempts` [1, 1000000]

Local example `panda calc drop_probability 125 200`

Natural prompt `panda Chance of one or more drops in 200 attempts at 125 per 10000`

### `attempt_budget`

Minimum independent attempts to meet a target probability, rates per 10000.

Inputs in order `chance_bp` [1, 10000] · `confidence_pct` [1, 99]

Local example `panda calc attempt_budget 50 95`

Natural prompt `panda How many independent tries at 50 per 10000 for a 95 percent chance?`

## Signals and timing · `timing-lab`

### `container_signal`

Calculate a standard comparator reading for equal-stack items in a uniform container.

Inputs in order `slots` [1, 512] · `stack` [1, 99] · `items` [0, 50688]

Local example `panda calc container_signal 27 64 648`

Natural prompt `panda Comparator output for 648 identical items at stack size 64 in 27 slots`

### `sorter_threshold`

Solve minimum number of filter items for a target comparator strength after fixed filler items.

Inputs in order `slots` [1, 512] · `stack` [1, 99] · `fillers` [0, 50688] · `strength` [1, 15]

Local example `panda calc sorter_threshold 5 64 4 3`

Natural prompt `panda At stack size 64 with four fillers in five slots, when does strength hit three?`

### `clock_alignment`

Find first simultaneous pulses and repeat period for two clocks with offsets in game ticks.

Inputs in order `cycle_a` [1, 4096] · `offset_a` [0, 4095] · `cycle_b` [1, 4096] · `offset_b` [0, 4095]

Local example `panda calc clock_alignment 12 3 20 7`

Natural prompt `panda When do clocks with periods 12 and 20 and offsets 3 and 7 coincide?`

### `pulse_train`

Count rising edges and total active game ticks in a finite interval starting high.

Inputs in order `on_ticks` [1, 10000] · `off_ticks` [1, 10000] · `duration` [1, 10000]

Local example `panda calc pulse_train 4 7 83`

Natural prompt `panda Count activations and high ticks in 83 ticks of 4 on and 7 off`

### `binary_panel`

Encode an unsigned number on an ordered lamp bank, reporting lit bit indices from zero.

Inputs in order `value` [0, 65535] · `bits` [1, 16]

Local example `panda calc binary_panel 173 8`

Natural prompt `panda Which bits light up on an eight-lamp display of 173?`

[Tool index](Tool-Reference.md) · [Permissions](Permissions-and-Admin.md)
