package cn.panda.pandagpt.integration;

import static cn.panda.pandagpt.integration.VerifiedPublicApi.method;

import cn.panda.pandagpt.ChatGPTIntegration;
import cn.panda.pandagpt.agent.AgentTool;
import java.lang.reflect.Method;
import java.util.*;
import org.bukkit.plugin.Plugin;

public final class FloodgateAdapter extends ClientInfoAdapter<FloodgateAdapter.Api> {
    public FloodgateAdapter() {
        super("floodgate");
    }

    public String id() {
        return "floodgate";
    }

    record Api(Method api, Method player, Method input, Method ui, Method linked, Method proxy) {
        Map<String, ?> inspect(UUID id, boolean controls) throws ReflectiveOperationException {
            Object session = player.invoke(api.invoke(null), id);
            if (session == null) return Map.of("local_floodgate_session", false);
            if (controls)
                return Map.of(
                        "local_floodgate_session",
                        true,
                        "input_mode",
                        ((Enum<?>) input.invoke(session)).name(),
                        "ui_profile",
                        ((Enum<?>) ui.invoke(session)).name());
            return Map.of(
                    "local_floodgate_session",
                    true,
                    "linked",
                    linked.invoke(session),
                    "from_proxy",
                    proxy.invoke(session));
        }
    }

    @Override
    Api bind(Plugin installed) throws ReflectiveOperationException {
        var api = type(installed, "org.geysermc.floodgate.api.FloodgateApi");
        var player = type(installed, "org.geysermc.floodgate.api.player.FloodgatePlayer");
        return new Api(
                method(api, "getInstance", api, true),
                method(api, "getPlayer", player, false, UUID.class),
                method(player, "getInputMode", Enum.class, false),
                method(player, "getUiProfile", Enum.class, false),
                method(player, "isLinked", boolean.class, false),
                method(player, "isFromProxy", boolean.class, false));
    }

    @Override
    public List<AgentTool> tools(ChatGPTIntegration plugin) {
        return List.of(
                query(
                        "floodgate_controls",
                        "Adapt instructions to this Floodgate player's reported input method and UI profile (touch, controller, keyboard). No device ID or custom key bindings.",
                        (a, p, ignored) -> a.inspect(p.getUniqueId(), true)),
                query(
                        "floodgate_link",
                        "Check whether the current Floodgate session is linked and proxied. Returns no names, identifiers or tokens. Does not change account linking.",
                        (a, p, ignored) -> a.inspect(p.getUniqueId(), false)));
    }
}
