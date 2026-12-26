package cn.panda.pandagpt.agent.tools;

import static cn.panda.pandagpt.agent.Schema.*;

import cn.panda.pandagpt.ChatGPTIntegration;
import cn.panda.pandagpt.agent.AgentTool;
import cn.panda.pandagpt.agent.ToolResult;
import cn.panda.pandagpt.vision.BlockRaycaster;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import java.util.*;
import java.util.function.BiFunction;
import org.bukkit.*;
import org.bukkit.entity.Player;

/** Small world reads and coordinate calculations. No distant block, biome, path or chunk search. */
public final class FieldTools {
    private static final Gson JSON = new Gson();

    private FieldTools() {}

    public static List<AgentTool> create(ChatGPTIntegration plugin) {
        return List.of(
                live(
                        plugin,
                        "dimension_traits",
                        "How does the current dimension behave? Beds, anchors, sleep rules, fixed time, ceiling, world coordinate scale and PvP flag. Local rules may override these defaults.",
                        object(),
                        (p, a) -> traits(
                                p.getWorld(),
                                p.getWorld().getGameRuleValue(GameRules.PLAYERS_SLEEPING_PERCENTAGE),
                                p.getWorld().getGameRuleValue(GameRules.PVP))),
                live(
                        plugin,
                        "border_clearance",
                        "Signed clearance to the nearest edge of the world and personal border here or at a given X/Z. Negative means outside. No teleport or terrain lookup.",
                        object(
                                integer("x", "Optional absolute block X, give both coordinates", false),
                                integer("z", "Optional absolute block Z", false)),
                        FieldTools::border),
                live(
                        plugin,
                        "altitude_range",
                        "Current feet Y, world build limits, vertical headroom and whether a proposed height fits from a chosen base. Ignores obstacles and protection.",
                        object(
                                integer("height", "Optional number of full blocks, 1-4096", false),
                                integer("base_y", "Optional bottom block Y, defaults to current feet", false)),
                        FieldTools::height),
                live(
                        plugin,
                        "daylight_window",
                        "Time left until sunset, night, sunrise or next day. Reports frozen time and nominal ticks, not a wall-clock guarantee.",
                        object(),
                        (p, a) -> clock(
                                p.getWorld().getTime(),
                                p.getWorld().isFixedTime(),
                                p.getWorld().getGameRuleValue(GameRules.ADVANCE_TIME))),
                live(
                        plugin,
                        "local_climate",
                        "Local biome temperature, humidity, sky vs block light and player weather override at the feet. Does not predict exact snow or spawning.",
                        object(),
                        FieldTools::climate),
                live(
                        plugin,
                        "compass_bearing",
                        "Direction, turn and horizontal distance to the player's Bukkit compass target. Not lodestone, recovery compass, or held item data.",
                        object(),
                        FieldTools::compass),
                live(
                        plugin,
                        "chunk_layout",
                        "Find chunk bounds, section, local coordinates and region for the current or supplied X/Z. Never loads that chunk.",
                        object(
                                integer("x", "Optional block X, supply together with Z", false),
                                integer("z", "Optional block Z", false)),
                        (p, a) -> {
                            Location here = p.getLocation();
                            pair(a);
                            return chunk(
                                    optional(a, "x", here.getBlockX(), -30000000, 30000000),
                                    optional(a, "z", here.getBlockZ(), -30000000, 30000000),
                                    here.getBlockY());
                        }),
                live(
                        plugin,
                        "local_offset",
                        "Convert player-relative forward/right/up blocks to absolute coordinates. Uses horizontal yaw, ignoring pitch. Does not check terrain.",
                        object(
                                integer("forward", "Signed horizontal blocks ahead, -30000..30000", true),
                                integer("right", "Signed blocks to the right, default 0", false),
                                integer("up", "Signed vertical blocks, default 0", false)),
                        (p, a) -> offset(
                                p.getLocation(),
                                num(a, "forward", -30000, 30000),
                                optional(a, "right", 0, -30000, 30000),
                                optional(a, "up", 0, -4096, 4096))),
                live(
                        plugin,
                        "travel_waypoints",
                        "Divide a straight horizontal trip from here to X/Z into equal legs no longer than a requested interval before rounding. Up to 16 checkpoints per page, no path search.",
                        object(
                                integer("x", "Destination X", true),
                                integer("z", "Destination Z", true),
                                integer("interval", "Max nominal leg length, 1-100000 blocks", true),
                                integer("offset", "Zero-based checkpoint offset", false)),
                        (p, a) -> waypoints(
                                p.getLocation(),
                                num(a, "x", -30000000, 30000000),
                                num(a, "z", -30000000, 30000000),
                                num(a, "interval", 1, 100000),
                                optional(a, "offset", 0, 0, 100000000))));
    }

