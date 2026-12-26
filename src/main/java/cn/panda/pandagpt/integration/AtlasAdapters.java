package cn.panda.pandagpt.integration;

import static cn.panda.pandagpt.integration.VerifiedPublicApi.method;

import cn.panda.pandagpt.ChatGPTIntegration;
import cn.panda.pandagpt.agent.*;
import com.google.gson.Gson;
import java.util.*;
import org.bukkit.World;
import org.bukkit.entity.*;
import org.bukkit.plugin.Plugin;

/** Typed, closed list of public API lookups. No class, method, plugin or player is supplied by the model. */
public final class AtlasAdapters {
    private AtlasAdapters() {}

    private static final Gson JSON = new Gson();

    @FunctionalInterface
    interface Types {
        Class<?> type(String name) throws ClassNotFoundException;
    }

    @FunctionalInterface
    interface Read {
        Object query(Player player) throws ReflectiveOperationException;
    }

    record Query(String name, String description, String permission) {}

    abstract static class Link implements Integration {
        private final String id, plugin;
        private final List<Query> queries;
        private Plugin owner;
        private Map<String, Read> readers = Map.of();

        Link(String id, String plugin, Query... queries) {
            this.id = id;
            this.plugin = plugin;
            this.queries = List.of(queries);
        }

        public final String id() {
            return id;
        }

        abstract Map<String, Read> bind(Types types, Plugin installed) throws ReflectiveOperationException;

        public final void validate(Plugin installed) throws ReflectiveOperationException {
            if (installed == null) throw new ClassNotFoundException(plugin);
            install(installed, n -> Class.forName(n, false, installed.getClass().getClassLoader()));
        }

        final void install(Plugin installed, Types types) throws ReflectiveOperationException {
            var bound = bind(types, installed);
            if (!queries.stream().allMatch(q -> bound.containsKey(q.name()))) throw new NoSuchMethodException(id);
            readers = Map.copyOf(bound);
            owner = installed;
        }

        private boolean allowed(Player p, Query q) {
            return owner != null
                    && owner.isEnabled()
                    && p.isOnline()
                    && p.hasPermission("pandagpt.use")
                    && (q.permission().isEmpty() || p.hasPermission(q.permission()))
                    && p.getServer().getPluginManager().getPlugin(plugin) == owner;
        }

