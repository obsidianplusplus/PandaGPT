package cn.panda.pandagpt.integration;

import static cn.panda.pandagpt.integration.VerifiedPublicApi.method;

import cn.panda.pandagpt.ChatGPTIntegration;
import cn.panda.pandagpt.agent.AgentTool;
import java.util.*;
import org.bukkit.plugin.Plugin;

/** Simple Voice Chat publishes a registration-only service. Verify it, but never register an audio listener. */
public final class VoicechatAdapter extends ClientInfoAdapter<VoicechatAdapter.Api> {
    public VoicechatAdapter() {
        super("voicechat");
    }

    public String id() {
        return "voicechat";
    }

    record Api(Class<?> service, Plugin plugin) {
        boolean ready() {
            var registration = plugin.getServer().getServicesManager().getRegistration(service);
            return registration != null
                    && registration.getPlugin() == plugin
                    && service.isInstance(registration.getProvider());
        }
    }

    @Override
    Api bind(Plugin installed) throws ReflectiveOperationException {
        var service = type(installed, "de.maxhenkel.voicechat.api.BukkitVoicechatService");
        method(
                service,
                "registerPlugin",
                void.class,
                false,
                type(installed, "de.maxhenkel.voicechat.api.VoicechatPlugin"));
        var api = new Api(service, installed);
        if (!api.ready()) throw new IllegalStateException("Simple Voice Chat service unavailable");
        return api;
    }

    @Override
    public List<AgentTool> tools(ChatGPTIntegration plugin) {
        return List.of(query(
                "voicechat_access",
                "Simple Voice Chat service and own Bukkit listen/speak/group permissions. Does not test a connection, device, mute, UDP or installed client mod. Never accesses audio.",
                (a, p, ignored) -> {
                    if (!a.ready()) throw new IllegalStateException();
                    return Map.of(
                            "service_registered",
                            true,
                            "listen_permission",
                            p.hasPermission("voicechat.listen"),
                            "speak_permission",
                            p.hasPermission("voicechat.speak"),
                            "groups_permission",
                            p.hasPermission("voicechat.groups"),
                            "connection_tested",
                            false);
                }));
    }
}
