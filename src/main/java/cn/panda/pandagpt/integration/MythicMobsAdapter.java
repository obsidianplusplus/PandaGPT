package cn.panda.pandagpt.integration;

import static cn.panda.pandagpt.agent.Schema.*;
import static cn.panda.pandagpt.integration.VerifiedPublicApi.*;

import cn.panda.pandagpt.ChatGPTIntegration;
import cn.panda.pandagpt.agent.AgentTool;
import cn.panda.pandagpt.agent.ToolResult;
import cn.panda.pandagpt.vision.BlockRaycaster;
import com.google.gson.JsonObject;
import java.lang.reflect.Method;
import java.util.*;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.BoundingBox;

/** Visible living mobs in the player's current world. No configuration, spawners or global mob list. */
public final class MythicMobsAdapter extends GameplayAdapter<MythicMobsAdapter.Api> {
    private static final int MAX_CANDIDATES = 128, MAX_CHECKS = 24, MAX_ROWS = 8;

    public MythicMobsAdapter() {
        super("MythicMobs");
    }

    public String id() {
        return "mythicmobs";
    }

    record Api(Method helper, Method mob, Method level, Method display, Method type, Method internal) {}

    Api bind(Class<?> plugin, Resolver classes) throws ReflectiveOperationException {
        var helper = getter(plugin, "getAPIHelper");
        var mob = getter(helper.getReturnType(), "getMythicMobInstance", Entity.class);
        var active = mob.getReturnType();
        var type = getter(active, "getType");
        return new Api(
                helper,
                mob,
                method(active, "getLevel", double.class, false),
                method(active, "getDisplayName", String.class, false),
                type,
                method(type.getReturnType(), "getInternalName", String.class, false));
    }

    public List<AgentTool> tools(ChatGPTIntegration plugin) {
        return List.of(read(
                "mythicmobs_nearby",
                "Identify nearby tracked MythicMobs with line of sight, internal type, displayed name, level and distance. A bounded scan, never proof of safety.",
                object(integer("radius", "1–16 blocks, default 12", false)),
                "pandagpt.mythicmobs",
                this::nearby));
    }

    private ToolResult nearby(Player p, JsonObject args, Api a, Plugin owner) throws ReflectiveOperationException {
        int radius;
        try {
            radius = args.has("radius") ? positive(args, "radius", 16) : 12;
        } catch (ArithmeticException | IllegalArgumentException bad) {
            return ToolResult.error("Use a whole radius from 1 to 16.");
        }
        var origin = p.getEyeLocation();
        var world = p.getWorld();
        var sent = p.getSentChunkKeys();
        int[] scanned = {0};
        var candidates = world.getNearbyEntities(
                BoundingBox.of(origin, radius, radius, radius),
                e -> scanned[0]++ < MAX_CANDIDATES && e instanceof LivingEntity && !(e instanceof Player));
        var helper = a.helper.invoke(owner);
        var rows = new ArrayList<Map<String, Object>>();
        int checked = 0;
        boolean partial = scanned[0] > MAX_CANDIDATES;
        for (Entity e : candidates) {
            if (checked >= MAX_CHECKS || rows.size() >= MAX_ROWS) {
                partial = true;
                break;
            }
            checked++;
            if (!(e instanceof LivingEntity living)
                    || e instanceof Player
                    || !e.isValid()
                    || e.isInvisible()
                    || !e.isTrackedBy(p)
                    || !p.canSee(e)) continue;
            Location location = living.getEyeLocation();
            if (world != location.getWorld()
                    || origin.distanceSquared(location) > radius * radius
                    || !sentPath(origin, location, sent)
                    || !p.hasLineOfSight(e)) continue;
            Object active = a.mob.invoke(helper, e);
            if (active == null) continue;
            double level = (double) a.level.invoke(active);
            if (!Double.isFinite(level)) return unavailable();
            rows.add(Map.of(
                    "id",
                    NpcShopReadSupport.text((String) a.internal.invoke(a.type.invoke(active))),
                    "name",
                    NpcShopReadSupport.text((String) a.display.invoke(active)),
                    "level",
                    level,
                    "distance_blocks",
                    Math.round(origin.distance(location) * 10) / 10.0));
        }
        rows.sort(Comparator.comparingDouble(row -> (double) row.get("distance_blocks")));
        return ToolResult.ok(JSON.toJson(Map.of(
                "visible_mythic_mobs",
                rows,
                "partial",
                partial,
                "scope",
                "tracked nearby mobs with line of sight, any direction. Empty is not proof of safety.")));
    }

    private static boolean sentPath(Location start, Location end, Set<Long> sent) {
        int x1 = start.getBlockX() >> 4,
                x2 = end.getBlockX() >> 4,
                z1 = start.getBlockZ() >> 4,
                z2 = end.getBlockZ() >> 4;
        for (int x = Math.min(x1, x2); x <= Math.max(x1, x2); x++)
            for (int z = Math.min(z1, z2); z <= Math.max(z1, z2); z++)
                if (!sent.contains(BlockRaycaster.chunkKey(x, z))
                        || !start.getWorld().isChunkLoaded(x, z)) return false;
        return true;
    }
}
