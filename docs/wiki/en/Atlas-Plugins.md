<!-- nav:top -->
<div align="right">

🌐 [简体中文](../zh/Atlas-Plugins.md) · **English** · 📖 [README](../../../README.en.md) · 🏠 [Wiki home](Home.md)

</div>
<!-- /nav:top -->

# Selections, maps, plots and character state

Ask “How large is my selection?” Then hold stone bricks and ask “How many more for a hollow shell?” The two reads use the existing WorldEdit selection and the caller’s inventory. They never open an edit session, load a clipboard or issue `//set`.

## Setup and access

Install each desired plugin and its dependencies on the same Paper server. Restart and run `/pandaadmin integrations PlayerName`. All ten queries require an online caller with `pandagpt.use` and accept no arguments. WorldEdit additionally requires `worldedit.selection.pos`. All three web map integrations require `pandagpt.maps`, granted to OPs by default. Grant it only to players allowed to see map IDs and privacy settings.

| Integration ID | Tool | Result and boundary |
|---|---|---|
| `worldedit` | `worldedit_selection` | A loaded, complete selection in this world. Returns min/max, inclusive bounding dimensions and volume, cuboid flag and raw session change limit. Non-cuboids report the bounding box only. Do not interpret negative limits as block counts |
| `worldedit` | `worldedit_materials` | Floor, four walls, shell and solid costs for a cuboid. Counts the held material in the hotbar and main storage and gives shell and solid deficits |
| `bluemap` | `bluemap_world` | Up to 12 map IDs for this world, each capped at 128 characters. `more` flags truncation. Distinguishes an unmatched world from an unavailable API |
| `bluemap` | `bluemap_visibility` | Own player-marker setting. Web service availability, map permissions and filters still apply |
| `dynmap` | `dynmap_privacy` | Own visibility flag and global player info protection. Does not predict what a given visitor sees |
| `squaremap` | `squaremap_status` | Whether this world is enabled and whether the player manager hides the caller |
| `plotsquared` | `plotsquared_here` | Plot presence, ID, merged flag, own ownership and current added status. Omits member lists. Protection plugins decide build rights |
| `plotsquared` | `plotsquared_limit` | The contextual claim ceiling. Calculating remaining claims also requires an existing plot count |
| `gsit` | `gsit_pose` | GSit’s sitting, posing and crawling flags for the caller |
| `libsdisguises` | `disguise_status` | Own main disguise type and self-view flag, or absence of a main disguise. Excludes other players and observer-specific disguises |

## Reproducible cabin estimate

1. On a test server, select a cuboid from `(0,64,0)` to `(4,67,5)`. Ask `panda how big is my WorldEdit selection?` Expect 5 × 4 × 6 or 120 positions.
2. Hold stone bricks with 64 total in main storage including the hotbar. Ask `panda can I afford a hollow shell with this block?` Expect 30 for the floor, 18 per wall layer for 72 wall blocks, 96 for a shell and 120 for solid. Deficits are 32 and 56.
3. Switch to a non-cuboid or hold a sword. The material estimate should be unavailable. No query changes blocks, selection or inventory.

For width, height and depth `x, y, z` let `i = max(x−2,0) × max(z−2,0)`. Shell cost is `xyz − i × max(y−2,0)`, including thin cuboids. The estimate assumes one block per empty position. It ignores existing construction, item metadata and multi-block placement rules.

## API references and troubleshooting

WorldEdit compiles against Bukkit API 7.4.5. The other adapters check public methods on the installed plugin. The spelling `Visbility` follows dynmap’s API. BlueMap’s WebApp API can change. Check startup warnings and restart after replacing an incompatible plugin. If detection succeeds but a query yields no data, verify map initialization, the selection world and player readiness.

| Upstream reference | API surface |
|---|---|
| [WorldEdit](https://worldedit.enginehub.org/en/latest/api/examples/local-sessions/) | `SessionManager.getIfPresent`, `LocalSession.getSelection`, `getBlockChangeLimit` |
| [BlueMap](https://github.com/BlueMap-Minecraft/BlueMapAPI/blob/master/src/main/java/de/bluecolored/bluemap/api/BlueMapAPI.java) | `getInstance`, `getWorld(Object)`, `BlueMapWorld.getMaps`, [WebApp.getPlayerVisibility](https://github.com/BlueMap-Minecraft/BlueMapAPI/blob/master/src/main/java/de/bluecolored/bluemap/api/WebApp.java) |
| [dynmap](https://github.com/webbukkit/dynmap/blob/master/DynmapCoreAPI/src/main/java/org/dynmap/DynmapCommonAPI.java) | `getPlayerVisbility(String)`, `testIfPlayerInfoProtected` |
| [squaremap](https://github.com/jpenilla/squaremap/wiki/API-Basics) | `BukkitAdapter.worldIdentifier`, `getWorldIfEnabled`, `playerManager().hidden` |
| [PlotSquared](https://github.com/IntellectualSites/PlotSquared/blob/main/Core/src/main/java/com/plotsquared/core/player/PlotPlayer.java) | `PlotPlayer.from`, `getCurrentPlot`, `getAllowedPlots`, `isOwner`, `isAdded` |
| [GSit](https://github.com/Gecolay/GSit/blob/main/core/src/main/java/dev/geco/gsit/api/GSitAPI.java) | `isEntitySitting`, `isPlayerPosing`, `isPlayerCrawling` |
| [LibsDisguises](https://github.com/libraryaddict/LibsDisguises/blob/master/plugin/src/main/java/me/libraryaddict/disguise/DisguiseAPI.java) | `getDisguise(Entity)`, `isSelfDisguised(Player)` |

[Plugin integrations](Plugin-Integrations.md) · [Tool reference](Tool-Reference.md)
