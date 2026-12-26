package cn.panda.pandagpt.integration;

import static cn.panda.pandagpt.agent.Schema.object;
import static cn.panda.pandagpt.integration.VerifiedPublicApi.*;

import cn.panda.pandagpt.ChatGPTIntegration;
import cn.panda.pandagpt.agent.AgentTool;
import cn.panda.pandagpt.agent.ToolResult;
import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.util.*;
import org.bukkit.entity.Player;

/** No island lookup by owner, coordinate or user-supplied ID. Do not read the island bank. */
public final class SuperiorSkyblockAdapter extends GameplayAdapter<SuperiorSkyblockAdapter.Api> {
    private static final String SHOW = "superior.island.show";

    public SuperiorSkyblockAdapter() {
        super("SuperiorSkyblock2");
    }

    public String id() {
        return "superiorskyblock";
    }

    record Api(
            Method current,
            Method island,
            Method name,
            Method level,
            Method locked,
            Method ratings,
            Method size,
            Method effectiveSize,
            Method teamLimit,
            Method coopLimit,
            Method warpLimit) {
        Object own(Player p) throws ReflectiveOperationException {
            return island.invoke(current.invoke(null, p));
        }
    }

    Api bind(Class<?> plugin, Resolver classes) throws ReflectiveOperationException {
        var entry = classes.find("com.bgsoftware.superiorskyblock.api.SuperiorSkyblockAPI");
        var current = method(entry, "getPlayer", Object.class, true, Player.class);
        var island = getter(current.getReturnType(), "getIsland");
        var type = island.getReturnType();
        return new Api(
                current,
                island,
                method(type, "getName", String.class, false),
                method(type, "getIslandLevel", BigDecimal.class, false),
                method(type, "isLocked", boolean.class, false),
                method(type, "getRatingAmount", int.class, false),
                method(type, "getIslandSize", int.class, false),
                method(type, "getEffectiveIslandSize", int.class, false),
                method(type, "getTeamLimit", int.class, false),
                method(type, "getCoopLimit", int.class, false),
                method(type, "getWarpsLimit", int.class, false));
    }

    public List<AgentTool> tools(ChatGPTIntegration plugin) {
        return List.of(
                read(
                        "superior_island",
                        "Your own SuperiorSkyblock2 island name, current level, visitor lock and number of ratings. Excludes visitor data and bank.",
                        object(),
                        SHOW,
                        (p, args, a, owner) -> {
                            var island = a.own(p);
                            if (island == null)
                                return ToolResult.ok("No current SuperiorSkyblock2 island reported for this player.");
                            return ToolResult.ok(JSON.toJson(Map.of(
                                    "own_island",
                                    NpcShopReadSupport.text((String) a.name.invoke(island)),
                                    "level",
                                    a.level.invoke(island),
                                    "locked_to_visitors",
                                    a.locked.invoke(island),
                                    "rating_count",
                                    a.ratings.invoke(island))));
                        }),
                read(
                        "superior_limits",
                        "Your SuperiorSkyblock2 island radii, team, co-op and warp caps. Limits are not free slots or build permission.",
                        object(),
                        SHOW,
                        (p, args, a, owner) -> {
                            var island = a.own(p);
                            if (island == null)
                                return ToolResult.ok("No current SuperiorSkyblock2 island reported for this player.");
                            return ToolResult.ok(
                                    JSON.toJson(
                                            Map.of(
                                                    "radius_with_build_outside_setting",
                                                    a.size.invoke(island),
                                                    "radius_ignoring_build_outside_setting",
                                                    a.effectiveSize.invoke(island),
                                                    "team_limit",
                                                    a.teamLimit.invoke(island),
                                                    "coop_limit",
                                                    a.coopLimit.invoke(island),
                                                    "warp_limit",
                                                    a.warpLimit.invoke(island),
                                                    "note",
                                                    "-1 means no limit for team, co-op or warps. Counts and building rights are not checked.")));
                        }));
    }
}
