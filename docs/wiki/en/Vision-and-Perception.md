<!-- nav:top -->
<div align="right">

🌐 [简体中文](../zh/Vision-and-Perception.md) · **English** · 📖 [README](../../../README.en.md) · 🏠 [Wiki home](Home.md)

</div>
<!-- /nav:top -->

# 👁️ Vision & Perception

PandaGPT can identify a block under the crosshair or reconstruct a first-person view using resource-pack models and textures. Both work on the server without a client mod.

## Start with a local scan

1. Use `panda vision` to see suggestions. Clicking fills in the chat input.
2. Send `panda scan`, hold still and open chat. Hover over a colored square for the first block hit, position and estimated distance.
3. Each cell in the 15×5 grid represents one ray. Gold means up to 4 blocks, aqua over 4 through 12, purple farther, blue no hit in range and dark gray unknown. With perception enabled, the scan also lists the first local issue ahead and up to three sample-visible entities. Red exclamation marks indicate entities targeting the player.
4. A scan makes no model request and writes no image or long-term location. With perception enabled, follow-up AI queries can read this short-lived observation. Ambient observations and crosshair checks leave the requested scene intact.

## Lenses and views

| Lens | Use | Defaults |
|---|---|---|
| `quick` | Local checks and text answers | 64×36, at most 2,304 rays, up to 48 blocks, 2 s cooldown |
| `normal` | Layouts, buildings and distant targets | 160×90, up to 96 blocks, 10 s cooldown |
| `zoom` | Detail near the crosshair | 3× magnification via denser rays in a narrower field, normal range and cooldown |

Each `look` sends at most one view. `annotated` includes IDs, `clean` keeps the block view free of labels, `spatial` shows first-hit distance and contours, and `text` skips images. The same synthetic scene appears below with badges and with distance coloring from warm yellow through mint and teal to dark purple.

![Annotated view](../../perception-preview.png) ![Spatial view](../../spatial-preview.png)

## Follow up on a scene

| Tool | Use |
|---|---|
| `search_scene` | Filter by screen third, entity or material. Returns up to ten nearest matches. Region direction uses the centroid and distance uses the nearest sampled point. |
| `inspect_pixel` | Use thousandths from `look` or `search_scene`. The top left is (0,0), center (500,500), bottom right (1000,1000). An even grid has no exact center ray. |
| `measure_scene` | Supply one `capture_id` and two IDs such as `#1` and `E2`. Anchors use the first sampled block center or entity box center. Large regions may have anchors far from their edges. |
| `compare_scene` | Compare shared positions and entities visible in both recent requested scans. Leaving the field of view does not prove disappearance. |

All four queries require perception and reuse existing samples. The active cache holds one latest frame and a short change summary for up to `min(max_players, 64)` players. Each frame indexes at most 2,048 block positions. The default TTL is 60 s. Queries check player, world, view, access and invalidations. Comparisons require both sampling times within the TTL.

## Choosing an observation

| Player question | Tool | Scope |
|---|---|---|
| “What block am I pointing at?” | `inspect_target` | One ray from the eyes through the crosshair. A hit returns block state, distance, coordinates, a capture ID and region `#1`. It needs no texture pack and renders or saves no images. |
| “What's that on the left?” “Can I walk forward?” | `look` | Reconstructs the view. With perception enabled, it can include numbered regions, local collision checks and a bounded entity sample. |
| “What changed nearby?” | `recall_surroundings` | Retrieves the latest scene and changes without sampling again. Observations may be stale. |

Vision tools require `pandagpt.use` and `pandagpt.vision`. The crosshair and full scene share the capture limit and the per-tick budgets for rays, cells and time. Both respect the configured range, player view distance and chunk visibility. A ray entering an unsent or unloaded chunk reports an unknown result. The crosshair checks blocks only and leaves the latest scene intact.

![Official textures in a synthetic validation scene, not a server screenshot](../../texture-preview.png)

## 🎯 Reconstructing the view with `look`

