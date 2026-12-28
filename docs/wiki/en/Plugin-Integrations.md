<!-- nav:top -->
<div align="right">

🌐 [简体中文](../zh/Plugin-Integrations.md) · **English** · 📖 [README](../../../README.en.md) · 🏠 [Wiki home](Home.md)

</div>
<!-- /nav:top -->

# 🔌 Plugin Integrations

PandaGPT 3.7.0 recognizes **73 optional plugins**. **51 integrations use plugin APIs directly**, including PlaceholderAPI itself. **22 more read fixed fields through specific PlaceholderAPI expansions**. Each plugin counts once. The distribution has 135 built-in skills and 426 tools in total, including features without external dependencies. Availability depends on the backend, configuration, permissions and turn type.

Install chosen plugins and their dependencies on the Paper backend running PandaGPT, restart and check `/pandaadmin integrations`. Proxy-only installations are invisible to the backend. Players can send `panda plugins` to see eligible integrations or `panda tools huskhomes` for examples. Prefix the sample questions with the server’s trigger word.

## Direct API integrations

The first 38 integrations cover economies, progression, regions, maps, connectivity and RPG features. Use the integration ID for configuration and skill requirements. For example, EssentialsX registers as `Essentials` in Bukkit and uses the integration ID `essentials`.

| Plugin | Integration id | What the agent can do | Example |
|---|---|---|---|
| 💰 **Vault** (with EssentialsX, CMI and other economies) | `economy` | Balance, affordability, groups and chat prefix | "Can I afford a diamond sword?" |
| 🧩 **PlaceholderAPI** | `placeholders` | List generic expansions and resolve permitted quest, job and statistics fields | "Did I finish my daily quest?" |
| 🎖️ **LuckPerms** | `ranks` | Groups, inheritance, prefix/suffix, expiry, promotion tracks, permission checks | "How do I reach VIP?" |
| 🛡️ **WorldGuard** | `regions` | Current regions, owner/member, flags, build and PvP | "Is PvP allowed here?" |
| 🏡 **GriefPrevention** | `claims` | Claim owner, trust level, your claims and remaining claim blocks | "How much more can I claim?" |
| 🏰 **Towny** | `towny` | Town and nation, rank, town bank, plot under you and its price | "How much is this plot?" |
| 🗺️ **Lands** | `lands` | Land owner, trust and role, your lands | "Whose land is this?" |
| 🏠 **EssentialsX** | `essentials` | Homes, warps (with coordinates and distance), AFK, mail, mute, jail, /back | "What homes do I have?" |
| 🕵️ **CoreProtect** | `block-history` | Who recently placed or broke a block (needs `pandagpt.blockhistory`) | "Who broke my chest?" |
| ⚔️ **mcMMO** | `mcmmo` | Skill levels, XP to next level, power level | "How far am I from the next Excavation level?" |
| ✨ **AuraSkills** | `auraskills` | Skill levels, stats, mana | "Which stat should I level?" |
| 🧑 **Citizens** | `citizens` | Visible nearby NPC names, IDs, positions and distances, respecting line of sight and PlayerFilter | "Which NPC is nearby?" |
| 🛒 **Shopkeepers** | `shopkeepers` | Visible nearby entity shops; actual offers and enchantments in the caller's active trading UI | "How much is this shop's Mending book?" |
| 📜 **Quests (PikaMug)** | `quests` | Caller-only loaded active quests, stages and native objective counters | "What stage is my quest on?" |
| 🏝️ **BentoBox** | `bentobox` | The caller's islands, protection range and team role; island at the current position | "How big is my island?" |
| 🎨 **ItemsAdder** | `itemsadder` | Own held/equipped custom item ID, description, custom durability and uses | "How many uses does this custom weapon have left?" |
| 🧰 **Oraxen** | `oraxen` | Own held/equipped Oraxen ID, actual name, lore and vanilla damage | "Which custom item am I holding?" |
| ⛏️ **Jobs Reborn** (`Jobs`) | `jobs` | Own profession levels/XP and a catalogue filtered by native join permissions | "How much XP until my next Miner level?" |
| 🌐 **Multiverse-Core 5** (`Multiverse-Core`) | `multiverse` | Visible worlds, native access scope, game mode, PvP, flight and entry fee | "Which worlds are available?" |
| [WorldEdit](Atlas-Plugins.md) | `worldedit` | Selection bounds, edit limit and material estimates | How big is my WorldEdit selection and what is my edit limit? |
| [BlueMap](Atlas-Plugins.md) | `bluemap` | Current world map IDs and own marker | Which BlueMap maps cover this world? |
| [dynmap](Atlas-Plugins.md) | `dynmap` | Own visibility and player info protection | What are my Dynmap privacy settings? |
| [squaremap](Atlas-Plugins.md) | `squaremap` | World rendering and own hidden flag | Is this world on squaremap and am I hidden? |
| [PlotSquared](Atlas-Plugins.md) | `plotsquared` | Current plot, own role and claim ceiling | Which PlotSquared plot am I on and am I a member? |
| [GSit](Atlas-Plugins.md) | `gsit` | Sitting, posing and crawling flags | Am I sitting, posing or crawling through GSit? |
| [LibsDisguises](Atlas-Plugins.md) | `libsdisguises` | Main disguise type and self-view | Check my current LibsDisguises disguise and self view |
| [ViaVersion](Network-Plugins.md) | `viaversion` | Client protocol and supported versions | Which client version does ViaVersion see for me? |
| [Geyser-Spigot](Network-Plugins.md) | `geyser` | Bedrock session and bridge versions | Am I connected through Geyser Bedrock? |
| [floodgate](Network-Plugins.md) | `floodgate` | Input mode and account link flag | What input method does Floodgate detect? |
| [TAB](Network-Plugins.md) | `tab` | Own HUD switches and display group | Check my TAB interface visibility |
| [ProtocolLib](Network-Plugins.md) | `protocollib` | Client and server protocol readings | Compare my client and server protocol with ProtocolLib |
| [voicechat](Network-Plugins.md) | `voicechat` | Voice service and permissions | Check my Simple Voice Chat permissions |
| [PlayerPoints](Gameplay-Plugins.md) | `playerpoints` | Own points and spending budget | What is my PlayerPoints balance? |
| [ExcellentEconomy](Gameplay-Plugins.md) | `excellenteconomy` | Currency list, own balance and exchange quotes | List configured ExcellentEconomy currencies |
| [CMI](Gameplay-Plugins.md) | `cmi` | Own homes and session flags | Which CMI homes do I have? |
| [MythicMobs](Gameplay-Plugins.md) | `mythicmobs` | Visible custom mobs and levels | Which MythicMobs are visible nearby and what levels are they? |
| [MMOItems](Gameplay-Plugins.md) | `mmoitems` | Equipped item recognition and set summary | Identify my held MMOItems item |
| [SuperiorSkyblock2](Gameplay-Plugins.md) | `superiorskyblock` | Own island progress and limits | Check my SuperiorSkyblock2 island progress |

