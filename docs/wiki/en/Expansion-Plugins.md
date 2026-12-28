<!-- nav:top -->
<div align="right">

🌐 [简体中文](../zh/Expansion-Plugins.md) · **English** · 📖 [README](../../../README.en.md) · 🏠 [Wiki home](Home.md)

</div>
<!-- /nav:top -->

# Plugin data through PlaceholderAPI

**22 optional profiles and 53 read-only tools.** Players can ask about their progress, pets, reward budgets and match records. Performance and participation figures describe server aggregates. The tables list the exact fields each tool reads.

## Deployment and acceptance

1. Install the desired plugin, its dependencies and [PlaceholderAPI](https://wiki.placeholderapi.com/) on the Paper backend running PandaGPT. Plugins running only on a proxy are invisible to the backend.
2. Confirm that the plugin is enabled under the Bukkit name in the tables. Check `/papi list` for the identifier. Enable the plugin’s own hook if bundled, or follow the upstream installation procedure for a compatible expansion. Avoid duplicate registrations.
3. Restart after changing plugin JARs. If an expansion registers late, run `/pandaadmin reload` after it is ready. Compare `/pandaadmin integrations` with `/pandaadmin integrations PlayerName` for an online player.
4. Players need `pandagpt.use` and `pandagpt.pluginstats`. The latter defaults to operators and covers all enabled profiles on this page, including own data and server totals. Verify access with an ordinary test account before granting it widely. These tools run in player-initiated conversations only. Results may reach the selected model provider.
5. For a smoke test, use an authorized test account to compare `/papi parse me %bw1058_stats_wins%` with the game’s stats screen. Send `panda tools BedWars1058`, select the win-rate example and send it. Three wins over eight games should produce 37.5%. Revoke `pandagpt.pluginstats` and reopen the tool list to verify that the tools disappear.

### Configuration layers

Merge this example into the existing configuration and retain any current list entries. It disables Plan and spark, hides the MyPet skill and additionally blocks the punishment counter.

```yaml
panda:
  integrations:
    disabled: [plan, spark]
    placeholder_denylist: [ip, address, password, token, email, uuid, punishment_count]
  agent:
    disabled_skills: [mypet]
```

- Add `placeholders` to `panda.integrations.disabled` to disable this whole bridge. Use a lowercase integration ID for one profile. `panda.agent.disabled_skills` controls only skill availability.
- `pandagpt.pluginstats` controls these dedicated tools. The generic `resolve_placeholders` rejects all 22 managed expansion prefixes on this page, even when the corresponding integration or skill is disabled. To restrict a specific field further, add its token fragment to the denylist and review other plugins that might expose equivalent data.
- All variables are checked before resolution. If any full variable name matches a case-insensitive denylist substring, the whole tool is unavailable.
- Each tool resolves one to four fixed tokens for the current player or server totals. No user name, coordinate, command or arbitrary placeholder can be supplied. Only the three budget tools take input. Each accepts an explicit whole `unit_price` from 1 to 999999999, used only in local arithmetic. Estimates exclude taxes, discounts, stock and shop limits. No currency is spent.
- Resolution occurs on the Bukkit main thread. Upstream synchronous lookup costs depend on the plugin and storage backend. Verify response times under low load first. Disabled or replaced installations and revoked permissions invalidate access. A failure, unresolved placeholder or cold cache must never be reported as zero.

## Reading results and checking versions

- Ratios round half up to four decimal places. A zero denominator returns `undefined_zero_denominator`. A count above an explicit total signals conflicting data. The source can update between reads, so there is no transactional snapshot.
- `spark` marks displayed TPS above the configured target with an asterisk. The tool retains a `capped` flag and computes differences from displayed numbers. The four tick duration fields are min, median, P95 and max in milliseconds. Differences are short window minus long window. A bundled profiler without an enabled Bukkit plugin named `spark` does not activate this profile.
- [Plan’s cache behavior](https://github.com/plan-player-analytics/Plan/wiki/PlaceholderAPI) can cause a miss on the first main-thread read. Ask again after the cache fills. Ping accepts the `ms` suffix. Time values retain raw plugin units. The latest session can include an ongoing session.
- `ScreamingBedWars` requires that exact registered plugin name. Older plugins registered only as `BedWars` do not match. `BedWars1058` uses a different expansion. Enable the PlaceholderAPI compatibility expansion for `CombatLogX`. DungeonsXL group, game and floor readings require the corresponding live contexts.
- `Autorank` reports only non-empty path labels. Missing categories remain unknown. `MyPet` requires an available pet. `BasicQuests` uses one-based indexing. An empty queue returns its count without requesting a nonexistent first quest. The parser strips common color codes and rejects oversized, multiline and potentially private labels.
- Numeric fields accept non-negative decimal values. Currency symbols, thousands separators and status messages can invalidate a numerical reading. Treat configured status labels as text. Review native plugin access separately since its command permissions do not automatically replace these checks.

## Tools and source fields

Each section lists the plugin, integration ID, expansion identifier and upstream references. Source links pin the checked revision. Tokens appear in read order. Compatibility checks use published contracts and test doubles. Full server testing across every combination of third-party versions remains necessary.

## AdvancedAchievements

Integration ID `advancedachievements` · Expansion `aach` · [Source · 4540c3b7](https://github.com/LucidAPs/AdvancedAchievements/blob/4540c3b76fba1856f3677144924b60c28dcad2b6/advanced-achievements-plugin/src/main/java/com/hm/achievement/placeholder/AchievementPlaceholderHook.java) · [PAPI](https://wiki.placeholderapi.com/users/placeholder-list/minecraft/#advanced-achievements)

| Tool and fixed fields | Behavior and limits | Chat example |
|---|---|---|
| `aach_collection`<br>`%aach_achievements%`<br>`%aach_total_achievements%` | Compute locked count and completion percentage from AdvancedAchievements counts. Hidden achievements follow plugin accounting. | panda How many AdvancedAchievements do I still need? |
| `aach_workshop`<br>`%aach_smelting%`<br>`%aach_brewing%`<br>`%aach_enchantments%`<br>`%aach_anvilsused%` | Compare smelting, brewing, enchanting and anvil counters. These are separate activities. | panda Show my AdvancedAchievements workshop counters |
| `aach_travel`<br>`%aach_distancefoot%`<br>`%aach_distanceboat%`<br>`%aach_distancehorse%`<br>`%aach_distancegliding%` | Compare movement counters on foot, boat, horse and glider in native plugin units. | panda Compare my AdvancedAchievements walking, boat, horse and glide distances |

## ajParkour

Integration ID `ajparkour` · Expansion `ajpk` · [Source · cbb38ee2](https://github.com/ajgeiss0702/ajParkour/blob/cbb38ee2c5d73632fb2848398aa74b2b3e5d99bc/src/main/java/us/ajg0702/parkour/Placeholders.java) · [Plugin docs](https://wiki.ajg0702.us/ajParkour/setup/placeholders/) · [PAPI](https://wiki.placeholderapi.com/users/placeholder-list/minecraft/#ajparkour)

| Tool and fixed fields | Behavior and limits | Chat example |
|---|---|---|
| `ajpk_record`<br>`%ajpk_current%`<br>`%ajpk_stats_highscore%` | Compare current ajParkour score with personal best across areas. Compute points to beat it. Zero may mean idle. | panda How far am I from a new ajParkour personal best? |
| `ajpk_traffic`<br>`%ajpk_jumping%` | Count active ajParkour jumpers server-wide. Does not indicate whether the caller is jumping. | panda How many players are currently jumping in ajParkour? |

## AlonsoLevels

Integration ID `alonsolevels` · Expansion `alonsolevels` · [Plugin docs](https://github.com/AlonsoAliaga/AlonsoLevels/wiki/Placeholders) · [PAPI](https://wiki.placeholderapi.com/users/placeholder-list/minecraft/#alonsolevels)

| Tool and fixed fields | Behavior and limits | Chat example |
|---|---|---|
| `alonso_profile`<br>`%alonsolevels_level%`<br>`%alonsolevels_experience%` | Get current AlonsoLevels level and experience separately from vanilla XP. | panda Show my AlonsoLevels level and experience |
| `alonso_progress`<br>`%alonsolevels_progress_percent%`<br>`%alonsolevels_experience_to_level_up%` | Read progress percentage and XP remaining for the current level. A level cap message cannot be used for arithmetic. | panda How much XP is left at my current AlonsoLevels level? |

## Autorank

Integration ID `autorank` · Expansion `autorank` · [Source · 7b579e2f](https://github.com/Staartvin/Autorank-2/blob/7b579e2fd30da32e57f9fc7867729b4ffd49bd5b/src/me/armar/plugins/autorank/placeholders/AutorankPlaceholder.java) · [PAPI](https://wiki.placeholderapi.com/users/placeholder-list/minecraft/#autorank)

| Tool and fixed fields | Behavior and limits | Chat example |
|---|---|---|
| `autorank_paths`<br>`%autorank_active_paths%`<br>`%autorank_eligible_paths%`<br>`%autorank_completed_paths%` | Compare active, eligible and completed path labels. Absent categories stay unknown. Does not start a path. | panda Show my active, eligible and completed Autorank paths |

## BasicQuests

Integration ID `basicquests` · Expansion `bquests` · [Source · d1fccd09](https://github.com/Tonnanto/BasicQuests/blob/d1fccd099cbb00cd345ac3a58a435f05cb672791/src/main/java/de/stamme/basicquests/util/QuestsPlaceholderExpansion.java) · [PAPI](https://wiki.placeholderapi.com/users/placeholder-list/minecraft/#basicquests)

| Tool and fixed fields | Behavior and limits | Chat example |
|---|---|---|
| `bquests_queue`<br>`%bquests_count%`<br>`%bquests_completed%` | Check current BasicQuests queue size and lifetime completions including repeats. | panda How many BasicQuests are in my queue and how many have I finished? |
| `bquests_first`<br>`%bquests_count%`<br>`%bquests_1_title%`<br>`%bquests_1_progress%`<br>`%bquests_1_left%` | Read the first BasicQuests title, progress and actions left only after checking queue size. No rewards claimed. | panda What is left in my first BasicQuests task? |

## BeautyQuests

Integration ID `beautyquests` · Expansion `beautyquests` · [Source · 8760c544](https://github.com/SkytAsul/BeautyQuests/blob/8760c5447ed1142911b25955b70f635da50e9bf3/integrations/src/main/java/fr/skytasul/quests/integrations/placeholders/QuestsPlaceholders.java) · [PAPI](https://wiki.placeholderapi.com/users/placeholder-list/minecraft/#beautyquests)

| Tool and fixed fields | Behavior and limits | Chat example |
|---|---|---|
| `beauty_coverage`<br>`%beautyquests_player_finished_amount%`<br>`%beautyquests_total_amount%`<br>`%beautyquests_player_inprogress_amount%` | Compute unique quest completion percentage and remaining catalog count, with active count. Catalog may include locked quests. | panda What fraction of BeautyQuests have I completed, and how many are active? |
| `beauty_replays`<br>`%beautyquests_player_finished_total_amount%`<br>`%beautyquests_player_finished_amount%` | Subtract distinct completions from total finishes to count repeat runs. | panda How many repeat completions do I have in BeautyQuests? |

## BedWars1058

Integration ID `bedwars1058` · Expansion `bw1058` · [Source · ef1d19c4](https://github.com/andrei1058/BedWars1058/blob/ef1d19c4d5d4e8d01b135b645cb5d58f183b341d/bedwars-plugin/src/main/java/com/andrei1058/bedwars/support/papi/PAPISupport.java) · [PAPI](https://wiki.placeholderapi.com/users/placeholder-list/minecraft/#bedwars1058)

| Tool and fixed fields | Behavior and limits | Chat example |
|---|---|---|
| `bw1058_winrate`<br>`%bw1058_stats_wins%`<br>`%bw1058_stats_gamesplayed%`<br>`%bw1058_stats_losses%` | Compute personal BedWars1058 win percentage over recorded games played and report losses separately. | panda What is my BedWars1058 win percentage across games played? |
| `bw1058_final_ratio`<br>`%bw1058_stats_finalkills%`<br>`%bw1058_stats_finaldeaths%` | Compute final kills per final death distinct from ordinary eliminations. Zero deaths yield no ratio. | panda Calculate my BedWars1058 final kill to death ratio |
| `bw1058_objectives`<br>`%bw1058_stats_bedsdestroyed%`<br>`%bw1058_stats_gamesplayed%` | Compute own beds broken per recorded game. This rate can exceed one. | panda How many beds do I break per BedWars1058 match? |
| `bw1058_occupancy`<br>`%bw1058_current_playing%`<br>`%bw1058_current_arenas%` | Report current BedWars1058 players per arena on average. Individual arenas can differ. | panda Show current BedWars1058 player load per arena |

## CombatLogX

Integration ID `combatlogx` · Expansion `combatlogx` · [Plugin docs](https://github.com/SirBlobman/CombatLogX/blob/main/expansion/compatibility/PlaceholderAPI/README.MD) · [PAPI](https://wiki.placeholderapi.com/users/placeholder-list/minecraft/#combatlogx)

| Tool and fixed fields | Behavior and limits | Chat example |
|---|---|---|
| `combatlogx_tag`<br>`%combatlogx_in_combat%`<br>`%combatlogx_time_left%` | Return own CombatLogX tag display and remaining seconds. Other restrictions may still apply. | panda How long does my CombatLogX combat tag have left? |
| `combatlogx_penalties`<br>`%combatlogx_punishment_count%` | Read the caller’s combat logout punishment count only. | panda How many combat logout punishments does CombatLogX record for me? |

## DeluxeCombat

Integration ID `deluxecombat` · Expansion `deluxecombat` · [Plugin docs](https://deluxecombat.com/wiki/placeholders) · [PAPI](https://wiki.placeholderapi.com/users/placeholder-list/minecraft/#deluxecombat)

| Tool and fixed fields | Behavior and limits | Chat example |
|---|---|---|
| `deluxe_rating`<br>`%deluxecombat_ranking_rank%`<br>`%deluxecombat_ranking_points%` | Get DeluxeCombat rating points and rank label as of the plugin’s last refresh. | panda Show my DeluxeCombat rating and rank |
| `deluxe_kdr`<br>`%deluxecombat_ranking_kills%`<br>`%deluxecombat_ranking_deaths%` | Calculate kills per death using the plugin’s ranking counters. | panda Calculate my DeluxeCombat kill to death ratio |
| `deluxe_streak`<br>`%deluxecombat_ranking_streak%`<br>`%deluxecombat_ranking_maxstreak%` | Compare current and maximum streak and compute extra kills to set a new record. | panda How many more kills beat my DeluxeCombat streak record? |

## DungeonsXL

Integration ID `dungeonsxl` · Expansion `dxl` · [Source · 282fd58e](https://github.com/DRE2N/DungeonsXL/blob/282fd58e2f69899a627eb03c6cdc9c2a4f45f627/core/src/main/java/de/erethon/dungeonsxl/util/PlaceholderUtil.java) · [PAPI](https://wiki.placeholderapi.com/users/placeholder-list/minecraft/#dungeonsxl)

| Tool and fixed fields | Behavior and limits | Chat example |
|---|---|---|
| `dxl_party`<br>`%dxl_group_player_count%`<br>`%dxl_game_player_count%`<br>`%dxl_floor_player_count%` | Compare DungeonsXL group, game and current floor counts for the caller. Requires those contexts. | panda How many players are in my DungeonsXL group, game and floor? |
| `dxl_instances`<br>`%dxl_global_dungeon_count%`<br>`%dxl_global_instance_count%` | Read dungeon registry size and cached instances. These counts do not establish free entry slots. | panda Show DungeonsXL dungeon count and cached instances |

## MobHunting

Integration ID `mobhunting` · Expansion `mobhunting` · [Source · 95610e8b](https://github.com/Rocologo/MobHunting/blob/95610e8bbe06a8730545ec8c430d6907af01013f/src/one/lindegaard/MobHunting/placeholder/MobHuntingPlaceholderExpansion.java) · [PAPI](https://wiki.placeholderapi.com/users/placeholder-list/minecraft/#mobhunting)

| Tool and fixed fields | Behavior and limits | Chat example |
|---|---|---|
| `hunting_profile`<br>`%mobhunting_total_kills%`<br>`%mobhunting_rank%` | Check own kill count and ranking from the last MobHunting leaderboard update. | panda What are my MobHunting kills and last published rank? |
| `hunting_budget` (`unit_price`)<br>`%mobhunting_balance%` | Estimate units and change from the caller’s MobHunting balance and a supplied price. Check BagOfGold configuration. | panda How many units costing 25 could my MobHunting bag balance cover? |

## MyPet

Integration ID `mypet` · Expansion `mypet` · [Source · 006206af](https://github.com/MyPetOrg/MyPet/blob/006206af50a71cd59c614361413743fdc6431776/plugin/src/main/java/de/Keyle/MyPet/util/hooks/PlaceholderApiHook.java) · [PAPI](https://wiki.placeholderapi.com/users/placeholder-list/minecraft/#mypet)

| Tool and fixed fields | Behavior and limits | Chat example |
|---|---|---|
| `mypet_growth`<br>`%mypet_type%`<br>`%mypet_level%`<br>`%mypet_exp%` | Read species, level and experience of the active pet without pet identifiers. | panda Check my active MyPet species, level and XP |
| `mypet_health`<br>`%mypet_health%`<br>`%mypet_health_max%`<br>`%mypet_saturation%` | Compute the current pet’s missing health and health percentage and report raw saturation. | panda Check my MyPet health deficit and saturation |

## Parkour

Integration ID `parkour` · Expansion `parkour` · [Source · 4867f7d7](https://github.com/A5H73Y/Parkour/blob/4867f7d7bd4ce5ed3685d8493464e926e40ab8d5/docs/files/parkourPlaceholders.json) · [PAPI](https://wiki.placeholderapi.com/users/placeholder-list/minecraft/#parkour)

| Tool and fixed fields | Behavior and limits | Chat example |
|---|---|---|
| `parkour_catalog`<br>`%parkour_player_courses_completed%`<br>`%parkour_player_courses_uncompleted%` | Compute completion percentage from Parkour finished and unfinished course counts. | panda How many Parkour courses have I yet to finish? |
| `parkour_checkpoint`<br>`%parkour_current_checkpoint_number%`<br>`%parkour_current_course_checkpoints%`<br>`%parkour_current_course_deaths%` | Check the current checkpoint number, course checkpoint count and deaths. Preserve the plugin’s numbering convention. | panda Check my current Parkour checkpoint, total checkpoints and deaths |
| `parkour_budget` (`unit_price`)<br>`%parkour_player_parkoins%` | Use the current Parkoin balance to estimate affordable units and change at the supplied price. | panda How many items at 50 Parkoins each can I afford? |

## PvPManager

Integration ID `pvpmanager` · Expansion `pvpmanager` · [Plugin docs](https://github.com/ChanceSD/PvPManager/wiki/PlaceHolderAPI) · [PAPI](https://wiki.placeholderapi.com/users/placeholder-list/minecraft/#pvpmanager)

| Tool and fixed fields | Behavior and limits | Chat example |
|---|---|---|
| `pvp_tag`<br>`%pvpmanager_in_combat%`<br>`%pvpmanager_combat_timeleft%` | Read current combat status and seconds remaining, retaining the configured status label. | panda How long until my PvPManager combat tag expires? |
| `pvp_switch`<br>`%pvpmanager_pvp_status%`<br>`%pvpmanager_pvp_command_timeleft%` | Check own PvP flag and toggle command cooldown. No toggle is performed. | panda Show my PvPManager toggle status and cooldown |
| `pvp_protection`<br>`%pvpmanager_is_newbie%`<br>`%pvpmanager_newbie_timeleft%`<br>`%pvpmanager_has_respawn_prot%` | Separate newcomer protection, its remaining seconds and the respawn flag. Does not guarantee invulnerability. | panda Check my PvPManager newcomer timer and respawn protection |

## Rankup

Integration ID `rankup` · Expansion `rankup` · [Plugin docs](https://okx.sh/rankup/Placeholders.html) · [PAPI](https://wiki.placeholderapi.com/users/placeholder-list/minecraft/#rankup)

| Tool and fixed fields | Behavior and limits | Chat example |
|---|---|---|
| `rankup_funding`<br>`%rankup_money%`<br>`%rankup_money_left%` | Compute funded percentage of the first rank money requirement and report the amount left. Other gates may apply. | panda How much money do I still need for my next Rankup rank? |
| `rankup_prestige`<br>`%rankup_prestige_money%`<br>`%rankup_prestige_money_left%` | Check the first prestige money requirement, shortfall and funded percentage. Does not trigger prestige. | panda Check my Rankup prestige funding shortfall |

## ScreamingBedWars

Integration ID `screamingbedwars` · Expansion `bedwars` · [Source · c328636d](https://github.com/ScreamingSandals/BedWars/blob/c328636d5d3016553f8b3bd541f466aa5992ac35/plugin/common/src/main/java/org/screamingsandals/bedwars/placeholderapi/BedwarsExpansion.java) · [PAPI](https://wiki.placeholderapi.com/users/placeholder-list/minecraft/#screamingbedwars)

| Tool and fixed fields | Behavior and limits | Chat example |
|---|---|---|
| `sbw_lobby`<br>`%bedwars_all_games_players%`<br>`%bedwars_all_games_maxplayers%` | Estimate total arena occupancy and nominal remaining slots. Joining may still be restricted. | panda How many nominal slots are free across ScreamingBedWars arenas? |
| `sbw_record`<br>`%bedwars_stats_wins%`<br>`%bedwars_stats_games%`<br>`%bedwars_stats_loses%`<br>`%bedwars_stats_score%` | Compute win percentage against the plugin game count and report own losses and score. | panda Show my ScreamingBedWars win percentage and score |
| `sbw_objectives`<br>`%bedwars_stats_destroyed_beds%`<br>`%bedwars_stats_games%` | Calculate own beds destroyed per recorded ScreamingBedWars game. | panda Calculate my beds broken per ScreamingBedWars game |

## Statz

Integration ID `statz` · Expansion `statz` · [Source · 030b4405](https://github.com/Staartvin/Statz/blob/030b440514583355ecc1fc1e232e268993deb286/src/me/staartvin/statz/placeholders/StatzPlaceholders.java) · [PAPI](https://wiki.placeholderapi.com/users/placeholder-list/minecraft/#statz)

| Tool and fixed fields | Behavior and limits | Chat example |
|---|---|---|
| `statz_build`<br>`%statz_blocks_placed%`<br>`%statz_blocks_broken%` | Subtract broken blocks from placed blocks for caller actions. This is not a world change count. | panda Compare my placed and broken block counts in Statz |
| `statz_production`<br>`%statz_crafted_items%`<br>`%statz_caught_items%`<br>`%statz_villager_trades%` | Compare crafting, fishing and trading counters without combining different units. | panda Check my Statz crafting, fishing and villager trade totals |
| `statz_combat`<br>`%statz_mobs_killed%`<br>`%statz_players_killed%`<br>`%statz_deaths%` | Separate player kills, mob kills and all deaths. Avoid inferring PvP deaths. | panda Show my Statz mob kills, player kills and deaths separately |

## TNTRun_reloaded

Integration ID `tntrun` · Expansion `tntrun` · [Source · d52fe829](https://github.com/steve4744/TNTRun/blob/d52fe829a21f2794d0092bbf92192035008f3273/src/main/java/tntrun/TNTRunPlaceholders.java) · [PAPI](https://wiki.placeholderapi.com/users/placeholder-list/minecraft/#tntrun_reloaded)

| Tool and fixed fields | Behavior and limits | Chat example |
|---|---|---|
| `tntrun_results`<br>`%tntrun_wins%`<br>`%tntrun_played%`<br>`%tntrun_losses%` | Calculate own TNTRun win percentage across games played and show losses. | panda Check my TNTRun wins, losses and game win rate |
| `tntrun_modes`<br>`%tntrun_pvp_arena_count%`<br>`%tntrun_pvp_player_count%`<br>`%tntrun_nopvp_arena_count%`<br>`%tntrun_nopvp_player_count%` | Compare PvP and non-PvP arena counts and player load without rosters. | panda Compare TNTRun PvP and non-PvP arena and player counts |
| `tntrun_jumps`<br>`%tntrun_doublejumps%` | Get own contextual double jump count. Lobby and in-round counts may differ. | panda How many TNTRun double jumps are reported for me? |

## VotingPlugin

Integration ID `votingplugin` · Expansion `votingplugin` · [Source · e3a91326](https://github.com/BenCodez/VotingPlugin/blob/e3a91326ca7f184004b55542f30974b5eb7968de/VotingPlugin/src/main/java/com/bencodez/votingplugin/placeholders/PlaceHolders.java) · [PAPI](https://wiki.placeholderapi.com/users/placeholder-list/minecraft/#votingplugin)

| Tool and fixed fields | Behavior and limits | Chat example |
|---|---|---|
| `vote_history`<br>`%votingplugin_total%`<br>`%votingplugin_lastmonthtotal%`<br>`%votingplugin_alltimetotal%` | Compare this month so far with the previous month and show lifetime votes. Months may be incomplete. | panda Compare my VotingPlugin current and prior month totals with lifetime votes |
| `vote_streak`<br>`%votingplugin_DailyVoteStreak%`<br>`%votingplugin_BestDailyVoteStreak%` | Calculate additional consecutive days to beat the best daily voting streak. | panda How many more daily votes set a new VotingPlugin streak? |
| `vote_points_budget` (`unit_price`)<br>`%votingplugin_Points%` | Estimate affordable reward units from own vote points and a given price. Purchase limits are outside scope. | panda How many rewards costing 40 VotingPlugin points can I cover? |

## MineChess

Integration ID `minechess` · Expansion `minechess` · [Source · 79a5324d](https://github.com/Ajneb97/MineChess/blob/79a5324d9c7a20ff685e62fe429ea559ceff8914/src/main/java/mc/ajneb97/api/ExpansionMineChess.java) · [PAPI](https://wiki.placeholderapi.com/users/placeholder-list/minecraft/#minechess)

| Tool and fixed fields | Behavior and limits | Chat example |
|---|---|---|
| `minechess_score`<br>`%minechess_wins%`<br>`%minechess_loses%`<br>`%minechess_ties%` | Calculate games and scoring percentage using one point per win and half per draw. This is not a ladder rating. | panda Compute my MineChess score percentage with half a point per draw |

## spark

Integration ID `spark` · Expansion `spark` · [Source · 8be4f1dd](https://github.com/lucko/spark/blob/8be4f1ddf6163646ac65faf96d9aa5868223c77b/spark-common/src/main/java/me/lucko/spark/common/util/StatisticFormatter.java) · [Plugin docs](https://spark.lucko.me/docs/misc/Placeholders) · [PAPI](https://wiki.placeholderapi.com/users/placeholder-list/minecraft/#spark)

| Tool and fixed fields | Behavior and limits | Chat example |
|---|---|---|
| `spark_tps_trend`<br>`%spark_tps_5s%`<br>`%spark_tps_1m%`<br>`%spark_tps_15m%` | Compare five-second TPS minus one-minute TPS with a fifteen-minute baseline. Does not diagnose root cause. | panda Compare spark TPS over 5 seconds, a minute and 15 minutes |
| `spark_tick_trend`<br>`%spark_tickduration_10s%`<br>`%spark_tickduration_1m%` | Compare spark tick duration min, median, P95 and max over 10s and 1m and calculate median and P95 differences in milliseconds. | panda Compare spark tick duration over ten seconds and one minute |

## Plan

Integration ID `plan` · Expansion `plan` · [Source · 4fffcc86](https://github.com/plan-player-analytics/Plan/blob/4fffcc86382410d4a9556420165a90440c0190ad/Plan/common/src/main/java/com/djrapitops/plan/placeholder/PlayerPlaceHolders.java) · [Plugin docs](https://github.com/plan-player-analytics/Plan/wiki/PlaceholderAPI)

| Tool and fixed fields | Behavior and limits | Chat example |
|---|---|---|
| `plan_activity`<br>`%plan_player_time_active_raw%`<br>`%plan_player_time_afk_raw%` | Estimate active share of active plus AFK time from raw Plan durations. An initial cache miss can require a later retry. | panda What percentage of my Plan active plus AFK time was active? |
| `plan_ping`<br>`%plan_player_ping_average_day%`<br>`%plan_player_ping_average_week%`<br>`%plan_player_ping_average_month%` | Compare average ping over the last day and week with a 30-day baseline. Uses historical Plan data. | panda Compare my Plan average ping over 24 hours, 7 days and 30 days |
| `plan_sessions`<br>`%plan_player_sessions_count%`<br>`%plan_player_latest_session_length_raw%`<br>`%plan_player_previous_session_length_raw%` | Read latest and previous Plan session lengths in raw units and own session count. | panda Compare Plan latest and previous session lengths and count sessions |

---

[Integrations](Plugin-Integrations.md) · [Permissions](Permissions-and-Admin.md) · [Tool reference](Tool-Reference.md)
