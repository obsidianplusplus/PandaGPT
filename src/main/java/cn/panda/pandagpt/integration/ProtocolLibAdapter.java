package cn.panda.pandagpt.integration;

import static cn.panda.pandagpt.integration.VerifiedPublicApi.method;

import cn.panda.pandagpt.ChatGPTIntegration;
import cn.panda.pandagpt.agent.AgentTool;
import java.lang.reflect.Method;
import java.util.*;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

public final class ProtocolLibAdapter extends ClientInfoAdapter<ProtocolLibAdapter.Api> {
    public ProtocolLibAdapter() {
        super("ProtocolLib");
    }

    public String id() {
        return "protocollib";
    }

    record Api(Method manager, Method protocol, Method minecraft, Method version) {}

    @Override
    Api bind(Plugin installed) throws ReflectiveOperationException {
        var library = type(installed, "com.comphenix.protocol.ProtocolLibrary");
        var manager = type(installed, "com.comphenix.protocol.ProtocolManager");
        var version = type(installed, "com.comphenix.protocol.utility.MinecraftVersion");
        return new Api(
                method(library, "getProtocolManager", manager, true),
                method(manager, "getProtocolVersion", int.class, false, Player.class),
                method(manager, "getMinecraftVersion", version, false),
                method(version, "getVersion", String.class, false));
    }

    @Override
    public List<AgentTool> tools(ChatGPTIntegration plugin) {
        return List.of(query(
                "protocol_diagnostics",
                "ProtocolLib's server Minecraft version and current player protocol. Compare to ViaVersion if present. A proxy may translate protocol numbers. No packet capture.",
                (a, p, ignored) -> {
                    Object manager = a.manager.invoke(null);
                    int id = (int) a.protocol.invoke(manager, p);
                    Map<String, Object> fields = new LinkedHashMap<>();
                    fields.put("server_minecraft", label(a.version.invoke(a.minecraft.invoke(manager))));
                    fields.put("protocol_known", id > 0);
                    if (id > 0) fields.put("current_protocol", id);
                    return fields;
                }));
    }
}