    private static AgentTool live(
            ChatGPTIntegration plugin,
            String name,
            String description,
            JsonObject schema,
            BiFunction<Player, JsonObject, Object> reader) {
        return AgentTool.readOnlyOf(
                name,
                description,
                schema,
                p -> plugin.settings().environmentEnabled() && p.isOnline() && p.hasPermission("pandagpt.use"),
                null,
                (ctx, args) -> {
                    if (!ctx.player().isOnline()
                            || !ctx.player().hasPermission("pandagpt.use")
                            || ctx.turn() == null
                            || !ctx.turn().player().equals(ctx.player().getUniqueId()))
                        return ToolResult.error("Caller unavailable.");
                    if (!plugin.settings().environmentEnabled()) return ToolResult.error("Environment reads disabled.");
                    try {
                        return ToolResult.ok(JSON.toJson(reader.apply(ctx.player(), args)));
                    } catch (IllegalArgumentException ex) {
                        return ToolResult.error(ex.getMessage());
                    }
                });
    }

    static int num(JsonObject args, String key, int min, int max) {
        var raw = args.get(key);
        if (raw == null
                || !raw.isJsonPrimitive()
                || raw.getAsJsonPrimitive().isBoolean()
                || !raw.getAsString().matches("-?[0-9]{1,10}(?:\\.0{1,8})?"))
            throw new IllegalArgumentException("Expected integer " + key + " in " + min + ".." + max);
        int n = number(args, key, Integer.MIN_VALUE);
        if (n < min || n > max) throw new IllegalArgumentException(key + " out of range " + min + ".." + max);
        return n;
    }

    static int optional(JsonObject a, String key, int fallback, int min, int max) {
        return a.has(key) ? num(a, key, min, max) : fallback;
    }

    private static void pair(JsonObject a) {
        if (a.has("x") != a.has("z")) throw new IllegalArgumentException("Pass both x and z or neither.");
    }

    static Object traits(World w, Integer sleep, Boolean pvp) {
        return Map.of(
                "environment",
                w.getEnvironment().name(),
                "bed_works",
                w.isBedWorks(),
                "anchor_works",
                w.isRespawnAnchorWorks(),
                "sleep_percentage",
                String.valueOf(sleep),
                "fixed_time",
                w.isFixedTime(),
                "ceiling",
                w.hasCeiling(),
                "skylight",
                w.hasSkyLight(),
                "coordinate_scale",
                w.getCoordinateScale(),
                "world_pvp",
                String.valueOf(pvp),
                "logical_height",
                w.getLogicalHeight());
    }

    private static Object border(Player p, JsonObject a) {
        pair(a);
        var l = p.getLocation();
        double x = a.has("x") ? num(a, "x", -30000000, 30000000) + .5 : l.getX();
        double z = a.has("z") ? num(a, "z", -30000000, 30000000) + .5 : l.getZ();
        var map = new LinkedHashMap<String, Object>();
        map.put("point_xz", List.of(x, z));
        map.put("world", clearance(p.getWorld().getWorldBorder(), x, z));
        var personal = p.getWorldBorder();
        if (personal != null) map.put("personal_display", clearance(personal, x, z));
        return map;
    }

    static Object clearance(WorldBorder b, double x, double z) {
        var c = b.getCenter();
        double half = b.getSize() / 2, dx = x - c.getX(), dz = z - c.getZ();
        return Map.of(
                "edge_clearance",
                half - Math.max(Math.abs(dx), Math.abs(dz)),
                "closest_or_exceeded",
                Math.abs(dx) >= Math.abs(dz) ? dx < 0 ? "west" : "east" : dz < 0 ? "north" : "south",
                "warning_distance",
                b.getWarningDistance());
    }

    private static Object height(Player p, JsonObject a) {
        World w = p.getWorld();
        int y = p.getLocation().getBlockY(),
                base = optional(a, "base_y", y, -100000, 100000),
                h = optional(a, "height", 1, 1, 4096);
        return Map.of(
                "feet_y",
                y,
                "min_build_y",
                w.getMinHeight(),
                "max_build_y",
                w.getMaxHeight() - 1,
                "start",
                base,
                "top_inclusive",
                base + h - 1,
                "fits_vertical_bounds",
                base >= w.getMinHeight() && base + h <= w.getMaxHeight(),
                "available_above_base_including_base",
                base < w.getMinHeight() ? 0 : Math.max(0, w.getMaxHeight() - base));
    }

