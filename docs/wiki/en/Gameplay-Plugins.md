<!-- nav:top -->
<div align="right">

🌐 [简体中文](../zh/Gameplay-Plugins.md) · **English** · 📖 [README](../../../README.en.md) · 🏠 [Wiki home](Home.md)

</div>
<!-- /nav:top -->

# Economy, islands and RPG plugins

These six optional integrations provide 12 read-only tools. Players can check how many items they can afford with points, look up island limits or identify their equipped MMOItems. The adapters call the plugins directly, without console commands or PlaceholderAPI expressions.

## Setup and acceptance checks

1. Install the desired plugins and their dependencies following the upstream instructions. Restart the server. PandaGPT checks each Bukkit plugin name and public API signature separately. The reference builds below identify the interfaces used. Each plugin must also run successfully on your Paper and Java versions.
2. Give a test account `pandagpt.use` and check the specific permissions below. Start with a regular player account. Review the full scope of native permissions before granting them, particularly CMI commands that may expose administrative features.
3. Run `/pandaadmin status <online-player>` to see available tools and reasons for filtering. Ask one of the sample questions using your server’s trigger word and compare the answer with the same account’s data in the upstream plugin.
4. To disable a whole integration, add its ID to `panda.integrations.disabled`, for example `[playerpoints, cmi]`. To disable just the bundled skill, use the same ID in `panda.agent.disabled_skills`. Skills live in `plugins/PandaGPT/skills/<id>.md`. Apply changes with `/pandaadmin reload`. Custom skills can still reference the same tools.

