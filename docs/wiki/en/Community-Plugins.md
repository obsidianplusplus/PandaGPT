<!-- nav:top -->
<div align="right">

🌐 [简体中文](../zh/Community-Plugins.md) · **English** · 📖 [README](../../../README.en.md) · 🏠 [Wiki home](Home.md)

</div>
<!-- /nav:top -->

# Regions, social tools, extra storage and custom items

These **13 optional integrations add 31 read-only tools** for the caller’s character, main hand, current vehicle or present location. All method bindings are server-defined. A model cannot select another player, arbitrary coordinates, an item ID, a class or a method.

## Installation and permissions

1. Install the desired plugins and their dependencies on the same Paper backend as PandaGPT. Verify that each version can start on that backend, then restart. Each integration stands alone.
2. Retain `pandagpt.use` and grant `pandagpt.community` to specific accounts. It defaults to OP. Additional native permissions appear below. `—` indicates no extra fixed node. Live world and profile conditions still apply. Test with an ordinary account.
3. Run `/pandaadmin integrations Alex` for an online test account. Players can try `panda plugins` or `panda tools HuskHomes` for eligible examples. Only player-initiated conversations can use these endpoints. Automatic suggestions cannot call them.
4. Add the ID to `panda.integrations.disabled` to disable an adapter. Use `panda.agent.disabled_skills` to disable only its skill. Merge with existing entries and use `/pandaadmin reload` after changing settings. This example disables marriage and brewing reads.

```yaml
panda:
  integrations:
    disabled: [marriagemaster, breweryx]
```

Results can be sent to the server’s selected model provider. Enable only integrations compatible with local privacy rules. Each call checks the plugin instance, current player, online state and permissions again. Responses omit player names, UUIDs, chat content, backpack item lists and rosters. Treat player-defined town and residence names as untrusted text.

## API contracts and limitations

The links pin the inspected upstream sources. Each integration shares its ID with its built-in skill. All tools take an empty object `{}`. Incompatible public method signatures skip that adapter with a startup warning.

### HuskClaims · `huskclaims`

