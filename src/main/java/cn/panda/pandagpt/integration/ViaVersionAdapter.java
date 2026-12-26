package cn.panda.pandagpt.integration;

import static cn.panda.pandagpt.integration.VerifiedPublicApi.method;

import cn.panda.pandagpt.ChatGPTIntegration;
import cn.panda.pandagpt.agent.AgentTool;
import java.lang.reflect.Method;
import java.util.*;
import org.bukkit.plugin.Plugin;

/** ViaVersion 5 public protocol API. The allowlist-aware method excludes blocked protocol versions. */
public final class ViaVersionAdapter extends ClientInfoAdapter<ViaVersionAdapter.Api> {
    public ViaVersionAdapter() {
        super("ViaVersion");
    }

    public String id() {
        return "viaversion";
    }

    record Api(
            Method api,
            Method player,
            Method known,
            Method server,
            Method low,
            Method high,
            Method supported,
            Versions versions) {}

    @Override
    Api bind(Plugin installed) throws ReflectiveOperationException {
        var entry = type(installed, "com.viaversion.viaversion.api.Via");
        var api = type(installed, "com.viaversion.viaversion.api.ViaAPI");
        var protocol = type(installed, "com.viaversion.viaversion.api.protocol.version.ProtocolVersion");
        var server = type(installed, "com.viaversion.viaversion.api.protocol.version.ServerProtocolVersion");
        return new Api(
                method(entry, "getAPI", api, true),
                method(api, "getPlayerProtocolVersion", protocol, false, UUID.class),
                method(protocol, "isKnown", boolean.class, false),
                method(api, "getServerVersion", server, false),
                method(server, "lowestSupportedProtocolVersion", protocol, false),
                method(server, "highestSupportedProtocolVersion", protocol, false),
                method(api, "getSupportedProtocolVersions", SortedSet.class, false),
                Versions.bind(protocol, "getName", "getVersion"));
    }

    @Override
    public List<AgentTool> tools(ChatGPTIntegration plugin) {
        return List.of(
                query(
                        "via_client",
                        "ViaVersion protocol and Java version range for the current connection, with server endpoints. Proxies can mask the original client.",
                        (a, p, ignored) -> {
                            Object api = a.api.invoke(null);
                            Object session = a.player.invoke(api, p.getUniqueId());
                            if (session == null || !Boolean.TRUE.equals(a.known.invoke(session)))
                                return Map.of("protocol_known", false);
                            Object server = a.server.invoke(api);
                            return Map.of(
                                    "protocol_known",
                                    true,
                                    "current",
                                    a.versions.describe(session),
                                    "server_lowest",
                                    a.versions.describe(a.low.invoke(server)),
                                    "server_highest",
                                    a.versions.describe(a.high.invoke(server)));
                        }),
                query(
                        "via_versions",
                        "Which Java versions can connect? ViaVersion's currently supported, unblocked protocols. Largest 32 IDs or one exact protocol. Does not guarantee admission.",
                        true,
                        (a, p, protocol) -> a.versions.list(a.supported.invoke(a.api.invoke(null)), protocol)));
    }
}