### Regions, social features and items

These 13 plugins provide 31 read-only tools. Players need `pandagpt.use` and `pandagpt.community`. Some queries also check native permissions. Only the online caller can ask. There are no parameters for another player, coordinates or item IDs. See [per-tool permissions, cache behavior and API limits](Community-Plugins.md).

| Plugin | Integration ID | Tools | Scope | Example |
|---|---|---|---|---|
| [HuskClaims](Community-Plugins.md) | `huskclaims` | 2 | Current claim type, ownership and available claim blocks | Is this a HuskClaims child claim and do I own it? |
| [HuskHomes](Community-Plugins.md) | `huskhomes` | 2 | Home limit, free allowance and teleport warm-up | How many HuskHomes homes can I set, free or public? |
| [HuskTowns](Community-Plugins.md) | `husktowns` | 3 | Current town plot, own role and chat or claim preferences | Which HuskTowns plot is here and am I a plot manager? |
| [Residence](Community-Plugins.md) | `residence` | 3 | Local residence, charged dimensions and rental or sale status | Which Residence am I in and do I own it? |
| [GriefDefender](Community-Plugins.md) | `griefdefender` | 2 | Current claim type, balance and accrued claim blocks | Is this a wilderness or subdivision in GriefDefender? |
| [AdvancedRegionMarket](Community-Plugins.md) | `advancedregionmarket` | 2 | Local offer type, member and subregion limits | What is the AdvancedRegionMarket offer and price per period here? |
| [Parties](Community-Plugins.md) | `parties` | 2 | Party capacity and leveling progress | Is my Parties team full and how many members does it have? |
| [MarriageMaster](Community-Plugins.md) | `marriagemaster` | 2 | Own relationship status, sharing and chat preferences | What is my in-game MarriageMaster marriage status? |
| [UltraCosmetics](Community-Plugins.md) | `ultracosmetics` | 3 | Cosmetic slots, gadget settings and chest keys | Which UltraCosmetics categories do I currently have equipped? |
| [Minepacks](Community-Plugins.md) | `minepacks` | 2 | World access mode and cached backpack capacity | What is the Minepacks access mode in this world? |
| [Slimefun](Community-Plugins.md) | `slimefun` | 3 | Held custom item, research status and enchantment compatibility | What are the Slimefun ID and recipe type of my held item? |
| [BreweryX](Community-Plugins.md) | `breweryx` | 3 | Held brew sealing and distillation, own intoxication | Is my held bottle a sealed BreweryX brew? |
| [Bolt](Community-Plugins.md) | `bolt` | 2 | Lock state of the block underfoot or current vehicle | Is the block under my feet protectable or already locked by Bolt? |

