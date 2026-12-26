package cn.panda.pandagpt.integration;

import cn.panda.pandagpt.agent.AgentTool;
import cn.panda.pandagpt.agent.ToolResult;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import java.util.concurrent.CompletableFuture;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

/** Bounded reads of the requesting player's own data. Never reuse bindings across a plugin reload. */
abstract class GameplayAdapter<A> implements Integration {
    static final Gson JSON = new Gson();
    final String name;
    private Plugin owner;
    private A api;

    GameplayAdapter(String name) {
        this.name = name;
    }

    @FunctionalInterface
    interface Resolver {
        Class<?> find(String name) throws ClassNotFoundException;
    }

    abstract A bind(Class<?> pluginType, Resolver classes) throws ReflectiveOperationException;

    @Override
    public final void validate(Plugin plugin) throws ReflectiveOperationException {
        if (plugin == null) throw new ClassNotFoundException(name);
        ClassLoader loader = plugin.getClass().getClassLoader();
        bind(plugin, n -> Class.forName(n, false, loader));
    }

    final void bind(Plugin plugin, Resolver classes) throws ReflectiveOperationException {
        owner = null;
        api = bind(plugin.getClass(), classes);
        owner = plugin;
    }

    final boolean allowed(Player p, String permission, String... extra) {
        return p.isOnline()
                && p.hasPermission("pandagpt.use")
                && p.hasPermission(permission)
                && java.util.Arrays.stream(extra).allMatch(p::hasPermission)
                && owner != null
                && owner.isEnabled()
                && p.getServer().getPluginManager().getPlugin(name) == owner;
    }

    @FunctionalInterface
    interface Query<A> {
        ToolResult read(Player player, JsonObject args, A api, Plugin owner) throws ReflectiveOperationException;
    }

    @FunctionalInterface
    interface Deferred<A> {
        CompletableFuture<ToolResult> start(Player player, JsonObject args, A api, Plugin owner)
                throws ReflectiveOperationException;
    }

    final AgentTool read(
            String tool, String summary, JsonObject schema, String permission, Query<A> query, String... extra) {
        return async(
                tool,
                summary,
                schema,
                permission,
                (player, args, api, owner) -> CompletableFuture.completedFuture(query.read(player, args, api, owner)),
                extra);
    }

    final AgentTool async(
            String tool, String summary, JsonObject schema, String permission, Deferred<A> query, String... extra) {
        schema.addProperty("additionalProperties", false);
        return AgentTool.readOnlyAsync(tool, summary, schema, p -> allowed(p, permission, extra), null, (ctx, args) -> {
            try {
                if (!allowed(ctx.player(), permission, extra))
                    return CompletableFuture.completedFuture(ToolResult.error(name + " unavailable or access denied."));
                var fields = schema.getAsJsonObject("properties");
                for (var entry : args.entrySet()) {
                    if (!fields.has(entry.getKey()) || !entry.getValue().isJsonPrimitive())
                        return CompletableFuture.completedFuture(
                                ToolResult.error("Unexpected argument. Only own data can be queried."));
                    var value = entry.getValue().getAsJsonPrimitive();
                    var type =
                            fields.getAsJsonObject(entry.getKey()).get("type").getAsString();
                    if (("string".equals(type) ? !value.isString() : !value.isNumber())
                            || value.getAsString().length() > 96)
                        return CompletableFuture.completedFuture(ToolResult.error("Invalid argument type or size."));
                }
                if (schema.has("required"))
                    for (var required : schema.getAsJsonArray("required")) {
                        if (!args.has(required.getAsString()))
                            return CompletableFuture.completedFuture(
                                    ToolResult.error("Missing " + required.getAsString()));
                    }
                return query.start(ctx.player(), args, api, owner);
            } catch (ReflectiveOperationException | LinkageError | RuntimeException ex) {
                return CompletableFuture.completedFuture(unavailable());
            }
        });
    }

    final ToolResult unavailable() {
        return ToolResult.error(name + " data unavailable. Do not infer a zero balance or an empty profile.");
    }

    static int positive(JsonObject args, String key, int maximum) {
        int value = args.get(key).getAsBigDecimal().intValueExact();
        if (value < 1 || value > maximum) throw new IllegalArgumentException("Number outside limits");
        return value;
    }
}
