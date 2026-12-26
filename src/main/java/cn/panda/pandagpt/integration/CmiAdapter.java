package cn.panda.pandagpt.integration;

import static cn.panda.pandagpt.agent.Schema.object;
import static cn.panda.pandagpt.integration.VerifiedPublicApi.*;

import cn.panda.pandagpt.ChatGPTIntegration;
import cn.panda.pandagpt.agent.AgentTool;
import cn.panda.pandagpt.agent.ToolResult;
import java.lang.reflect.Method;
import java.util.*;

/** CMI's online map only. Never create an offline player or include home coordinates, mail or moderation reasons. */
public final class CmiAdapter extends GameplayAdapter<CmiAdapter.Api> {
    public CmiAdapter() {
        super("CMI");
    }

    public String id() {
        return "cmi";
    }

    record Api(Method manager, Method users, Method homes, Method afk, Method flying, Method muted, Method jailed) {
        Object user(Object plugin, UUID id) throws ReflectiveOperationException {
            return ((Map<?, ?>) users.invoke(manager.invoke(plugin))).get(id);
        }
    }

    Api bind(Class<?> plugin, Resolver classes) throws ReflectiveOperationException {
        var manager = getter(plugin, "getPlayerManager");
        var user = classes.find("com.Zrips.CMI.Containers.CMIUser");
        return new Api(
                manager,
                method(manager.getReturnType(), "getAllUsers", Map.class, false),
                method(user, "getHomes", Map.class, false),
                method(user, "isAfk", boolean.class, false),
                method(user, "isFlying", boolean.class, false),
                method(user, "isMuted", boolean.class, false),
                method(user, "isJailed", boolean.class, false));
    }

    public List<AgentTool> tools(ChatGPTIntegration plugin) {
        return List.of(
                read(
                        "cmi_homes",
                        "Current player's home names in CMI. Never teleports, loads worlds or reveals coordinates.",
                        object(),
                        "cmi.command.homes",
                        (p, args, a, installed) -> {
                            var user = a.user(installed, p.getUniqueId());
                            if (user == null) return unavailable();
                            var homes = (Map<?, ?>) a.homes.invoke(user);
                            var names = new ArrayList<String>();
                            for (var key : homes.keySet()) {
                                if (names.size() == 24) break;
                                names.add(NpcShopReadSupport.text((String) key));
                            }
                            return ToolResult.ok(JSON.toJson(Map.of(
                                    "own_home_names",
                                    names,
                                    "total",
                                    homes.size(),
                                    "partial",
                                    names.size() < homes.size())));
                        }),
                read(
                        "cmi_status",
                        "Own CMI AFK, flight, mute and jail flags. No staff details or moderation reasons.",
                        object(),
                        "cmi.command.info",
                        (p, args, a, installed) -> {
                            var user = a.user(installed, p.getUniqueId());
                            if (user == null) return unavailable();
                            return ToolResult.ok(JSON.toJson(Map.of(
                                    "afk",
                                    a.afk.invoke(user),
                                    "flying",
                                    a.flying.invoke(user),
                                    "muted",
                                    a.muted.invoke(user),
                                    "jailed",
                                    a.jailed.invoke(user))));
                        }));
    }
}