## Integrations using specific PlaceholderAPI expansions

The following 22 plugins provide 53 read-only tools. Enable both the target plugin and PlaceholderAPI on the same backend, keep the `placeholders` integration enabled and confirm the identifier with `/papi list`. Use one matching expansion, bundled or installed separately. Players need `pandagpt.use` and `pandagpt.pluginstats`. Queries run only in player-initiated conversations and return the caller’s data or server totals. See [expansion fields and calculations](Expansion-Plugins.md).

| Bukkit plugin name | Integration ID | Expansion ID | Tools | Scope | Example |
|---|---|---|---|---|---|
| [AdvancedAchievements](Expansion-Plugins.md) | `advancedachievements` | `aach` | 3 | Achievement progress, crafting and travel milestones | How many AdvancedAchievements do I still need? |
| [ajParkour](Expansion-Plugins.md) | `ajparkour` | `ajpk` | 2 | Random parkour records and current participation | How far am I from a new ajParkour personal best? |
| [AlonsoLevels](Expansion-Plugins.md) | `alonsolevels` | `alonsolevels` | 2 | Level and XP remaining | Show my AlonsoLevels level and experience |
| [Autorank](Expansion-Plugins.md) | `autorank` | `autorank` | 1 | Current and available promotion paths | Show my active, eligible and completed Autorank paths |
| [BasicQuests](Expansion-Plugins.md) | `basicquests` | `bquests` | 2 | Quest queue and first objective remainder | How many BasicQuests are in my queue and how many have I finished? |
| [BeautyQuests](Expansion-Plugins.md) | `beautyquests` | `beautyquests` | 2 | Quest coverage, active quests and repeat completions | What fraction of BeautyQuests have I completed, and how many are active? |
| [BedWars1058](Expansion-Plugins.md) | `bedwars1058` | `bw1058` | 4 | Win rate, final kills, beds broken and arena load | What is my BedWars1058 win percentage across games played? |
| [CombatLogX](Expansion-Plugins.md) | `combatlogx` | `combatlogx` | 2 | Combat tag, countdown and logout penalties | How long does my CombatLogX combat tag have left? |
| [DeluxeCombat](Expansion-Plugins.md) | `deluxecombat` | `deluxecombat` | 3 | Rank, kill ratio and streak | Show my DeluxeCombat rating and rank |
| [DungeonsXL](Expansion-Plugins.md) | `dungeonsxl` | `dxl` | 2 | Dungeon group size and instance load | How many players are in my DungeonsXL group, game and floor? |
| [MobHunting](Expansion-Plugins.md) | `mobhunting` | `mobhunting` | 2 | Hunting records and bag spending estimates | What are my MobHunting kills and last published rank? |
| [MyPet](Expansion-Plugins.md) | `mypet` | `mypet` | 2 | Pet growth, health and hunger | Check my active MyPet species, level and XP |
| [Parkour](Expansion-Plugins.md) | `parkour` | `parkour` | 3 | Course progress, checkpoints and Parkoin budget | How many Parkour courses have I yet to finish? |
| [PvPManager](Expansion-Plugins.md) | `pvpmanager` | `pvpmanager` | 3 | Combat timer, toggle cooldown and protection | How long until my PvPManager combat tag expires? |
| [Rankup](Expansion-Plugins.md) | `rankup` | `rankup` | 2 | Rank and prestige funding requirements | How much money do I still need for my next Rankup rank? |
| [ScreamingBedWars](Expansion-Plugins.md) | `screamingbedwars` | `bedwars` | 3 | Arena capacity, player record and beds per game | How many nominal slots are free across ScreamingBedWars arenas? |
| [Statz](Expansion-Plugins.md) | `statz` | `statz` | 3 | Building, production and combat history | Compare my placed and broken block counts in Statz |
| [TNTRun_reloaded](Expansion-Plugins.md) | `tntrun` | `tntrun` | 3 | Match record, mode distribution and double jumps | Check my TNTRun wins, losses and game win rate |
| [VotingPlugin](Expansion-Plugins.md) | `votingplugin` | `votingplugin` | 3 | Votes, streaks and reward point budget | Compare my VotingPlugin current and prior month totals with lifetime votes |
| [MineChess](Expansion-Plugins.md) | `minechess` | `minechess` | 1 | Wins, losses, draws and match score | Compute my MineChess score percentage with half a point per draw |
| [spark](Expansion-Plugins.md) | `spark` | `spark` | 2 | TPS trends and tick duration | Compare spark TPS over 5 seconds, a minute and 15 minutes |
| [Plan](Expansion-Plugins.md) | `plan` | `plan` | 3 | Activity percentage, ping trend and session lengths | What percentage of my Plan active plus AFK time was active? |

