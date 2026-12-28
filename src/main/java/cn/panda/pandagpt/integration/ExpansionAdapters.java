package cn.panda.pandagpt.integration;

/** Closed, independently validated plugin profiles. Contracts and examples are listed in Expansion-Plugins.md. */
public final class ExpansionAdapters {
    private ExpansionAdapters() {}

    public static final class AdvancedAchievements extends ExpansionProfile {
        public AdvancedAchievements() {
            super(
                    "advancedachievements",
                    "AdvancedAchievements",
                    "aach",
                    query(
                            "aach_collection",
                            "Compute locked count and completion percentage from AdvancedAchievements counts. Hidden achievements follow plugin accounting.",
                            Formula.COVER,
                            count("unlocked", "%aach_achievements%"),
                            count("total", "%aach_total_achievements%")),
                    query(
                            "aach_workshop",
                            "Compare smelting, brewing, enchanting and anvil counters. These are separate activities.",
                            Formula.RAW,
                            count("smelted", "%aach_smelting%"),
                            count("brewed", "%aach_brewing%"),
                            count("enchanted", "%aach_enchantments%"),
                            count("anvils", "%aach_anvilsused%")),
                    query(
                            "aach_travel",
                            "Compare movement counters on foot, boat, horse and glider in native plugin units.",
                            Formula.RAW,
                            count("foot", "%aach_distancefoot%"),
                            count("boat", "%aach_distanceboat%"),
                            count("horse", "%aach_distancehorse%"),
                            count("gliding", "%aach_distancegliding%")));
        }
    }

    public static final class AjParkour extends ExpansionProfile {
        public AjParkour() {
            super(
                    "ajparkour",
                    "ajParkour",
                    "ajpk",
                    query(
                            "ajpk_record",
                            "Compare current ajParkour score with personal best across areas. Compute points to beat it. Zero may mean idle.",
                            Formula.RECORD,
                            count("current", "%ajpk_current%"),
                            count("record", "%ajpk_stats_highscore%")),
                    query(
                            "ajpk_traffic",
                            "Count active ajParkour jumpers server-wide. Does not indicate whether the caller is jumping.",
                            Formula.RAW,
                            count("players", "%ajpk_jumping%")));
        }
    }

    public static final class AlonsoLevels extends ExpansionProfile {
        public AlonsoLevels() {
            super(
                    "alonsolevels",
                    "AlonsoLevels",
                    "alonsolevels",
                    query(
                            "alonso_profile",
                            "Get current AlonsoLevels level and experience separately from vanilla XP.",
                            Formula.RAW,
                            count("level", "%alonsolevels_level%"),
                            count("experience", "%alonsolevels_experience%")),
                    query(
                            "alonso_progress",
                            "Read progress percentage and XP remaining for the current level. A level cap message cannot be used for arithmetic.",
                            Formula.RAW,
                            decimal("progress_percent", "%alonsolevels_progress_percent%"),
                            count("remaining", "%alonsolevels_experience_to_level_up%")));
        }
    }

    public static final class Autorank extends ExpansionProfile {
        public Autorank() {
            super(
                    "autorank",
                    "Autorank",
                    "autorank",
                    query(
                            "autorank_paths",
                            "Compare active, eligible and completed path labels. Absent categories stay unknown. Does not start a path.",
                            Formula.PATHS,
                            label("active", "%autorank_active_paths%"),
                            label("eligible", "%autorank_eligible_paths%"),
                            label("completed", "%autorank_completed_paths%")));
        }
    }

    public static final class BasicQuests extends ExpansionProfile {
        public BasicQuests() {
            super(
                    "basicquests",
                    "BasicQuests",
                    "bquests",
                    query(
                            "bquests_queue",
                            "Check current BasicQuests queue size and lifetime completions including repeats.",
                            Formula.RAW,
                            count("active", "%bquests_count%"),
                            count("completions", "%bquests_completed%")),
                    query(
                            "bquests_first",
                            "Read the first BasicQuests title, progress and actions left only after checking queue size. No rewards claimed.",
                            Formula.FIRST,
                            count("queued", "%bquests_count%"),
                            label("title", "%bquests_1_title%"),
                            label("progress", "%bquests_1_progress%"),
                            label("left", "%bquests_1_left%")));
        }
    }

