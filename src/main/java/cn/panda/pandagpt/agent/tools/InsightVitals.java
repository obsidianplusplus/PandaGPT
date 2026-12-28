package cn.panda.pandagpt.agent.tools;

import static cn.panda.pandagpt.agent.Schema.*;
import static cn.panda.pandagpt.agent.tools.InsightTools.*;
import static cn.panda.pandagpt.agent.tools.PlayerWorkbenchTools.*;

import com.google.gson.JsonObject;
import java.util.*;
import org.bukkit.GameRules;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Player;

final class InsightVitals {
    private InsightVitals() {}

    static void register(InsightTools c, InsightData d) {
        c.world(
                "regen_diagnosis",
                "Investigate stalled natural healing using hunger, saturation, health, local rule and player-specific regeneration intervals.",
                (p, a) -> regeneration(p, d));
        c.read(
                "reach_check",
                "Compare an optional proposed distance with the player's effective block and entity interaction attributes. No ray trace.",
                (p, a) -> reach(p, a, d),
                integer("distance", "Optional distance in whole blocks 0-1024", false));
        c.world(
                "fall_exposure",
                "Compare a planned drop or current fall with the player's safe distance, gravity and world rule. Does not predict landing damage.",
                (p, a) -> fall(p, a, d),
                integer("drop", "Optional hypothetical drop in blocks 0-4096", false));
        c.read(
                "hurt_window",
                "Show post-hit immunity counters, retained damage and embedded projectiles. No attacker data.",
                (p, a) -> Map.of(
                        "no_damage_ticks",
                        p.getNoDamageTicks(),
                        "normal_max",
                        p.getMaximumNoDamageTicks(),
                        "last_damage",
                        p.getLastDamage(),
                        "arrows_in_body",
                        p.getArrowsInBody(),
                        "bee_stingers",
                        p.getBeeStingersInBody(),
                        "scope",
                        "Counters do not guarantee immunity to the next hit."));
        c.read(
                "use_progress",
                "Diagnose a held item's active use, hand, elapsed and remaining ticks, blocking or Riptide.",
                (p, a) -> using(p));
        c.read(
                "pose_fit",
                "Check the player's current bounding dimensions against an axis-aligned opening. No path or collision scan.",
                (p, a) -> fit(p, a, d),
                integer("width", "Gap width in sixteenths of a block, default 16", false),
                integer("height", "Gap height in sixteenths, default 32", false));
        c.world(
                "warden_alarm",
                "Read own Warden warning level, elapsed and cooldown counters and local Warden spawning rule.",
                (p, a) -> Map.of(
                        "warning_level",
                        p.getWardenWarningLevel(),
                        "warning_cooldown_ticks",
                        p.getWardenWarningCooldown(),
                        "ticks_since_warning",
                        p.getWardenTimeSinceLastWarning(),
                        "spawn_wardens",
                        d.flag(p, () -> GameRules.SPAWN_WARDENS),
                        "limit",
                        "No sensor, shrieker or spawn prediction."));
        c.read(
                "underwater_work",
                "Diagnose underwater mining and breathing from submerged status, movement and mining attributes.",
                (p, a) -> Map.of(
                        "submerged",
                        p.isUnderWater(),
                        "swimming",
                        p.isSwimming(),
                        "breathes_underwater",
                        p.canBreatheUnderwater(),
                        "oxygen_bonus",
                        d.attr(p, () -> Attribute.OXYGEN_BONUS),
                        "submerged_mining_speed",
                        d.attr(p, () -> Attribute.SUBMERGED_MINING_SPEED),
                        "block_break_speed",
                        d.attr(p, () -> Attribute.BLOCK_BREAK_SPEED),
                        "mining_efficiency",
                        d.attr(p, () -> Attribute.MINING_EFFICIENCY),
                        "water_movement_efficiency",
                        d.attr(p, () -> Attribute.WATER_MOVEMENT_EFFICIENCY)));
        c.world(
                "locator_bounds",
                "Diagnose personal locator bar send and receive range and sneak state. No other player locations.",
                (p, a) -> Map.of(
                        "locator_rule",
                        d.flag(p, () -> GameRules.LOCATOR_BAR),
                        "send_range",
                        d.attr(p, () -> Attribute.WAYPOINT_TRANSMIT_RANGE),
                        "receive_range",
                        d.attr(p, () -> Attribute.WAYPOINT_RECEIVE_RANGE),
                        "sneaking",
                        p.isSneaking(),
                        "scope",
                        "Visibility also depends on equipment and other filters."));
        c.world(
                "render_budget",
                "Compare client requested distance, personal server view and simulation distance with actual sent chunk count.",
                (p, a) -> Map.of(
                        "client_chunks",
                        p.getClientViewDistance(),
                        "server_chunks",
                        p.getViewDistance(),
                        "simulation_chunks",
                        p.getSimulationDistance(),
                        "sent_chunk_count",
                        p.getSentChunkKeys().size(),
                        "scope",
                        "No terrain or FPS sampled."));
    }