## Integration diagnostics and acceptance

Run `/pandaadmin integrations` from the console or chat, then `/pandaadmin integrations Alex` for an online non-operator. The header counts adapters that passed the last detection, including ones whose skills were disabled separately. Diagnostics check detection and eligibility without fetching balances, inventory contents or map coordinates.

| Status | Meaning and next step |
|---|---|
| `Absent` / `plugin disabled` | Missing or disabled on this backend. Check the registered Bukkit name, dependencies and startup logs |
| `disabled by config` | Check the ID in `panda.integrations.disabled`. The suffix `(placeholders)` means the bridge itself is disabled |
| `requires PlaceholderAPI` | The target plugin is present. Enable PlaceholderAPI on this backend |
| `expansion unavailable or API mismatch` | Compare the expansion ID above with `/papi list` and check startup warnings. If registration finished late, run `/pandaadmin reload` once it is ready |
| `API mismatch` | Check the plugin version, services and public API signatures against the linked guides. Matching a plugin name alone cannot establish compatibility |
| `reload required` / `skill disabled` | The former indicates an enabled plugin absent from the last detection. For the latter, check `panda.agent.disabled_skills` and local overrides. Reload for config changes and restart for changed JARs |
| `Blocked: pandagpt.use` / `no eligible tools` | Check basic access, [additional permissions](Permissions-and-Admin.md), native requirements and denied placeholder fragments. Cross-check with `/pandaadmin status Alex` |
| `skill tools` / `available` | Global skill declarations or tools available to that player. Results still depend on live conditions and loaded data |