    public static final class BeautyQuests extends ExpansionProfile {
        public BeautyQuests() {
            super(
                    "beautyquests",
                    "BeautyQuests",
                    "beautyquests",
                    query(
                            "beauty_coverage",
                            "Compute unique quest completion percentage and remaining catalog count, with active count. Catalog may include locked quests.",
                            Formula.COVER,
                            count("finished_once", "%beautyquests_player_finished_amount%"),
                            count("catalog", "%beautyquests_total_amount%"),
                            count("active", "%beautyquests_player_inprogress_amount%")),
                    query(
                            "beauty_replays",
                            "Subtract distinct completions from total finishes to count repeat runs.",
                            Formula.REPEATS,
                            count("all_completions", "%beautyquests_player_finished_total_amount%"),
                            count("unique_completions", "%beautyquests_player_finished_amount%")));
        }
    }

    public static final class BedWars1058 extends ExpansionProfile {
        public BedWars1058() {
            super(
                    "bedwars1058",
                    "BedWars1058",
                    "bw1058",
                    query(
                            "bw1058_winrate",
                            "Compute personal BedWars1058 win percentage over recorded games played and report losses separately.",
                            Formula.WIN,
                            count("wins", "%bw1058_stats_wins%"),
                            count("games", "%bw1058_stats_gamesplayed%"),
                            count("losses", "%bw1058_stats_losses%")),
                    query(
                            "bw1058_final_ratio",
                            "Compute final kills per final death distinct from ordinary eliminations. Zero deaths yield no ratio.",
                            Formula.RATIO,
                            count("final_kills", "%bw1058_stats_finalkills%"),
                            count("final_deaths", "%bw1058_stats_finaldeaths%")),
                    query(
                            "bw1058_objectives",
                            "Compute own beds broken per recorded game. This rate can exceed one.",
                            Formula.RATIO,
                            count("beds", "%bw1058_stats_bedsdestroyed%"),
                            count("games", "%bw1058_stats_gamesplayed%")),
                    query(
                            "bw1058_occupancy",
                            "Report current BedWars1058 players per arena on average. Individual arenas can differ.",
                            Formula.RATIO,
                            count("players", "%bw1058_current_playing%"),
                            count("arenas", "%bw1058_current_arenas%")));
        }
    }

    public static final class CombatLogX extends ExpansionProfile {
        public CombatLogX() {
            super(
                    "combatlogx",
                    "CombatLogX",
                    "combatlogx",
                    query(
                            "combatlogx_tag",
                            "Return own CombatLogX tag display and remaining seconds. Other restrictions may still apply.",
                            Formula.RAW,
                            label("tag", "%combatlogx_in_combat%"),
                            decimal("seconds_left", "%combatlogx_time_left%")),
                    query(
                            "combatlogx_penalties",
                            "Read the caller’s combat logout punishment count only.",
                            Formula.RAW,
                            count("punishments", "%combatlogx_punishment_count%")));
        }
    }

    public static final class DeluxeCombat extends ExpansionProfile {
        public DeluxeCombat() {
            super(
                    "deluxecombat",
                    "DeluxeCombat",
                    "deluxecombat",
                    query(
                            "deluxe_rating",
                            "Get DeluxeCombat rating points and rank label as of the plugin’s last refresh.",
                            Formula.RAW,
                            label("rank", "%deluxecombat_ranking_rank%"),
                            decimal("points", "%deluxecombat_ranking_points%")),
                    query(
                            "deluxe_kdr",
                            "Calculate kills per death using the plugin’s ranking counters.",
                            Formula.RATIO,
                            count("kills", "%deluxecombat_ranking_kills%"),
                            count("deaths", "%deluxecombat_ranking_deaths%")),
                    query(
                            "deluxe_streak",
                            "Compare current and maximum streak and compute extra kills to set a new record.",
                            Formula.RECORD,
                            count("current", "%deluxecombat_ranking_streak%"),
                            count("record", "%deluxecombat_ranking_maxstreak%")));
        }
    }