[BukkitHuskClaimsAPI](https://github.com/WiIIiam278/HuskClaims/blob/00aef85a3f8a5dea447b5d64178bd0c8debbf84b/bukkit/src/main/java/net/william278/huskclaims/api/BukkitHuskClaimsAPI.java) · [HuskClaimsAPI](https://github.com/WiIIiam278/HuskClaims/blob/00aef85a3f8a5dea447b5d64178bd0c8debbf84b/common/src/main/java/net/william278/huskclaims/api/HuskClaimsAPI.java) · [Claim](https://github.com/WiIIiam278/HuskClaims/blob/00aef85a3f8a5dea447b5d64178bd0c8debbf84b/common/src/main/java/net/william278/huskclaims/claim/Claim.java)

| Tool ID | Additional permission | Output and boundary | Example |
|---|---|---|---|
| `huskclaims_here` | `huskclaims.command.claimslist` | Checks the exact claim underfoot. Distinguishes an unsupported world, absence, child and admin claims and own ownership. No build decision. | panda Is this a HuskClaims child claim and do I own it? |
| `huskclaims_blocks` | `huskclaims.command.claimblocks` | Reports the online caller’s cached claim block balance. Shape, minimum-size rules and available land can still limit a claim. | panda How many HuskClaims blocks do I have? |

### HuskHomes · `huskhomes`

[HuskHomesAPI](https://github.com/WiIIiam278/HuskHomes/blob/deda09a635648f0dd891cc61d892839c88f08295/bukkit/src/main/java/net/william278/huskhomes/api/HuskHomesAPI.java) · [BaseHuskHomesAPI](https://github.com/WiIIiam278/HuskHomes/blob/deda09a635648f0dd891cc61d892839c88f08295/common/src/main/java/net/william278/huskhomes/api/BaseHuskHomesAPI.java)

| Tool ID | Additional permission | Output and boundary | Example |
|---|---|---|---|
| `huskhomes_limits` | `huskhomes.command.sethome` | Reports total, free and public home limits. The limits overlap. Remaining slots also require an existing home count. | panda How many HuskHomes homes can I set, free or public? |
| `huskhomes_warmup` | `huskhomes.command.home` | Checks whether a teleport is warming up. No destination, cooldown or countdown. A false result cannot confirm arrival. | panda Am I warming up for a HuskHomes teleport? |

### HuskTowns · `husktowns`

[BukkitHuskTownsAPI](https://github.com/WiIIiam278/HuskTowns/blob/75becf7a2766a1423dade3a1d838f748fa7b7ddf/bukkit/src/main/java/net/william278/husktowns/api/BukkitHuskTownsAPI.java) · [TownClaim](https://github.com/WiIIiam278/HuskTowns/blob/75becf7a2766a1423dade3a1d838f748fa7b7ddf/common/src/main/java/net/william278/husktowns/claim/TownClaim.java) · [Claim](https://github.com/WiIIiam278/HuskTowns/blob/75becf7a2766a1423dade3a1d838f748fa7b7ddf/common/src/main/java/net/william278/husktowns/claim/Claim.java)

| Tool ID | Additional permission | Output and boundary | Example |
|---|---|---|---|
| `husktowns_plot` | `husktowns.command.town` | Returns current town and claim type. Only PLOT supports the caller’s membership and manager flags. Protection rules still apply. | panda Which HuskTowns plot is here and am I a plot manager? |
| `husktowns_membership` | `husktowns.command.town` | Returns the caller’s town, role, town level and total claims, including while visiting another town. | panda What is my HuskTowns role and town level? |
| `husktowns_modes` | `husktowns.command.town` | Reads auto-claim, town chat and message flags. Defaults are possible when preferences are unavailable. | panda Which HuskTowns auto-claim and town chat settings are on? |

### Residence · `residence`

[ClaimedResidence](https://github.com/Zrips/Residence/blob/a7a74cc97e156c7fccc7b3f176c3206e89d433ba/src/main/java/com/bekvon/bukkit/residence/protection/ClaimedResidence.java)

| Tool ID | Additional permission | Output and boundary | Example |
|---|---|---|---|
| `residence_here` | `residence.command.info` | Returns the current area name, subzone flag and own ownership. Parent and child permissions may differ. | panda Which Residence am I in and do I own it? |
| `residence_size` | `residence.command.info` | Returns the area count and plugin-defined size. Above 256 areas only the count is reported. Vertical billing is configurable. | panda How many areas make up this Residence and what size is billed? |
| `residence_market` | `residence.command.info` | Checks rent offer, current tenancy and sale flags separately. Price, duration and eligibility require a separate check. | panda Is this Residence rented, offered for rent or for sale? |

### GriefDefender · `griefdefender`

[Core](https://github.com/bloodmc/GriefDefenderAPI/blob/67349048cf72c1fff98eef27780f8dfa5baff5d6/src/main/java/com/griefdefender/api/Core.java) · [PlayerData](https://github.com/bloodmc/GriefDefenderAPI/blob/67349048cf72c1fff98eef27780f8dfa5baff5d6/src/main/java/com/griefdefender/api/data/PlayerData.java) · [Claim](https://github.com/bloodmc/GriefDefenderAPI/blob/67349048cf72c1fff98eef27780f8dfa5baff5d6/src/main/java/com/griefdefender/api/claim/Claim.java)

| Tool ID | Additional permission | Output and boundary | Example |
|---|---|---|---|
| `griefdefender_here` | — | Reads world enablement, wilderness, admin, subdivision, town and own ownership flags. A missing claim response stays unknown. | panda Is this a wilderness or subdivision in GriefDefender? |
| `griefdefender_budget` | — | Reads remaining, accrued and bonus blocks plus the hourly rate for this world. Do not add bonuses to the reported remaining balance. | panda What are my remaining GriefDefender blocks and hourly accrual? |

### AdvancedRegionMarket · `advancedregionmarket`

[RegionManager](https://github.com/alex9849/advanced-region-market/blob/81b002c139ed373f3415ec405b90f46827eb57e2/advancedregionmarket/src/main/java/net/alex9849/arm/regions/RegionManager.java) · [Region](https://github.com/alex9849/advanced-region-market/blob/81b002c139ed373f3415ec405b90f46827eb57e2/advancedregionmarket/src/main/java/net/alex9849/arm/regions/Region.java)

| Tool ID | Additional permission | Output and boundary | Example |
|---|---|---|---|
| `arm_offer` | `arm.member.info` | Requires exactly one region at the caller’s position. Reports sell type, sold flag and configured price per period. No quote for overlaps and no sale. | panda What is the AdvancedRegionMarket offer and price per period here? |
| `arm_limits` | `arm.member.info` | For one matching region, reads the member ceiling, subdivision flag and subregion limit. Preserves negative sentinels. These are not vacancy counts. | panda What are this ARM region’s member and subregion limits? |

### Parties · `parties`

[PartiesAPI](https://github.com/AlessioDP/Parties/blob/97b03f25f054c2d47f4adae41b9b07f64357165d/api/src/main/java/com/alessiodp/parties/api/interfaces/PartiesAPI.java) · [Party](https://github.com/AlessioDP/Parties/blob/97b03f25f054c2d47f4adae41b9b07f64357165d/api/src/main/java/com/alessiodp/parties/api/interfaces/Party.java)

| Tool ID | Additional permission | Output and boundary | Example |
|---|---|---|---|
| `parties_roster` | `parties.user.info` | Reads size, own leadership, open and full flags. Omits identities and online counts. Other join restrictions may apply. | panda Is my Parties team full and how many members does it have? |
| `parties_level` | `parties.user.info` | Subtracts current progress from the next threshold and floors at zero. A nonpositive threshold suppresses the estimate. | panda How much more XP does my Parties team need to level up? |

### MarriageMaster · `marriagemaster`

[MarriageMaster](https://github.com/GeorgH93/MarriageMaster/blob/ee802e090f574c7273fcd5909cc15278c77abb21/MarriageMaster/src/at/pcgamingfreaks/MarriageMaster/Bukkit/MarriageMaster.java) · [MarriagePlayer](https://github.com/GeorgH93/MarriageMaster/blob/ee802e090f574c7273fcd5909cc15278c77abb21/API/MarriageMaster-API-Common/src/at/pcgamingfreaks/MarriageMaster/API/MarriagePlayer.java)

| Tool ID | Additional permission | Output and boundary | Example |
|---|---|---|---|
| `marriage_status` | `marry.info` | Checks own in-game status and partner count against loaded marriage records only. Absence in cache is inconclusive. | panda What is my in-game MarriageMaster marriage status? |
| `marriage_privacy` | `marry.info` | Checks own backpack-sharing and private-chat defaults in a loaded marriage. Excludes messages, items and partner details. | panda Are my MarriageMaster backpack sharing and default private chat enabled? |

### UltraCosmetics · `ultracosmetics`

[UltraPlayerManager](https://github.com/iSach/UltraCosmetics/blob/70898b5b53fb7a78d5c0aee6d5fe9cac16a0cf39/core/src/main/java/be/isach/ultracosmetics/player/UltraPlayerManager.java) · [UltraPlayer](https://github.com/iSach/UltraCosmetics/blob/70898b5b53fb7a78d5c0aee6d5fe9cac16a0cf39/core/src/main/java/be/isach/ultracosmetics/player/UltraPlayer.java)

| Tool ID | Additional permission | Output and boundary | Example |
|---|---|---|---|
| `cosmetics_slots` | — | Reports equipped pet, mount, morph, hat, particles, gadget, emote categories and suit flag. Unequipped items may still be owned. | panda Which UltraCosmetics categories do I currently have equipped? |
| `cosmetics_gadgets` | — | Checks gadget enablement and whether others’ gadgets may hit the caller. Cooldowns and unlocks require other evidence. | panda Can UltraCosmetics gadgets hit me and are my gadgets enabled? |
| `cosmetics_treasure` | — | Reports the caller’s treasure keys and notification setting. Does not buy keys, open a chest or claim rewards. | panda How many UltraCosmetics treasure keys do I have and are alerts on? |

### Minepacks · `minepacks`

[MinepacksPlugin](https://github.com/GeorgH93/Minepacks/blob/2222625f500b495caf078f63feade91350583160/Minepacks-API/src/at/pcgamingfreaks/Minepacks/Bukkit/API/MinepacksPlugin.java) · [Backpack](https://github.com/GeorgH93/Minepacks/blob/2222625f500b495caf078f63feade91350583160/Minepacks-API/src/at/pcgamingfreaks/Minepacks/Bukkit/API/Backpack.java)

| Tool ID | Additional permission | Output and boundary | Example |
|---|---|---|---|
| `minepacks_access` | `backpack.use` | Reports world blacklist mode and game mode eligibility. None clears only the world restriction. Cooldowns or other rules may still apply. | panda What is the Minepacks access mode in this world? |
| `minepacks_space` | `backpack.use` | Counts empty and occupied slots in the caller’s allowed, cached backpack with 1–54 slots. Excludes spare stack capacity. Never opens it or lists item names. | panda How many free slots are in my cached Minepacks backpack? |

### Slimefun · `slimefun`

[SlimefunItem](https://github.com/Slimefun/Slimefun4/blob/5374034c8713248909e60e6855c6f745fd7ca676/src/main/java/io/github/thebusybiscuit/slimefun4/api/items/SlimefunItem.java) · [PlayerProfile](https://github.com/Slimefun/Slimefun4/blob/5374034c8713248909e60e6855c6f745fd7ca676/src/main/java/io/github/thebusybiscuit/slimefun4/api/player/PlayerProfile.java)

| Tool ID | Additional permission | Output and boundary | Example |
|---|---|---|---|
| `slimefun_identity` | — | Identifies a visible enabled Slimefun item and recipe type key from a main-hand copy. No recipe disclosure or use authorization. | panda What are the Slimefun ID and recipe type of my held item? |
| `slimefun_research` | — | Distinguishes no active gate from locked research. Uses the caller’s cached profile and raw configured cost, without assuming units. | panda Have I unlocked the research for this Slimefun item? |
| `slimefun_enchanting` | — | Reads item-level enchanting and disenchanting flags. Individual conflicts, compatibility and costs still require checks. | panda Can this Slimefun item be enchanted or disenchanted? |

### BreweryX · `breweryx`

[BreweryApi](https://github.com/BreweryTeam/BreweryX/blob/0ceed4aa933012c049dc69ad84c565ad2c7ceb63/src/main/java/com/dre/brewery/api/BreweryApi.java) · [Brew](https://github.com/BreweryTeam/BreweryX/blob/0ceed4aa933012c049dc69ad84c565ad2c7ceb63/src/main/java/com/dre/brewery/Brew.java) · [BPlayer](https://github.com/BreweryTeam/BreweryX/blob/0ceed4aa933012c049dc69ad84c565ad2c7ceb63/src/main/java/com/dre/brewery/BPlayer.java)

| Tool ID | Additional permission | Output and boundary | Example |
|---|---|---|---|
| `breweryx_seal` | `brewery.cmd.info` | Checks a main-hand copy for brew recognition, sealing and immutability. Excludes ingredients, recipes and private labels. | panda Is my held bottle a sealed BreweryX brew? |
| `breweryx_distill` | `brewery.cmd.info` | Checks distillation eligibility before returning the raw configured next-run duration. This is not a running timer. | panda Can this BreweryX brew be distilled again? |
| `breweryx_effect` | `brewery.cmd.info` | Reports only the caller’s in-game drunkenness. No active record is distinguished from a recorded zero. | panda How drunk is my in-game character in BreweryX? |

### Bolt · `bolt`

[BoltAPI](https://github.com/pop4959/Bolt/blob/182642f0b7ea156481cd62237ca256b24dbb2556/bukkit/src/main/java/org/popcraft/bolt/BoltAPI.java) · [BoltPlugin](https://github.com/pop4959/Bolt/blob/182642f0b7ea156481cd62237ca256b24dbb2556/bukkit/src/main/java/org/popcraft/bolt/BoltPlugin.java)

| Tool ID | Additional permission | Output and boundary | Example |
|---|---|---|---|
| `bolt_floor` | `bolt.command.info` | Checks material, lock support, direct and effective protection at floor(feet Y − 0.01). Requires loaded and sent chunks around that block. | panda Is the block under my feet protectable or already locked by Bolt? |
| `bolt_mount` | `bolt.command.info` | Checks only the caller’s current visible valid non-player vehicle for lock support and existing protection. No owner or ACL details. | panda Is my current vehicle protected by Bolt? |

## Reproducible acceptance checks

| Scenario | Action and expected result |
|---|---|
| World and permission changes | Grant Alex `backpack.use`. Open and close Minepacks normally with one occupied slot in a permitted world. A 27-slot backpack should report 26 empty slots. A blocked world should prevent the count |
| Town plot types | Ask on an ordinary HuskTowns claim and a PLOT. Only the plot returns member and manager flags. Visit another town and verify that `husktowns_membership` still refers to Alex |
| Homes and rent | With HuskHomes limits of 8 total, 2 free and 3 public, the answer must never promise 13 available homes. Overlapping AdvancedRegionMarket regions should produce no quote |
| Parties and caches | A Parties level progress of 3.25 against a threshold of 10 should produce a 6.75 deficit. A cache miss cannot establish that the player has no team. Revoke `pandagpt.community` and check that the menu no longer lists these tools |
| Custom items | Check an enabled, visible Slimefun item and research gate. Switch to a vanilla, hidden or disabled item. The previous ID must not be reused |

## Troubleshooting and scope

- **An enabled plugin is absent**　Check the Bukkit name, API version and native permissions. A missing required method disables that adapter as a unit. Restart after replacing plugin JARs.
- **Cache miss**　Parties searches only online teams, MarriageMaster uses loaded marriages, and UltraCosmetics uses cached profiles. Each view has a limit of 512 entries. Oversized sets, incomplete caches and identity mismatches stay unknown. Minepacks and Slimefun also avoid loading offline profiles.
- **Locks and chunks**　Linked Bolt protections can involve adjacent blocks. The check requires the chunks intersecting the surrounding 3 × 3 area to be loaded and sent to the player. An out-of-bounds location, incomplete chunk visibility or invisible vehicle prevents verification. Lock state does not determine build or opening rights.
- **Testing scope**　Pinned contracts and fixtures cover reads, revoked permissions, missing data, boundary cases, identity changes and API failures. Verify the actual Paper, plugin and permissions manager versions together before deployment.

[Plugin integrations](Plugin-Integrations.md) · [Permissions and admin](Permissions-and-Admin.md) · [Tool reference](Tool-Reference.md)