**Acceptance test**　Use a non-operator account to send `panda tools bedwars1058`. Select the win-rate example and send it. Compare wins and games with the in-game stats panel. Revoke `pandagpt.pluginstats` and search again to confirm that the dedicated tools disappear. Disabling or replacing a plugin invalidates its old bindings. Treat missing readings as unknown, never zero. Tool results can reach the selected model provider. Review your server’s privacy rules before granting access.

- [Maps, plots and character state](Atlas-Plugins.md) covers 7 integrations, 10 tools and a reproducible WorldEdit cabin estimate.
- [Client compatibility, HUD and voice](Network-Plugins.md) covers 6 integrations, 10 tools and proxy placement.
- [Economy, homes and RPG](Gameplay-Plugins.md) covers 6 integrations, 12 tools, caching, timeouts, exchange quotes and permissions.

## Scope and permissions from Citizens to Multiverse

- **Citizens** reads spawned entities from the default NPC registry within 1–32 blocks, inspecting at most 256 nearby entities and returning 12 NPCs. World, visibility, line-of-sight and native PlayerFilter checks apply. Results do not prove interaction eligibility.
- **Shopkeepers** requires `shopkeeper.trade` and any native admin-shop trade permission. Nearby discovery covers entity shops, not sign/block/virtual shops. Offers are read only from the caller's already-open valid active trading session and actual MerchantInventory, including adjusted prices and enchantments. No shop opening, stock-container reads or trades occur.
- **Quests** supports the PikaMug Quests 5.x API and requires `quests.quest`. It reads existing records, scans at most 2048 loaded questers, and returns up to 10 quests with 24 objectives each. Missing data is unknown. Native counters do not include every location/custom/wait condition; `/quest` remains authoritative for full descriptions.
- **BentoBox** reads core island data, checking each game mode's `<prefix>island.info` permission. UUID-scoped personal lookup may hydrate the caller's cold native cache; at most 128 personal records are inspected and 12 shown. Visitor output hides centers and member identities. BSkyBlock/AOneBlock core data is supported; Level, Challenges and OneBlock-specific phases are not included.
- **ItemsAdder / Oraxen** identify only the caller's mainhand, offhand or four armor slots, passing a cloned stack to the API. ItemsAdder returns its namespaced ID; Oraxen keeps its actual item ID. Names/lore are bounded. No item granting, creation or resource-pack reloads occur.
- **Jobs Reborn** (`Jobs`) progress requires `jobs.command.stats`; the catalogue requires `jobs.command.browse`, plus both `jobs.use` and `jobs.join.<lowercase job>` for each entry. Only the caller's cached profile is read. Catalogue scans are limited to 256 entries and 32 results. Join permission does not prove other limits, cooldowns or payout requirements.
- **Multiverse-Core 5** listing requires `multiverse.core.list.worlds`; current-world settings require `multiverse.core.info`. Native access enforcement/permissions, hidden flags and destination-world source blacklists are honored. Up to 256 worlds are inspected and 32 returned. No worlds/chunks are loaded; unloaded spawn positions are withheld. World settings do not override other plugins or guarantee teleport eligibility.

New adapters verify fixed public API signatures through the installed plugin's ClassLoader. Missing classes/methods or incompatible return types disable the adapter with a warning; runtime failures return explicit errors. All new tools are independent reads under the bounded concurrency policy. Unit tests and upstream API checks cover these contracts; live Paper testing with all vendor plugins has not been performed.