    public static final class DungeonsXL extends ExpansionProfile {
        public DungeonsXL() {
            super(
                    "dungeonsxl",
                    "DungeonsXL",
                    "dxl",
                    query(
                            "dxl_party",
                            "Compare DungeonsXL group, game and current floor counts for the caller. Requires those contexts.",
                            Formula.RAW,
                            count("group", "%dxl_group_player_count%"),
                            count("game", "%dxl_game_player_count%"),
                            count("floor", "%dxl_floor_player_count%")),
                    query(
                            "dxl_instances",
                            "Read dungeon registry size and cached instances. These counts do not establish free entry slots.",
                            Formula.RAW,
                            count("dungeons", "%dxl_global_dungeon_count%"),
                            count("instances", "%dxl_global_instance_count%")));
        }
    }

    public static final class MobHunting extends ExpansionProfile {
        public MobHunting() {
            super(
                    "mobhunting",
                    "MobHunting",
                    "mobhunting",
                    query(
                            "hunting_profile",
                            "Check own kill count and ranking from the last MobHunting leaderboard update.",
                            Formula.RAW,
                            count("kills", "%mobhunting_total_kills%"),
                            label("rank", "%mobhunting_rank%")),
                    query(
                            "hunting_budget",
                            "Estimate units and change from the caller’s MobHunting balance and a supplied price. Check BagOfGold configuration.",
                            Formula.BUDGET,
                            decimal("bag_balance", "%mobhunting_balance%")));
        }
    }

    public static final class MyPet extends ExpansionProfile {
        public MyPet() {
            super(
                    "mypet",
                    "MyPet",
                    "mypet",
                    query(
                            "mypet_growth",
                            "Read species, level and experience of the active pet without pet identifiers.",
                            Formula.RAW,
                            label("species", "%mypet_type%"),
                            count("level", "%mypet_level%"),
                            decimal("experience", "%mypet_exp%")),
                    query(
                            "mypet_health",
                            "Compute the current pet’s missing health and health percentage and report raw saturation.",
                            Formula.COVER,
                            decimal("health", "%mypet_health%"),
                            decimal("maximum", "%mypet_health_max%"),
                            decimal("saturation", "%mypet_saturation%")));
        }
    }

    public static final class Parkour extends ExpansionProfile {
        public Parkour() {
            super(
                    "parkour",
                    "Parkour",
                    "parkour",
                    query(
                            "parkour_catalog",
                            "Compute completion percentage from Parkour finished and unfinished course counts.",
                            Formula.PROGRESS,
                            count("completed", "%parkour_player_courses_completed%"),
                            count("incomplete", "%parkour_player_courses_uncompleted%")),
                    query(
                            "parkour_checkpoint",
                            "Check the current checkpoint number, course checkpoint count and deaths. Preserve the plugin’s numbering convention.",
                            Formula.RAW,
                            count("checkpoint", "%parkour_current_checkpoint_number%"),
                            count("checkpoints", "%parkour_current_course_checkpoints%"),
                            count("deaths", "%parkour_current_course_deaths%")),
                    query(
                            "parkour_budget",
                            "Use the current Parkoin balance to estimate affordable units and change at the supplied price.",
                            Formula.BUDGET,
                            decimal("parkoins", "%parkour_player_parkoins%")));
        }
    }