    static Object clock(long time, boolean fixed, Boolean advances) {
        long t = Math.floorMod(time, 24000L);
        if (fixed || !Boolean.TRUE.equals(advances))
            return Map.of(
                    "world_time",
                    t,
                    "fixed_dimension",
                    fixed,
                    "advance_time",
                    String.valueOf(advances),
                    "countdown_available",
                    false);
        var m = new LinkedHashMap<String, Object>();
        m.put("world_time", t);
        m.put("phase", t < 12000 ? "day" : t < 13000 ? "sunset" : t < 23000 ? "night" : "sunrise");
        for (var entry : Map.of("day", 0, "sunset", 12000, "night", 13000, "sunrise", 23000)
                .entrySet()) {
            long delta = Math.floorMod(entry.getValue() - t, 24000);
            m.put("ticks_until_" + entry.getKey(), delta == 0 ? 24000 : delta);
        }
        m.put("scope", "Next boundary at standard progression. Sleep and time changes can skip ticks.");
        return m;
    }

    private static Object climate(Player p, JsonObject a) {
        Location l = p.getLocation();
        World w = p.getWorld();
        int x = l.getBlockX() >> 4, z = l.getBlockZ() >> 4;
        if (!p.getSentChunkKeys().contains(BlockRaycaster.chunkKey(x, z))
                || !w.isChunkLoaded(x, z)
                || l.getBlockY() < w.getMinHeight()
                || l.getBlockY() >= w.getMaxHeight())
            throw new IllegalArgumentException("Current block is outside sampled bounds.");
        var b = w.getBlockAt(l.getBlockX(), l.getBlockY(), l.getBlockZ());
        var weather = p.getPlayerWeather();
        return Map.of(
                "temperature",
                b.getTemperature(),
                "humidity",
                b.getHumidity(),
                "sky_light",
                b.getLightFromSky(),
                "block_light",
                b.getLightFromBlocks(),
                "world_storm",
                w.hasStorm(),
                "personal_override",
                weather == null ? "none" : weather.name());
    }

    private static Object compass(Player p, JsonObject a) {
        var target = p.getCompassTarget();
        var here = p.getLocation();
        if (target == null || target.getWorld() == null || !target.getWorld().equals(here.getWorld()))
            throw new IllegalArgumentException("No same-world compass target.");
        double x = target.getX() - here.getX(), z = target.getZ() - here.getZ(), distance = Math.hypot(x, z);
        if (distance < .01) return Map.of("at_target_xz", true);
        double yaw = Math.toDegrees(Math.atan2(-x, z));
        return Map.of(
                "target_xz",
                List.of(target.getX(), target.getZ()),
                "horizontal_blocks",
                distance,
                "yaw",
                yaw,
                "turn_right_degrees_signed",
                Math.IEEEremainder(yaw - here.getYaw(), 360));
    }

    static Object chunk(int x, int z, int y) {
        return Map.of(
                "chunk_xz",
                List.of(x >> 4, z >> 4),
                "local_xz",
                List.of(x & 15, z & 15),
                "min_xz",
                List.of(x & ~15, z & ~15),
                "max_xz",
                List.of(x | 15, z | 15),
                "region_xz",
                List.of(x >> 9, z >> 9),
                "at_current_y_section",
                y >> 4);
    }

    static Object offset(Location l, int forward, int right, int up) {
        double a = Math.toRadians(l.getYaw());
        double sin = Math.sin(a), cos = Math.cos(a);
        // Round cardinal directions exactly before flooring to a block coordinate.
        if (Math.abs(sin) < 1e-12) sin = 0;
        if (Math.abs(cos) < 1e-12) cos = 0;
        double x = l.getX() - forward * sin - right * cos, z = l.getZ() + forward * cos - right * sin;
        return Map.of(
                "xyz", List.of(x, l.getY() + up, z), "block_xyz", List.of((int) Math.floor(x), l.getBlockY() + up, (int)
                        Math.floor(z)));
    }

    static Map<String, Object> waypoints(Location here, int x, int z, int interval, int offset) {
        double dx = x - here.getX(), dz = z - here.getZ();
        int count = (int) Math.ceil(Math.hypot(dx, dz) / interval);
        if (offset >= count && offset != 0) throw new IllegalArgumentException("Checkpoint offset outside route.");
        List<List<Long>> part = new ArrayList<>();
        int end = Math.min(count, offset + 16);
        for (int i = offset + 1; i <= end; i++) {
            double t = (double) i / count;
            part.add(List.of(Math.round(here.getX() + dx * t), Math.round(here.getZ() + dz * t)));
        }
        return Map.of(
                "legs", count, "checkpoints_xz", part, "next_offset", end < count ? end : -1, "terrain_checked", false);
    }
}