API references: [Citizens](https://wiki.citizensnpcs.co/API), [Shopkeepers](https://github.com/Shopkeepers/Shopkeepers/tree/master/modules/api), [Quests](https://github.com/PikaMug/Quests/tree/master/api), [BentoBox](https://docs.bentobox.world/en/latest/BentoBox/Developer-Documentation/), [ItemsAdder](https://lonedev6.github.io/API-ItemsAdder/dev/lone/itemsadder/api/CustomStack.html), [Oraxen](https://docs.oraxen.com/developers/api), [Jobs](https://github.com/Zrips/Jobs/wiki/API), [Multiverse](https://mvplugins.org/core/developers/developer-api-starter/).

## Plugins without a dedicated adapter

For an unsupported plugin, first confirm that it publishes PlaceholderAPI fields. Use `list_placeholder_expansions` to check registered generic identifiers (managed prefixes are omitted), then follow the expansion documentation with `resolve_placeholders`. Each call accepts up to 20 distinct tokens. An unresolved token is reported as `[not registered]`. The generic resolver rejects the 22 managed expansion prefixes above. Their fields must go through dedicated tools.

Use `server_plugins` to check installed plugins, `list_server_commands` for commands available to the player or `search_server_knowledge` to find the owner’s notes in `knowledge.md`. Those sources explain gameplay but cannot establish current balances or progress.

## Design principles

| Principle | Detail |
|---|---|
| 🔒 **Read-only** | Integrations read only the asking player's data or public information |
| ✋ **State changes need confirmation** | Payments, teleports and claims go through [command proposals](Command-Proposals.md) the player confirms |
| 🧩 **Lazy loading** | Adapters load by class name, touching a plugin's API only when it is enabled |
| 🩹 **Version mismatches don't crash** | A failing adapter logs a warning and is skipped; startup continues |
| 📦 **No bundled plugin code** | Existing compile APIs stay provided; new adapters use validated public native reflection. Vendor code comes from the installed plugin |

## Configuration

```yaml
panda:
  integrations:
    disabled: []                  # e.g. [economy, block-history]
    placeholder_denylist: ['ip', 'address', 'password', 'token', 'email', 'uuid']
    block_history_days: 7         # how far back CoreProtect queries go
```

- `disabled` accepts the 73 integration IDs above. Use `bedwars1058` for one integration or `placeholders` to disable both the generic resolver and all 22 specialized expansion integrations. Preserve existing disabled entries.
- `placeholder_denylist` checks the full token for case-insensitive substrings. The generic resolver blocks individual matches. A dedicated tool becomes unavailable if any required token matches. The configured list replaces the defaults, so retain existing privacy fragments when adding entries.
- `block_history_days` accepts 1–90 days. CoreProtect runs lookups off the main thread and requires `pandagpt.blockhistory` (OP by default).
- See [Configuration](Configuration.md#integrations) for examples. Hiding a skill through `disabled_skills` still allows other enabled skills to declare the same tool.

## Making a skill depend on a plugin

Custom skills can declare `requires` and stay hidden until the plugin is present:

```markdown
---
name: shop-guide
description: How to use this server's shop plugin and common prices.
tools: resolve_placeholders, search_server_knowledge
requires: placeholders, ShopGUIPlus
---
```

Every entry in `requires` must be available. Use a lowercase integration ID from the tables to require successful adapter detection. Other entries are checked as enabled Bukkit plugin names. For expansion data, use the integration ID, for example `requires: bedwars1058`, and declare the corresponding dedicated tool in `tools`.

<!-- nav:bottom -->
---

<div align="center">

⬅️ [✨ Creative Features](Creative-Features.md) &nbsp;·&nbsp; [📚 Contents](Home.md) &nbsp;·&nbsp; [⚡ Command Proposals](Command-Proposals.md) ➡️

</div>
<!-- /nav:bottom -->