    static Object regeneration(Player p, InsightData d) {
        boolean rule = d.flag(p, () -> GameRules.NATURAL_HEALTH_REGENERATION);
        double max = d.attr(p, () -> Attribute.MAX_HEALTH);
        var blockers = new ArrayList<String>();
        if (!rule) blockers.add("world rule disabled");
        if (p.isDead()) blockers.add("dead");
        if (p.getHealth() >= max) blockers.add("already full");
        if (p.getFoodLevel() < 18) blockers.add("below standard hunger threshold");
        return Map.of(
                "health",
                p.getHealth(),
                "maximum",
                max,
                "food",
                p.getFoodLevel(),
                "saturation",
                p.getSaturation(),
                "exhaustion",
                p.getExhaustion(),
                "saturated_rate_ticks",
                p.getSaturatedRegenRate(),
                "regular_rate_ticks",
                p.getUnsaturatedRegenRate(),
                "standard_blockers",
                blockers,
                "scope",
                "Ordinary survival assumptions. Other healing and server overrides excluded.");
    }

    static Object reach(Player p, JsonObject a, InsightData d) {
        double block = d.attr(p, () -> Attribute.BLOCK_INTERACTION_RANGE),
                entity = d.attr(p, () -> Attribute.ENTITY_INTERACTION_RANGE);
        var out = new LinkedHashMap<String, Object>();
        out.put("block_reach", block);
        out.put("entity_reach", entity);
        if (a.has("distance")) {
            int n = PlayerWorkbenchTools.number(a, "distance", 0, 1024);
            out.put("block_range_margin", block - n);
            out.put("entity_range_margin", entity - n);
        }
        out.put("scope", "Attribute thresholds only. No game-mode, visibility, item override or hit box check.");
        return out;
    }

    static Object fall(Player p, JsonObject a, InsightData d) {
        double safe = d.attr(p, () -> Attribute.SAFE_FALL_DISTANCE);
        double drop = a.has("drop") ? PlayerWorkbenchTools.number(a, "drop", 0, 4096) : p.getFallDistance();
        return Map.of(
                "distance",
                drop,
                "hypothetical",
                a.has("drop"),
                "safe_distance_attribute",
                safe,
                "excess_distance",
                Math.max(0, drop - safe),
                "multiplier",
                d.attr(p, () -> Attribute.FALL_DAMAGE_MULTIPLIER),
                "gravity",
                d.attr(p, () -> Attribute.GRAVITY),
                "fall_damage_rule",
                d.flag(p, () -> GameRules.FALL_DAMAGE),
                "currently_gliding",
                p.isGliding(),
                "limit",
                "No landing, potion, armor or survival guarantee.");
    }

    static Object using(Player p) {
        if (!p.hasActiveItem()) return Map.of("active", false, "blocking", p.isBlocking(), "riptide", p.isRiptiding());
        int used = p.getActiveItemUsedTime(), remaining = p.getActiveItemRemainingTime();
        return Map.of(
                "active",
                true,
                "hand",
                p.getActiveItemHand().name(),
                "item",
                p.getActiveItem().getType().name(),
                "used_ticks",
                used,
                "remaining_ticks",
                remaining,
                "blocking",
                p.isBlocking(),
                "riptide",
                p.isRiptiding(),
                "scope",
                "Use duration can be longer than charge time or interrupted.");
    }

    static Map<String, Object> fit(Player p, JsonObject a, InsightData d) {
        var box = p.getBoundingBox();
        double w = value(a, "width", 16, 1, 4096) / 16d, h = value(a, "height", 32, 1, 4096) / 16d;
        double playerWidth = Math.max(box.getWidthX(), box.getWidthZ());
        return Map.of(
                "pose",
                p.getPose().name(),
                "scale",
                d.attr(p, () -> Attribute.SCALE),
                "current_width",
                playerWidth,
                "current_height",
                box.getHeight(),
                "horizontal_margin",
                w - playerWidth,
                "vertical_margin",
                h - box.getHeight(),
                "fits_dimensions",
                w >= playerWidth && h >= box.getHeight(),
                "limit",
                "Dimensions only. Excludes collision, slopes, alignment and pose changes.");
    }
}