```mermaid
flowchart LR
    A["Eye position, facing<br/>configured FOV"] --> B["160×90 perspective rays"]
    B --> C["Only chunks already sent<br/>and still loaded"]
    C --> D["Nearest hit:<br/>distance, face, block state"]
    D --> E["Block model UVs<br/>+ resource-pack PNGs"]
    E --> F["Rendered off-thread<br/>colour / depth / labels"]
    F --> G["🤖 To the model<br/>image + object IDs + entities + space"]
```

| Output | Content |
|---|---|
| `color.png` | Real textures, model UVs, approximate biome tint and face lighting |
| `clean.png` | Color with no badges or boxes |
| `spatial.png` | Color-coded distance, contours and labels |
| `depth.png` | Ray distance in greyscale: near is bright |
| `labels.png` | Material category colours |
| `metadata.json` | Camera, per-pixel distance and object IDs, validity masks, entity and local-space results |

With `save_images` on, only the latest set per player is kept in `captures/<UUID>/`, never served over HTTP.

**Rendering details**: blockstate variants / multipart, model parents and texture references; face UV rotation, model rotation and uvlock; stairs, slabs, log axes and furnace facing use their own models; grass and leaves read colour maps; animated textures use the first frame. Missing models use flagged map colors, grey checkerboard marks inaccessible data, and blue means no hit within range (not proof of sky).

Normal and zoom sample color through up to two layers of ordinary or stained glass, their panes or water. Tinted glass blocks further sampling. Unsent and unloaded chunks provide no backing colors. Set `transparent_layers: 0` to disable. Text models default to quick geometry without PNG encoding or storage. When `textures.fallback` is enabled, unavailable packs yield a marked map-color fallback. Under load new requests cap at 1,024 rays and skip extra layers. Resolution scales down for the ray quota and timeout. Cell and time limits can still interrupt a capture.

### Offline viewer

Download [vision-viewer.html](../../vision-viewer.html) and open the file locally in a browser. The interface is in Chinese. Select `metadata.json` and one or more matching PNGs from `captures/<UUID>/`. Switch layers, hover to inspect block type, region and distance, or click two hits to estimate the straight-line distance between their sampled surfaces.

Metadata from 3.5.0 carries a SHA-256 digest for each PNG. The viewer rejects mismatched images. Older files have no such digest. All files are processed locally. Keep metadata private because it contains coordinates and player information.

### Official textures