    public static final class PvPManager extends ExpansionProfile {
        public PvPManager() {
            super(
                    "pvpmanager",
                    "PvPManager",
                    "pvpmanager",
                    query(
                            "pvp_tag",
                            "Read current combat status and seconds remaining, retaining the configured status label.",
                            Formula.RAW,
                            label("tagged", "%pvpmanager_in_combat%"),
                            decimal("seconds_remaining", "%pvpmanager_combat_timeleft%")),
                    query(
                            "pvp_switch",
                            "Check own PvP flag and toggle command cooldown. No toggle is performed.",
                            Formula.RAW,
                            label("pvp", "%pvpmanager_pvp_status%"),
                            decimal("toggle_wait_seconds", "%pvpmanager_pvp_command_timeleft%")),
                    query(
                            "pvp_protection",
                            "Separate newcomer protection, its remaining seconds and the respawn flag. Does not guarantee invulnerability.",
                            Formula.RAW,
                            label("newcomer", "%pvpmanager_is_newbie%"),
                            decimal("newcomer_seconds", "%pvpmanager_newbie_timeleft%"),
                            label("respawn", "%pvpmanager_has_respawn_prot%")));
        }
    }

    public static final class Rankup extends ExpansionProfile {
        public Rankup() {
            super(
                    "rankup",
                    "Rankup",
                    "rankup",
                    query(
                            "rankup_funding",
                            "Compute funded percentage of the first rank money requirement and report the amount left. Other gates may apply.",
                            Formula.FUND,
                            decimal("cost", "%rankup_money%"),
                            decimal("left", "%rankup_money_left%")),
                    query(
                            "rankup_prestige",
                            "Check the first prestige money requirement, shortfall and funded percentage. Does not trigger prestige.",
                            Formula.FUND,
                            decimal("cost", "%rankup_prestige_money%"),
                            decimal("left", "%rankup_prestige_money_left%")));
        }
    }

    public static final class ScreamingBedWars extends ExpansionProfile {
        public ScreamingBedWars() {
            super(
                    "screamingbedwars",
                    "ScreamingBedWars",
                    "bedwars",
                    query(
                            "sbw_lobby",
                            "Estimate total arena occupancy and nominal remaining slots. Joining may still be restricted.",
                            Formula.COVER,
                            count("players", "%bedwars_all_games_players%"),
                            count("capacity", "%bedwars_all_games_maxplayers%")),
                    query(
                            "sbw_record",
                            "Compute win percentage against the plugin game count and report own losses and score.",
                            Formula.WIN,
                            count("wins", "%bedwars_stats_wins%"),
                            count("games", "%bedwars_stats_games%"),
                            count("losses", "%bedwars_stats_loses%"),
                            count("score", "%bedwars_stats_score%")),
                    query(
                            "sbw_objectives",
                            "Calculate own beds destroyed per recorded ScreamingBedWars game.",
                            Formula.RATIO,
                            count("beds", "%bedwars_stats_destroyed_beds%"),
                            count("games", "%bedwars_stats_games%")));
        }
    }

    public static final class Statz extends ExpansionProfile {
        public Statz() {
            super(
                    "statz",
                    "Statz",
                    "statz",
                    query(
                            "statz_build",
                            "Subtract broken blocks from placed blocks for caller actions. This is not a world change count.",
                            Formula.DIFF,
                            count("placed", "%statz_blocks_placed%"),
                            count("broken", "%statz_blocks_broken%")),
                    query(
                            "statz_production",
                            "Compare crafting, fishing and trading counters without combining different units.",
                            Formula.RAW,
                            count("crafted", "%statz_crafted_items%"),
                            count("catches", "%statz_caught_items%"),
                            count("trades", "%statz_villager_trades%")),
                    query(
                            "statz_combat",
                            "Separate player kills, mob kills and all deaths. Avoid inferring PvP deaths.",
                            Formula.RAW,
                            count("mobs", "%statz_mobs_killed%"),
                            count("players", "%statz_players_killed%"),
                            count("deaths", "%statz_deaths%")));
        }
    }

    public static final class TntRun extends ExpansionProfile {
        public TntRun() {
            super(
                    "tntrun",
                    "TNTRun_reloaded",
                    "tntrun",
                    query(
                            "tntrun_results",
                            "Calculate own TNTRun win percentage across games played and show losses.",
                            Formula.WIN,
                            count("wins", "%tntrun_wins%"),
                            count("games", "%tntrun_played%"),
                            count("losses", "%tntrun_losses%")),
                    query(
                            "tntrun_modes",
                            "Compare PvP and non-PvP arena counts and player load without rosters.",
                            Formula.RAW,
                            count("pvp_arenas", "%tntrun_pvp_arena_count%"),
                            count("pvp_players", "%tntrun_pvp_player_count%"),
                            count("classic_arenas", "%tntrun_nopvp_arena_count%"),
                            count("classic_players", "%tntrun_nopvp_player_count%")),
                    query(
                            "tntrun_jumps",
                            "Get own contextual double jump count. Lobby and in-round counts may differ.",
                            Formula.RAW,
                            count("double_jumps", "%tntrun_doublejumps%")));
        }
    }

