package cn.panda.pandagpt.agent.tools;

import static cn.panda.pandagpt.agent.Schema.*;
import static cn.panda.pandagpt.agent.tools.PlayerWorkbenchTools.*;
import static org.bukkit.Statistic.*;

import cn.panda.pandagpt.features.SessionStats;
import java.util.*;
import org.bukkit.Material;
import org.bukkit.Statistic;
import org.bukkit.entity.Player;

final class InsightHistory {
    private InsightHistory() {}

    static void register(InsightTools c) {
        c.read(
                "transport_mix",
                "Rank lifetime vehicle and gliding distance by mode in metres. Excludes walking and swimming.",
                (p, a) -> transport(p));
        c.read(
                "station_history",
                "Rank workstation interactions. These counters do not count product output.",
                (p, a) -> rank(
                        p,
                        CRAFTING_TABLE_INTERACTION,
                        FURNACE_INTERACTION,
                        INTERACT_WITH_ANVIL,
                        INTERACT_WITH_BLAST_FURNACE,
                        BREWINGSTAND_INTERACTION,
                        INTERACT_WITH_CAMPFIRE,
                        INTERACT_WITH_CARTOGRAPHY_TABLE,
                        INTERACT_WITH_GRINDSTONE,
                        INTERACT_WITH_LECTERN,
                        INTERACT_WITH_LOOM,
                        INTERACT_WITH_SMITHING_TABLE,
                        INTERACT_WITH_SMOKER,
                        INTERACT_WITH_STONECUTTER));
        c.read(
                "raid_ledger",
                "Compare personal raid triggers, wins and bell rings as separate lifetime counters.",
                (p, a) -> Map.of(
                        "raids_triggered",
                        count(p, RAID_TRIGGER),
                        "wins",
                        count(p, RAID_WIN),
                        "bell_rings",
                        count(p, BELL_RING),
                        "scope",
                        "Lifetime personal counters. Wins include raids started by others, so no win rate inferred."));
        c.read(
                "damage_ledger",
                "Audit lifetime shield blocking, absorption, resistance, incoming and outgoing damage counters without double-counting.",
                (p, a) -> Map.of(
                        "raw_counters",
                        rank(
                                p,
                                DAMAGE_TAKEN,
                                DAMAGE_DEALT,
                                DAMAGE_ABSORBED,
                                DAMAGE_BLOCKED_BY_SHIELD,
                                DAMAGE_RESISTED,
                                DAMAGE_DEALT_ABSORBED,
                                DAMAGE_DEALT_RESISTED),
                        "scope",
                        "Raw statistic units. Counters may overlap and are not hearts."));
        c.read(
                "trade_conversion",
                "Compare villager talks with trades and estimate transactions per conversation.",
                (p, a) -> trade(p));
        c.read(
                "harvest_profile",
                "Compare ore sources by mined blocks, combine stone variants and rank top families. No drop amounts inferred.",
                (p, a) -> ores(p));
        c.read(
                "milestone_gap",
                "Measure progress toward a lifetime statistic target and the next repeatable milestone. Counts only.",
                (p, a) -> gap(p, word(a, "metric"), PlayerWorkbenchTools.number(a, "goal", 1, 1000000000)),
                choice(
                        "metric",
                        "Tracked event",
                        true,
                        "jumps",
                        "breeding",
                        "fish",
                        "trades",
                        "raid_wins",
                        "enchantments",
                        "kills",
                        "targets",
                        "records",
                        "flower_pots"),
                integer("goal", "Milestone interval 1-1000000000", true));
        c.read(
                "survival_streak",
                "Compare time since rest and death with cumulative play time and recorded sleep counts.",
                (p, a) -> Map.of(
                        "since_death_ticks",
                        count(p, TIME_SINCE_DEATH),
                        "since_rest_ticks",
                        count(p, TIME_SINCE_REST),
                        "normal_bed_sleeps",
                        count(p, SLEEP_IN_BED),
                        "straw_bed_sleeps",
                        count(p, SLEEP_IN_STRAW_BED),
                        "lifetime_play_ticks",
                        count(p, PLAY_ONE_MINUTE),
                        "scope",
                        "20 ticks per nominal second. Does not prove phantom eligibility."));
    }

    static long count(Player p, Statistic statistic) {
        int n = p.getStatistic(statistic);
        if (n < 0) throw new InvalidInput("Negative statistic unavailable.");
        return n;
    }

    static Map<String, Long> rank(Player p, Statistic... ids) {
        var values = new TreeMap<String, Long>();
        for (var stat : ids) values.put(stat.name(), count(p, stat));
        return desc(values);
    }

    private static Map<String, Long> desc(Map<String, Long> values) {
        var sorted = new LinkedHashMap<String, Long>();
        values.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                .forEach(e -> sorted.put(e.getKey(), e.getValue()));
        return sorted;
    }

    static Object transport(Player p) {
        var cm = rank(
                p,
                HORSE_ONE_CM,
                BOAT_ONE_CM,
                MINECART_ONE_CM,
                STRIDER_ONE_CM,
                PIG_ONE_CM,
                NAUTILUS_ONE_CM,
                HAPPY_GHAST_ONE_CM,
                AVIATE_ONE_CM);
        var metres = new LinkedHashMap<String, Double>();
        cm.forEach((key, n) -> metres.put(key.replace("_ONE_CM", ""), n / 100d));
        return Map.of(
                "ranked_metres",
                metres,
                "sum_of_listed_metres",
                cm.values().stream().mapToLong(v -> v).sum() / 100d);
    }

    static Object trade(Player p) {
        long talks = count(p, TALKED_TO_VILLAGER), trades = count(p, TRADED_WITH_VILLAGER);
        return Map.of(
                "talks",
                talks,
                "trades",
                trades,
                "trades_per_talk",
                talks > 0 ? decimal((double) trades / talks) : "undefined",
                "scope",
                "Transactions and talks can differ. This is not a success percentage.");
    }

    static Object ores(Player p) {
        var totals = new TreeMap<String, Long>();
        long deep = 0, total = 0;
        for (Material ore : SessionStats.ORES) {
            long n = p.getStatistic(MINE_BLOCK, ore);
            if (n < 0) throw new InvalidInput("Invalid ore statistics.");
            String key = ore.name();
            if (key.startsWith("DEEPSLATE_")) deep += n;
            total += n;
            totals.merge(key.replace("DEEPSLATE_", ""), n, Long::sum);
        }
        return Map.of("ranked_mined_blocks", desc(totals), "deepslate_variant_blocks", deep, "tracked_total", total);
    }

    static Map<String, Object> gap(Player p, String metric, int goal) {
        var stat = switch (metric) {
            case "jumps" -> JUMP;
            case "breeding" -> ANIMALS_BRED;
            case "fish" -> FISH_CAUGHT;
            case "trades" -> TRADED_WITH_VILLAGER;
            case "raid_wins" -> RAID_WIN;
            case "enchantments" -> ITEM_ENCHANTED;
            case "kills" -> MOB_KILLS;
            case "targets" -> TARGET_HIT;
            case "records" -> RECORD_PLAYED;
            case "flower_pots" -> FLOWER_POTTED;
            default -> throw new InvalidInput("Unknown milestone.");
        };
        long n = count(p, stat);
        return Map.of(
                "stat",
                stat.name(),
                "total",
                n,
                "target",
                goal,
                "missing",
                Math.max(0, goal - n),
                "completed_intervals",
                n / goal,
                "next_multiple",
                (n / goal + 1) * goal,
                "to_next_multiple",
                goal - n % goal);
    }
}
