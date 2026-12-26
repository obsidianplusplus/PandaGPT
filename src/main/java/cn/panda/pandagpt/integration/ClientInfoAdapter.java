package cn.panda.pandagpt.integration;

import static cn.panda.pandagpt.agent.Schema.integer;
import static cn.panda.pandagpt.agent.Schema.object;
import static cn.panda.pandagpt.integration.VerifiedPublicApi.method;

import cn.panda.pandagpt.agent.AgentTool;
import cn.panda.pandagpt.agent.AgentTurn;
import cn.panda.pandagpt.agent.Schema;
import cn.panda.pandagpt.agent.ToolResult;
import com.google.gson.Gson;
import java.lang.reflect.Method;
import java.util.*;
import java.util.regex.Pattern;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

/** Optional session APIs. Never retain an API singleton, player, connection or session between reads. */
abstract class ClientInfoAdapter<A> implements Integration {
    private static final Gson JSON = new Gson();
    private static final Pattern LABEL = Pattern.compile("[\\p{L}\\p{N}._+ /~:-]{1,64}");
    private final String name;
    private Plugin owner;
    private A api;

    ClientInfoAdapter(String name) {
        this.name = name;
    }

    abstract A bind(Plugin installed) throws ReflectiveOperationException;

    @Override
    public final void validate(Plugin installed) throws ReflectiveOperationException {
        owner = null;
        api = null;
        if (installed == null) throw new ClassNotFoundException(name);
        api = bind(installed);
        owner = installed;
    }

    static Class<?> type(Plugin installed, String path) throws ClassNotFoundException {
        return Class.forName(path, false, installed.getClass().getClassLoader());
    }

    private boolean available(Player player) {
        return owner != null
                && owner.isEnabled()
                && player.isOnline()
                && player.hasPermission("pandagpt.use")
                && player.hasPermission("pandagpt.clientinfo")
                && player.getServer().getPluginManager().getPlugin(name) == owner;
    }

    @FunctionalInterface
    interface Read<A> {
        Map<String, ?> run(A api, Player player, int protocol) throws ReflectiveOperationException;
    }

    final AgentTool query(String id, String description, Read<A> read) {
        return query(id, description, false, read);
    }

    final AgentTool query(String id, String description, boolean filter, Read<A> read) {
        // Independent reads are eligible for autonomous turns. Session data requires a conversation.
        return AgentTool.of(
                id,
                description,
                filter
                        ? object(integer(
                                "protocol",
                                "Optional exact protocol ID (positive integer), not a game version string.",
                                false))
                        : object(),
                this::available,
                null,
                (context, args) -> {
                    var player = context.player();
                    var turn = context.turn();
                    if (turn == null
                            || turn.kind() != AgentTurn.Kind.CONVERSATION
                            || !player.getUniqueId().equals(turn.player())
                            || !available(player))
                        return ToolResult.error(name + " session unavailable or not authorized.");
                    if (!args.isEmpty() && (!filter || args.size() != 1 || !args.has("protocol")))
                        return ToolResult.error("Unsupported input. Only the current player can be inspected.");
                    int protocol = -1;
                    if (args.has("protocol")) {
                        if (!args.get("protocol").isJsonPrimitive()
                                || !args.getAsJsonPrimitive("protocol").isNumber())
                            return ToolResult.error("Expected a numeric protocol ID.");
                        protocol = Schema.number(args, "protocol", -1);
                        if (protocol <= 0 || protocol > 1000000)
                            return ToolResult.error("Use a protocol ID from 1 to 1000000.");
                    }
                    try {
                        return ToolResult.ok(JSON.toJson(read.run(api, player, protocol)));
                    } catch (ReflectiveOperationException | RuntimeException | LinkageError failure) {
                        return ToolResult.error(
                                name + " did not return a usable live result. Do not infer session state.");
                    }
                });
    }

    static String label(Object value) {
        if (!(value instanceof String s) || s.isBlank() || !LABEL.matcher(s).matches())
            throw new IllegalArgumentException();
        return s;
    }

    record Version(String version, int protocol) {}

    record Versions(Method version, Method protocol) {
        static Versions bind(Class<?> type, String version, String protocol) throws NoSuchMethodException {
            return new Versions(method(type, version, String.class, false), method(type, protocol, int.class, false));
        }

        Version describe(Object entry) throws ReflectiveOperationException {
            int id = (int) protocol.invoke(entry);
            if (id <= 0) throw new IllegalArgumentException();
            return new Version(label(version.invoke(entry)), id);
        }

        /** Preserve each reported version separately. A missing entry in a partial page proves nothing. */
        Map<String, Object> list(Object source, int requested) throws ReflectiveOperationException {
            if (!(source instanceof Collection<?> entries) || entries.isEmpty()) throw new IllegalArgumentException();
            var results = new ArrayList<Version>();
            int visited = 0;
            for (Object entry : entries) {
                if (visited == 256) break;
                visited++;
                var v = describe(entry);
                if (requested < 0 || v.protocol == requested) results.add(v);
            }
            results.sort(Comparator.comparingInt(Version::protocol).reversed());
            Map<String, Object> fields = new LinkedHashMap<>();
            fields.put("available_count", entries.size());
            if (requested > 0) fields.put("requested_protocol", requested);
            fields.put("entries", results.stream().limit(32).toList());
            fields.put("partial", visited < entries.size() || results.size() > 32);
            return fields;
        }
    }
}