    public static final class VotingPlugin extends ExpansionProfile {
        public VotingPlugin() {
            super(
                    "votingplugin",
                    "VotingPlugin",
                    "votingplugin",
                    query(
                            "vote_history",
                            "Compare this month so far with the previous month and show lifetime votes. Months may be incomplete.",
                            Formula.DIFF,
                            count("this_month", "%votingplugin_total%"),
                            count("previous_month", "%votingplugin_lastmonthtotal%"),
                            count("total_votes", "%votingplugin_alltimetotal%")),
                    query(
                            "vote_streak",
                            "Calculate additional consecutive days to beat the best daily voting streak.",
                            Formula.RECORD,
                            count("daily", "%votingplugin_DailyVoteStreak%"),
                            count("record", "%votingplugin_BestDailyVoteStreak%")),
                    query(
                            "vote_points_budget",
                            "Estimate affordable reward units from own vote points and a given price. Purchase limits are outside scope.",
                            Formula.BUDGET,
                            count("points", "%votingplugin_Points%")));
        }
    }

    public static final class MineChess extends ExpansionProfile {
        public MineChess() {
            super(
                    "minechess",
                    "MineChess",
                    "minechess",
                    query(
                            "minechess_score",
                            "Calculate games and scoring percentage using one point per win and half per draw. This is not a ladder rating.",
                            Formula.CHESS,
                            count("wins", "%minechess_wins%"),
                            count("losses", "%minechess_loses%"),
                            count("draws", "%minechess_ties%")));
        }
    }

    public static final class Spark extends ExpansionProfile {
        public Spark() {
            super(
                    "spark",
                    "spark",
                    "spark",
                    query(
                            "spark_tps_trend",
                            "Compare five-second TPS minus one-minute TPS with a fifteen-minute baseline. Does not diagnose root cause.",
                            Formula.TPS,
                            tps("tps_5s", "%spark_tps_5s%"),
                            tps("tps_1m", "%spark_tps_1m%"),
                            tps("tps_15m", "%spark_tps_15m%")),
                    query(
                            "spark_tick_trend",
                            "Compare spark tick duration min, median, P95 and max over 10s and 1m and calculate median and P95 differences in milliseconds.",
                            Formula.DURATIONS,
                            duration("duration_10s", "%spark_tickduration_10s%"),
                            duration("duration_1m", "%spark_tickduration_1m%")));
        }
    }

    public static final class Plan extends ExpansionProfile {
        public Plan() {
            super(
                    "plan",
                    "Plan",
                    "plan",
                    query(
                            "plan_activity",
                            "Estimate active share of active plus AFK time from raw Plan durations. An initial cache miss can require a later retry.",
                            Formula.PROGRESS,
                            count("active", "%plan_player_time_active_raw%"),
                            count("afk", "%plan_player_time_afk_raw%")),
                    query(
                            "plan_ping",
                            "Compare average ping over the last day and week with a 30-day baseline. Uses historical Plan data.",
                            Formula.DIFF,
                            millis("day", "%plan_player_ping_average_day%"),
                            millis("week", "%plan_player_ping_average_week%"),
                            millis("month", "%plan_player_ping_average_month%")),
                    query(
                            "plan_sessions",
                            "Read latest and previous Plan session lengths in raw units and own session count.",
                            Formula.RAW,
                            count("sessions", "%plan_player_sessions_count%"),
                            count("latest", "%plan_player_latest_session_length_raw%"),
                            count("previous", "%plan_player_previous_session_length_raw%")));
        }
    }
}
