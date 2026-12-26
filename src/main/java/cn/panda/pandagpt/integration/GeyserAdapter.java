package cn.panda.pandagpt.integration;

import static cn.panda.pandagpt.integration.VerifiedPublicApi.method;

import cn.panda.pandagpt.ChatGPTIntegration;
import cn.panda.pandagpt.agent.AgentTool;
import java.lang.reflect.Method;
import java.util.*;
import org.bukkit.plugin.Plugin;

/** Geyser API 2.8+. No join addresses, XUIDs, forms or remote calls. */
public final class GeyserAdapter extends ClientInfoAdapter<GeyserAdapter.Api> {
    public GeyserAdapter() {
        super("Geyser-Spigot");
    }

    public String id() {
        return "geyser";
    }

    record Api(
            Method api,
            Method session,
            Method ping,
            Method form,
            Method protocol,
            Method javaVersion,
            Method bedrockVersions,
            Versions versions) {}

    @Override
    Api bind(Plugin installed) throws ReflectiveOperationException {
        var api = type(installed, "org.geysermc.geyser.api.GeyserApi");
        var session = type(installed, "org.geysermc.geyser.api.connection.GeyserConnection");
        var version = type(installed, "org.geysermc.geyser.api.util.MinecraftVersion");
        return new Api(
                method(api, "api", api, true),
                method(api, "connectionByUuid", session, false, UUID.class),
                method(session, "ping", int.class, false),
                method(session, "hasFormOpen", boolean.class, false),
                method(session, "protocolVersion", int.class, false),
                method(api, "supportedJavaVersion", version, false),
                method(api, "supportedBedrockVersions", List.class, false),
                Versions.bind(version, "versionString", "protocolVersion"));
    }

    @Override
    public List<AgentTool> tools(ChatGPTIntegration plugin) {
        return List.of(
                query(
                        "geyser_session",
                        "Check the current local Bedrock bridge session, ping, protocol and whether a form is open. Missing local session does not prove Java edition.",
                        (a, p, ignored) -> {
                            Object c = a.session.invoke(a.api.invoke(null), p.getUniqueId());
                            if (c == null) return Map.of("local_geyser_session", false);
                            int ping = (int) a.ping.invoke(c), protocol = (int) a.protocol.invoke(c);
                            Map<String, Object> fields = new LinkedHashMap<>();
                            fields.put("local_geyser_session", true);
                            if (protocol > 0) fields.put("bedrock_protocol", protocol);
                            if (ping >= 0) fields.put("ping_ms", ping);
                            fields.put("form_open", a.form.invoke(c));
                            return fields;
                        }),
                query(
                        "geyser_versions",
                        "List supported Bedrock versions and the Java target of this Geyser installation. Optional filter uses Bedrock protocol IDs, not Java IDs.",
                        true,
                        (a, p, protocol) -> {
                            Object api = a.api.invoke(null);
                            return Map.of(
                                    "bedrock",
                                    a.versions.list(a.bedrockVersions.invoke(api), protocol),
                                    "java_target",
                                    a.versions.describe(a.javaVersion.invoke(api)));
                        }));
    }
}