On start the plugin **downloads and verifies vanilla textures from Mojang automatically**; see [Installation](Installation.md#textures). You can layer a server resource pack on top:

```yaml
panda:
  vision:
    textures:
      enabled: true
      auto_download: true
      packs:
        - 'assets/vanilla-26.3.zip'   # downloaded automatically
        - 'assets/server-pack.zip'    # your own, overrides earlier packs
      cache_mib: 64
```

## 🔢 Object IDs and `focus_object`

Each capture merges adjacent, connected surfaces of the same kind into **regions** and numbers them (up to 48); interactive blocks such as furnaces and crafting tables keep separate IDs. The image is overlaid with `#ID` labels.

For “point out that furnace on the left”, the agent can verify the target in three steps.

1. Use `look` to obtain a `capture` UUID and the target region, such as `#3`.
2. Call `focus_object(capture_id=<capture UUID>, id=3)`. The server checks the capture, age, world, camera, permissions, chunk and current block state. Region numbers are local to a capture. The tool rejects arbitrary coordinates.
3. With `pandagpt.vision.debug`, the server can queue up to 12 private outline points. Visibility checks and particle and sampling limits determine which points actually appear.

## 🧱 Local space survey

Copies the real collision boxes of the **7×7×7** cells around the player and reports, for 1–3 blocks ahead in left/centre/right columns: headroom, footing, drop height, hazards or unknowns.

- `PASSABLE_LOCAL` only proves a 0.6×1.8 standing space with support in that column, not that a whole route is reachable.
- Building analysis gives "opening candidates" and local air connectivity, which do not prove a building is sealed or airtight.

## 🐺 Entity observation

UUID, type, position, bounding box, item counts and a mob's current target are copied on the main thread, only within a limited radius, in sent and loaded chunks, honouring `player.canSee`. The same camera projection with 3×3 rays per box is compared against block depth, giving `VISIBLE_SAMPLES`, `OCCLUDED_SAMPLES`, `OUTSIDE_FOV` or `UNKNOWN_SAMPLES`. Invisible and untracked entities are skipped. Visible entities get a yellow `E<ID>` box, or coral when targeting the player. Entity textures are omitted.


## ⏱️ Continuous observation and invalidation

- Short-term comparison uses world + block coordinates, so turning your head never reports blocks as "gone".
- Entities are compared by UUID with radial motion from one eye position, so walking forward isn't mistaken for a mob approaching.
- Placing, breaking, interaction, redstone, fluids, fire, explosions or pistons at known coordinates invalidate related observations and memories immediately.
- A block change interrupts sampling only for a previously hit block or copied cell. Movement, turning, world changes, loss of permission and timeouts may also stop a capture.
- A full capture interrupted by a camera or position change gets one early retry per cooldown window. Default tolerances are 0.35 blocks and 3°. Hold the view steady when retrying.

## 📍 Place memory

“Remember this spot” uses `remember_place` with `target=here` for the player's feet. For “remember this furnace”, the agent obtains a target from `inspect_target` or `look`, then passes a name, `target=looking_at`, `capture_id` and `region_id`. The server rechecks the camera, chunk and block state. Missing, stale or changed targets stop the save without substituting the player's position. A manual save reports success only after the file and cache have been updated.

- Saved per player UUID in `memory/<UUID>.json`: world, coordinates, block state, source, recorded and last-verified times, plus goals and notes.
- Each player can keep up to 32 places. Automatically observed blocks are evicted first. If only protected records remain, the oldest one is evicted.
- Sleeping in a bed or using a respawn anchor saves "home" automatically; a home you named takes priority.
- Loads and saves go through a separate bounded I/O queue with atomic replacement; the main thread never touches disk, and corrupt files are never overwritten.
- Other players' inventories and chests are never read, and no full world map is stored.

## 🎯 Goals

“I want an iron pickaxe” can start a goal. “How do I craft one?” calls for a recipe lookup. Goals accept common English and Chinese names and vanilla IDs, such as `iron pickaxe`, `铁镐` and `minecraft:iron_pickaxe`. A BossBar shows the quantity owned and briefly displays ✓ on completion. Mining preparation checks torches, pickaxes and food.

The index covers supported shaped and shapeless crafting recipes registered on the server. Ingredient checks use storage slots only. Goal progress also counts equipped and offhand items. The tools distinguish unrecognised names, absent index entries and checks that ran out of time. When `craftable_now` returns `next_offset`, pass it as `offset` for the next page. Partial results or unfinished checks cannot rule out other matches. Sufficient materials do not guarantee recipe unlocks or plugin approval.

## ⚙️ Parameters

| Setting | Default | Notes |
|---|---|---|
| `vision.width` × `height` | 160×90 | One ray per pixel |
| `vision.vertical_fov` | 70 | The server can't read the client's real FOV |
| `vision.max_distance` | 96 | Also limited by view distance and loaded chunks |
| `vision.max_concurrent_captures` | 2 | Simultaneous captures |
| `vision.timeout_ticks` | 200 | Cancel after this |
| `vision.cooldown_seconds` | 10 | Per-player cooldown for full `look` captures. Crosshair queries leave it unchanged. |
| `perception.observe_seconds` | 30 | Background observation interval |
| `perception.scene_ttl_seconds` | 60 | Observation lifetime |

Scheduling budgets (2 ms, 256 rays, 8192 cells per tick) are covered in [Performance](Performance.md).

## 🚧 Limits

This reconstructs server-side block collision and resource-pack textures. **It is not a client screenshot**: no entity models, special renderers such as chests, shaders, HUD or held items; glass and water colors use bounded estimates while block IDs and depth use the first layer; OptiFine / CTM are unsupported. The server also can't know the client's real FOV, aspect ratio or client-side fake blocks.

<!-- nav:bottom -->
---

<div align="center">

⬅️ [🔔 Proactive Assistant](Proactive-Assistant.md) &nbsp;·&nbsp; [📚 Contents](Home.md) &nbsp;·&nbsp; [✨ Creative Features](Creative-Features.md) ➡️

</div>
<!-- /nav:bottom -->