        public final List<AgentTool> tools(ChatGPTIntegration plugin) {
            return queries.stream()
                    .map(q -> AgentTool.readOnlyOf(
                            q.name(), q.description(), Schema.object(), p -> allowed(p, q), null, (ctx, args) -> {
                                try {
                                    if (args == null || !args.entrySet().isEmpty())
                                        return ToolResult.error("This query takes no arguments.");
                                    if (!allowed(ctx.player(), q)
                                            || ctx.turn() == null
                                            || !ctx.turn()
                                                    .player()
                                                    .equals(ctx.player().getUniqueId()))
                                        return ToolResult.error("Access or plugin changed. Reload integrations.");
                                    var result = readers.get(q.name()).query(ctx.player());
                                    return result == null
                                            ? ToolResult.error("No active data for this player or world.")
                                            : ToolResult.ok(JSON.toJson(result));
                                } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
                                    return ToolResult.error(
                                            "Optional API could not provide this snapshot. No state was changed.");
                                }
                            }))
                    .toList();
        }
    }

    private static Query self(String name, String description) {
        return new Query(name, description, "");
    }

    private static Query maps(String name, String description) {
        return new Query(name, description, "pandagpt.maps");
    }

    public static final class BlueMap extends Link {
        public BlueMap() {
            super(
                    "bluemap",
                    "BlueMap",
                    maps(
                            "bluemap_world",
                            "Find loaded BlueMap map IDs for the current world, up to 12. Does not imply public web access."),
                    maps(
                            "bluemap_visibility",
                            "Check the caller's player-marker setting on BlueMap only. Other map filters may still hide it."));
        }

        Map<String, Read> bind(Types types, Plugin installed) throws ReflectiveOperationException {
            String base = "de.bluecolored.bluemap.api.";
            var api = types.type(base + "BlueMapAPI");
            var get = method(api, "getInstance", Optional.class, true);
            var world = method(api, "getWorld", Optional.class, false, Object.class);
            var maps = method(types.type(base + "BlueMapWorld"), "getMaps", Collection.class, false);
            var id = method(types.type(base + "BlueMapMap"), "getId", String.class, false);
            var web = VerifiedPublicApi.getter(api, "getWebApp");
            var visible = method(web.getReturnType(), "getPlayerVisibility", boolean.class, false, UUID.class);
            return Map.of(
                    "bluemap_world",
                    p -> {
                        var instance = ((Optional<?>) get.invoke(null)).orElse(null);
                        if (instance == null) return null;
                        Object match = ((Optional<?>) world.invoke(instance, p.getWorld())).orElse(null);
                        if (match == null) return Map.of("current_world_loaded_by_bluemap", false);
                        Collection<?> list = (Collection<?>) maps.invoke(match);
                        List<String> ids = new ArrayList<>();
                        for (var layer : list) {
                            if (ids.size() >= 12) break;
                            String value = (String) id.invoke(layer);
                            if (value.length() > 128) value = value.substring(0, 128);
                            ids.add(value);
                        }
                        return Map.of("maps", ids, "more", list.size() > ids.size());
                    },
                    "bluemap_visibility",
                    p -> {
                        var instance = ((Optional<?>) get.invoke(null)).orElse(null);
                        return instance == null
                                ? null
                                : Map.of(
                                        "player_marker_enabled", visible.invoke(web.invoke(instance), p.getUniqueId()));
                    });
        }
    }

    public static final class Dynmap extends Link {
        public Dynmap() {
            super(
                    "dynmap",
                    "dynmap",
                    maps(
                            "dynmap_privacy",
                            "Read the requester's Dynmap visibility flag and whether Dynmap protects player info. Not a guarantee that a map visitor sees the marker."));
        }

        Map<String, Read> bind(Types types, Plugin installed) throws ReflectiveOperationException {
            var api = types.type("org.dynmap.DynmapCommonAPI");
            if (!api.isInstance(installed)) throw new NoSuchMethodException("DynmapCommonAPI");
            // The misspelling is part of the public Dynmap interface.
            var visible = method(api, "getPlayerVisbility", boolean.class, false, String.class);
            var protect = method(api, "testIfPlayerInfoProtected", boolean.class, false);
            return Map.of(
                    "dynmap_privacy",
                    p -> Map.of(
                            "visible_flag",
                            visible.invoke(installed, p.getName()),
                            "player_info_protected",
                            protect.invoke(installed)));
        }
    }

    public static final class Squaremap extends Link {
        public Squaremap() {
            super(
                    "squaremap",
                    "squaremap",
                    maps(
                            "squaremap_status",
                            "Check if squaremap is enabled for this world and if the requester is hidden in its player manager."));
        }

        Map<String, Read> bind(Types types, Plugin installed) throws ReflectiveOperationException {
            String base = "xyz.jpenilla.squaremap.api.";
            var api = types.type(base + "Squaremap");
            var get = method(types.type(base + "SquaremapProvider"), "get", api, true);
            var key = VerifiedPublicApi.method(
                    types.type(base + "BukkitAdapter"),
                    "worldIdentifier",
                    types.type(base + "WorldIdentifier"),
                    true,
                    World.class);
            var world = method(api, "getWorldIfEnabled", Optional.class, false, key.getReturnType());
            var players = VerifiedPublicApi.getter(api, "playerManager");
            var hidden = method(players.getReturnType(), "hidden", boolean.class, false, UUID.class);
            return Map.of("squaremap_status", p -> {
                Object instance = get.invoke(null);
                return Map.of(
                        "world_enabled",
                        ((Optional<?>) world.invoke(instance, key.invoke(null, p.getWorld()))).isPresent(),
                        "player_hidden",
                        hidden.invoke(players.invoke(instance), p.getUniqueId()));
            });
        }
    }

    public static final class Plots extends Link {
        public Plots() {
            super(
                    "plotsquared",
                    "PlotSquared",
                    self(
                            "plotsquared_here",
                            "Read current PlotSquared plot ID, merge state and requester ownership/membership. No third-party owners or lists. Not a build permission check."),
                    self(
                            "plotsquared_limit",
                            "Read the PlotSquared claim limit for this player in their current context. Not remaining claims."));
        }

        Map<String, Read> bind(Types types, Plugin installed) throws ReflectiveOperationException {
            var player = types.type("com.plotsquared.core.player.PlotPlayer");
            var from = method(player, "from", player, true, Object.class);
            var current = VerifiedPublicApi.getter(player, "getCurrentPlot");
            var plot = current.getReturnType();
            var limit = method(player, "getAllowedPlots", int.class, false);
            var id = VerifiedPublicApi.getter(plot, "getId");
            var merged = method(plot, "isMerged", boolean.class, false);
            var owner = method(plot, "isOwner", boolean.class, false, UUID.class);
            var member = method(plot, "isAdded", boolean.class, false, UUID.class);
            return Map.of(
                    "plotsquared_limit",
                    p -> Map.of("contextual_claim_limit", limit.invoke(from.invoke(null, p))),
                    "plotsquared_here",
                    p -> {
                        Object here = current.invoke(from.invoke(null, p));
                        if (here == null) return Map.of("on_plot", false);
                        return Map.of(
                                "on_plot",
                                true,
                                "plot_id",
                                String.valueOf(id.invoke(here)),
                                "merged",
                                merged.invoke(here),
                                "owns",
                                owner.invoke(here, p.getUniqueId()),
                                "is_added_now",
                                member.invoke(here, p.getUniqueId()));
                    });
        }
    }

    public static final class GSit extends Link {
        public GSit() {
            super(
                    "gsit",
                    "GSit",
                    self(
                            "gsit_pose",
                            "Is the requesting player sitting, posing or crawling via GSit? Diagnose an unexpected stance without changing it."));
        }

        Map<String, Read> bind(Types types, Plugin installed) throws ReflectiveOperationException {
            var api = types.type("dev.geco.gsit.api.GSitAPI");
            var sit = method(api, "isEntitySitting", boolean.class, true, LivingEntity.class);
            var pose = method(api, "isPlayerPosing", boolean.class, true, Player.class);
            var crawl = method(api, "isPlayerCrawling", boolean.class, true, Player.class);
            return Map.of(
                    "gsit_pose",
                    p -> Map.of(
                            "sitting",
                            sit.invoke(null, p),
                            "posing",
                            pose.invoke(null, p),
                            "crawling",
                            crawl.invoke(null, p)));
        }
    }

    public static final class Disguise extends Link {
        public Disguise() {
            super(
                    "libsdisguises",
                    "LibsDisguises",
                    self(
                            "disguise_status",
                            "Read the caller's own main disguise type and self-view status in LibsDisguises. Does not identify other players or reveal their disguises."));
        }

        Map<String, Read> bind(Types types, Plugin installed) throws ReflectiveOperationException {
            var api = types.type("me.libraryaddict.disguise.DisguiseAPI");
            var active = VerifiedPublicApi.method(
                    api,
                    "getDisguise",
                    types.type("me.libraryaddict.disguise.disguisetypes.Disguise"),
                    true,
                    Entity.class);
            var type = method(active.getReturnType(), "getType", Enum.class, false);
            var self = method(api, "isSelfDisguised", boolean.class, true, Player.class);
            return Map.of("disguise_status", p -> {
                Object disguise = active.invoke(null, p);
                if (disguise == null) return Map.of("main_disguise", false);
                return Map.of("type", ((Enum<?>) type.invoke(disguise)).name(), "self_view", self.invoke(null, p));
            });
        }
    }
}