| Bukkit name | Integration ID | Reference APIs and versions |
|---|---|---|
| PlayerPoints | `playerpoints` | [3.3.5](https://modrinth.com/plugin/playerpoints/version/Jgohk2ua) · [Balance and cache](https://github.com/Rosewood-Development/PlayerPoints/blob/master/src/main/java/org/black_ixx/playerpoints/manager/DataManager.java) |
| ExcellentEconomy | `excellenteconomy` | [2.8 series](https://github.com/nulli0n/ExcellentEconomy/blob/master/build.gradle.kts) · [Account provider](https://github.com/nulli0n/ExcellentEconomy/blob/master/src/main/java/su/nightexpress/excellenteconomy/ExcellentEconomyProvider.java) · [Currency rules](https://github.com/nulli0n/ExcellentEconomy/blob/master/src/main/java/su/nightexpress/excellenteconomy/api/currency/ExcellentCurrency.java) |
| CMI | `cmi` | [API 9.8.6.4](https://github.com/Zrips/CMI-API/blob/master/pom.xml) · [CMIUser](https://github.com/Zrips/CMI-API/blob/master/src/com/Zrips/CMI/Containers/CMIUser.java) |
| SuperiorSkyblock2 | `superiorskyblock` | [2026.4 development branch](https://github.com/BG-Software-LLC/SuperiorSkyblock2/blob/dev/build.gradle) · [API 19](https://github.com/BG-Software-LLC/SuperiorSkyblock2/blob/dev/API/src/main/java/com/bgsoftware/superiorskyblock/api/SuperiorSkyblockAPI.java) · [Island](https://github.com/BG-Software-LLC/SuperiorSkyblock2/blob/dev/API/src/main/java/com/bgsoftware/superiorskyblock/api/island/Island.java) |
| MythicMobs | `mythicmobs` | [5.14.0](https://modrinth.com/plugin/mythicmobs/version/ionz4v5c) · [MythicBukkit API](https://wiki.mythiccraft.io/mythicmobs/API) |
| MMOItems | `mmoitems` | [6.10.1-SNAPSHOT, build 70](https://nexus.phoenixdevt.fr/repository/maven-public/net/Indyuce/MMOItems-API/6.10.1-SNAPSHOT/maven-metadata.xml) · [MMOItems API](https://gitlab.com/phoenix-dvpmt/mmoitems/-/blob/master/MMOItems-API/src/main/java/net/Indyuce/mmoitems/MMOItems.java) |

**Data scope** — Each call checks that the requester is online, has the permissions and is using the currently enabled plugin instance. All tools reject extra fields, including player names, UUIDs and island selectors. Results can reach the configured model as part of the conversation, including home names, account balances, item lore and internal mob IDs. Review [privacy and security](Privacy-and-Security.md) before enabling access.

## PlayerPoints

Both tools require [`playerpoints.me`](https://github.com/Rosewood-Development/PlayerPoints/blob/master/src/main/resources/plugin.yml).

| Tool | Parameters and result | Example |
|---|---|---|
| `playerpoints_balance` | No parameters. Returns the player’s current points | panda How many PlayerPoints do I have? |
| `playerpoints_budget` | `price` is an integer from 1 to 1,000,000,000 per item. Optional `quantity` is an integer from 1 to 1,000,000, default 1. Returns total cost, shortfall and maximum affordable quantity | panda Keys cost 120 points each. How many more PlayerPoints do I need for three? |

With a balance of 250, three keys would cost 360, leaving a shortfall of 110. The player can afford two. The calculation uses the supplied price. It skips shop stock and discounts and never places an order.

Upstream `look(UUID)` can access a database synchronously on a cache miss. The adapter runs it on a virtual thread, allows up to four concurrent lookups and waits up to three seconds. It rechecks the session and access on the server thread before returning the result. A timeout discards the result while the underlying query may still be finishing. Check the PlayerPoints data source and cache if an unexpected zero appears.

## ExcellentEconomy

All three tools require `excellenteconomy.command.currency.balance` and the plugin’s `hasPermission(player)` check for each currency involved. Quotes also require `excellenteconomy.command.currency.exchange`. The adapter loads under `ExcellentEconomy`. Servers on older CoinsEngine releases should consult the [official migration guide](https://nightexpressdev.com/excellenteconomy/upgrade-guide/).

| Tool | Parameters and result | Example |
|---|---|---|
| `excellent_currencies` | No parameters. Checks up to 128 currencies and lists up to 20 accessible IDs, names, symbols and decimal flags | panda Which ExcellentEconomy currencies can I use and which accept decimals? |
| `excellent_balance` | `currency` is an accessible currency ID up to 80 characters. Returns the player’s cached balance | panda What is my ExcellentEconomy gold balance? |
| `excellent_exchange_quote` | `from` and `to` are distinct accessible currency IDs up to 80 characters each. `amount` is a positive source amount up to 1,000,000,000 | panda How much silver would I get for 10.8 gold in ExcellentEconomy? Would I exceed the cap? |

Use the catalog first and replace `gold` and `silver` with your server’s IDs. The quote checks whether operations and the chosen exchange direction are available. It uses upstream rules for `rounded_cost`, `expected_payout`, `source_shortfall` and `within_target_limit`. A quote never debits funds, locks in a rate or reserves capacity. Account reads use only `getCachedUserData(UUID)` and report unavailable while the profile is loading.

## CMI homes and status

The adapter looks up the current UUID in the loaded user map and skips offline profiles. See [CMI permissions](https://www.zrips.net/cmi/permissions/).

| Tool | Permission | Parameters and result | Example |
|---|---|---|---|
| `cmi_homes` | `cmi.command.homes` | No parameters. Returns the home count and up to 24 names. Omits coordinates and never teleports | panda What are the names of my CMI homes? |
| `cmi_status` | `cmi.command.info` | No parameters. Returns four flags for AFK, flight, mute and jail. Omits reasons and staff details | panda Does CMI think I am AFK? |

## SuperiorSkyblock2

Both tools require `superior.island.show`. They use `getPlayer(Player).getIsland()` to select the player’s own island, even when visiting another one. If the player has no island, they say so explicitly. They skip the bank, member identities and visitor records.

| Tool | Parameters and result | Example |
|---|---|---|
| `superior_island` | No parameters. Returns island name, current level, visitor lock and rating count | panda What level is my SuperiorSkyblock2 island and is it locked to visitors? |
| `superior_limits` | No parameters. Returns island radii with and without the build-outside setting, plus team, co-op and warp limits | panda What is my island radius and how many team members and co-op players does it allow? |

A value of `-1` for any of the three count limits means unlimited. Calculating free slots would also require current usage. Radii are in blocks. Building at a given location also depends on island permissions and protection rules.

## MythicMobs

`mythicmobs_nearby` requires `pandagpt.mythicmobs`, granted to operators by default. Optional `radius` is an integer from 1 to 16 blocks, default 12, measured from eye to eye.

> panda Which MythicMobs are within eight blocks? List their names and levels in order of distance.

The scan considers living, non-player entities in the same world. They must be tracked by the client, visible to the player, free of invisibility and within line of sight. Chunks in the rectangle between both positions must be loaded and sent to the player. The scan includes every direction, so a mob behind the player can appear. It selects up to 24 living entities from the first 128 candidates and sorts up to eight matches by distance. Each result includes an internal ID, display name, level and distance. An empty result cannot establish safety. Spawn points, drops and skill definitions stay private.

## MMOItems

Both tools require `pandagpt.mmoitems`, granted to operators by default. They inspect equipment copies with `getTypeName(ItemStack)` and `getID(ItemStack)` and omit raw tags.

| Tool | Parameters and result | Example |
|---|---|---|
| `mmoitems_equipment` | No parameters. Reports `type:id`, `empty` or `unidentified` for both hands and all four armor slots | panda Which of my equipped items come from MMOItems? |
| `mmoitems_item` | Optional `slot` defaults to `mainhand`. For identified items, reports type, ID, material, count, available names, up to six lore lines and vanilla damage where applicable | panda Show the MMOItems ID and description of my off-hand item. |

Accepted slots are `mainhand`, `offhand`, `helmet`, `chestplate`, `leggings` and `boots`. `unidentified` means the adapter could not read both type and ID. Check extra accessory slots, set bonuses and custom durability in the upstream interface.

## Troubleshooting

| Symptom | Checks |
|---|---|
| Tool missing from the registry | Check upstream dependencies, enable logs, Bukkit name and API version. Restart fully after replacing a plugin. Check disabled IDs and skill `requires` entries |
| Works only for operators | Run `/pandaadmin status <online-player>` for the affected player. Check the base permission, native nodes and currency access individually. Keep operator access restricted |
| Result contains `partial=true` | A scan or output limit was reached. Reduce the mob radius or use the native plugin interface for a complete currency or home list |
| Unavailable data or expired session | Wait for login data to load, check storage latency and plugin state, then retry. The balance or home count remains unknown |
| Quote rejected | Check the currency IDs, exchange direction, operation settings and minimum effective amount. Amounts rounded down to zero are rejected |

<!-- nav:bottom -->
---

<div align="center">

[🔌 Plugin integrations](Plugin-Integrations.md) &nbsp;·&nbsp; [📚 Contents](Home.md) &nbsp;·&nbsp; [🧩 Skills and prompts](Skills-and-Prompts.md)

</div>
<!-- /nav:bottom -->
