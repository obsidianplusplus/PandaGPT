package cn.panda.pandagpt.agent.tools;

import static cn.panda.pandagpt.agent.Schema.*;
import static cn.panda.pandagpt.agent.tools.InsightTools.*;

import java.util.*;
import org.bukkit.GameMode;
import org.bukkit.GameRules;
import org.bukkit.entity.Player;

final class InsightWorld {
    private InsightWorld() {}

    static void register(InsightTools c, InsightData d) {
        c.world(
                "respawn_policy",
                "Explain standard death and respawn behavior, inventory retention, pearl cleanup, chat and world spawn radius.",
                (p, a) -> Map.of(
                        "keep_inventory",
                        d.flag(p, () -> GameRules.KEEP_INVENTORY),
                        "immediate_respawn",
                        d.flag(p, () -> GameRules.IMMEDIATE_RESPAWN),
                        "ender_pearls_vanish",
                        d.flag(p, () -> GameRules.ENDER_PEARLS_VANISH_ON_DEATH),
                        "show_death_messages",
                        d.flag(p, () -> GameRules.SHOW_DEATH_MESSAGES),
                        "spawn_radius",
                        d.setting(p, () -> GameRules.RESPAWN_RADIUS),
                        "forgive_dead",
                        d.flag(p, () -> GameRules.FORGIVE_DEAD_PLAYERS)));
        c.world(
                "blast_policy",
                "Compare explosion drop decay by source and whether TNT, mob griefing and block drops are enabled.",
                (p, a) -> Map.of(
                        "tnt_explodes",
                        d.flag(p, () -> GameRules.TNT_EXPLODES),
                        "mob_griefing",
                        d.flag(p, () -> GameRules.MOB_GRIEFING),
                        "block_drops",
                        d.flag(p, () -> GameRules.BLOCK_DROPS),
                        "decay_tnt",
                        d.flag(p, () -> GameRules.TNT_EXPLOSION_DROP_DECAY),
                        "decay_block",
                        d.flag(p, () -> GameRules.BLOCK_EXPLOSION_DROP_DECAY),
                        "decay_mob",
                        d.flag(p, () -> GameRules.MOB_EXPLOSION_DROP_DECAY)));
        c.world(
                "farm_limits",
                "Diagnose crop and livestock automation constraints including random ticks, source conversion, cramming, vines and mob griefing.",
                (p, a) -> Map.of(
                        "random_tick_speed",
                        d.setting(p, () -> GameRules.RANDOM_TICK_SPEED),
                        "vine_spread",
                        d.flag(p, () -> GameRules.SPREAD_VINES),
                        "water_sources",
                        d.flag(p, () -> GameRules.WATER_SOURCE_CONVERSION),
                        "lava_sources",
                        d.flag(p, () -> GameRules.LAVA_SOURCE_CONVERSION),
                        "cramming_limit",
                        d.setting(p, () -> GameRules.MAX_ENTITY_CRAMMING),
                        "mob_griefing",
                        d.flag(p, () -> GameRules.MOB_GRIEFING),
                        "simulation_chunks",
                        p.getSimulationDistance()));
        c.world(
                "portal_wait",
                "Compare player portal cooldown with standard and creative Nether entry delays. No destination lookup.",
                (p, a) -> Map.of(
                        "cooldown_ticks",
                        p.getPortalCooldown(),
                        "mode",
                        p.getGameMode().name(),
                        "creative_delay_ticks",
                        d.setting(p, () -> GameRules.PLAYERS_NETHER_PORTAL_CREATIVE_DELAY),
                        "default_delay_ticks",
                        d.setting(p, () -> GameRules.PLAYERS_NETHER_PORTAL_DEFAULT_DELAY),
                        "allow_entering_nether",
                        d.flag(p, () -> GameRules.ALLOW_ENTERING_NETHER_USING_PORTALS)));
        c.world(
                "spawn_policy",
                "Check common mob farm blockers, spawners, player spawning participation, difficulty and loot rules.",
                (p, a) -> Map.of(
                        "difficulty",
                        p.getWorld().getDifficulty().name(),
                        "affects_spawning",
                        p.getAffectsSpawning(),
                        "spawn_mobs",
                        d.flag(p, () -> GameRules.SPAWN_MOBS),
                        "spawn_monsters",
                        d.flag(p, () -> GameRules.SPAWN_MONSTERS),
                        "spawners_work",
                        d.flag(p, () -> GameRules.SPAWNER_BLOCKS_WORK),
                        "mob_drops",
                        d.flag(p, () -> GameRules.MOB_DROPS),
                        "entity_drops",
                        d.flag(p, () -> GameRules.ENTITY_DROPS)));
        c.world(
                "weather_cycle",
                "Read weather progression and timer counters with personal weather override. No precise forecast.",
                (p, a) -> weather(p, d.flag(p, () -> GameRules.ADVANCE_WEATHER)));
        c.world(
                "sleep_vote",
                "Calculate sleepers required for a supplied eligible population using the current rule and inspect own sleep exemption. No player enumeration.",
                (p, a) -> sleep(
                        p,
                        d.setting(p, () -> GameRules.PLAYERS_SLEEPING_PERCENTAGE),
                        cn.panda.pandagpt.agent.tools.PlayerWorkbenchTools.number(a, "eligible", 1, 100000)),
                integer("eligible", "Number of eligible players in this world 1-100000", true));
        c.world(
                "damage_rules",
                "Check enabled environmental damage sources, void damage, PvP and fire spread restrictions.",
                (p, a) -> Map.of(
                        "fire",
                        d.flag(p, () -> GameRules.FIRE_DAMAGE),
                        "freezing",
                        d.flag(p, () -> GameRules.FREEZE_DAMAGE),
                        "drowning",
                        d.flag(p, () -> GameRules.DROWNING_DAMAGE),
                        "fall",
                        d.flag(p, () -> GameRules.FALL_DAMAGE),
                        "pvp",
                        d.flag(p, () -> GameRules.PVP),
                        "void_damage",
                        p.getWorld().isVoidDamageEnabled(),
                        "void_amount",
                        p.getWorld().getVoidDamageAmount(),
                        "fire_spread_radius",
                        d.setting(p, () -> GameRules.FIRE_SPREAD_RADIUS_AROUND_PLAYER)));
    }

    static Object weather(Player p, boolean advances) {
        var w = p.getWorld();
        return Map.of(
                "cycles",
                advances,
                "storm",
                w.hasStorm(),
                "thunder",
                w.isThundering(),
                "weather_counter_ticks",
                w.getWeatherDuration(),
                "thunder_counter_ticks",
                w.getThunderDuration(),
                "forced_clear_counter_ticks",
                w.getClearWeatherDuration(),
                "personal_override",
                Objects.toString(p.getPlayerWeather(), "none"),
                "scope",
                "World counters only. Personal and biome weather may differ.");
    }

    static Map<String, Object> sleep(Player p, int percent, int eligible) {
        long needed = Math.max(1L, Math.ceilDiv((long) eligible * percent, 100L));
        return Map.of(
                "eligible_as_supplied",
                eligible,
                "percentage",
                percent,
                "required_under_standard_rules",
                needed,
                "possible_by_count",
                needed <= eligible,
                "self_ignored",
                p.isSleepingIgnored(),
                "self_asleep",
                p.isSleeping(),
                "self_spectator",
                p.getGameMode() == GameMode.SPECTATOR,
                "beds_work",
                p.getWorld().isBedWorks());
    }
}
