package cn.panda.pandagpt.agent.tools;

import static cn.panda.pandagpt.agent.tools.PlayerWorkbenchTools.*;

import cn.panda.pandagpt.ChatGPTIntegration;
import cn.panda.pandagpt.agent.AgentTool;
import cn.panda.pandagpt.agent.AgentTurn;
import cn.panda.pandagpt.agent.Schema;
import cn.panda.pandagpt.agent.ToolResult;
import com.google.gson.*;
import java.util.*;
import java.util.function.BiFunction;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/** A player-requested snapshot. No data is fetched during registration or autonomous turns. */
public final class InsightTools {
    private static final Gson JSON = new Gson();
    private final ChatGPTIntegration plugin;
    private final List<AgentTool> tools = new ArrayList<>();

    private InsightTools(ChatGPTIntegration plugin) {
        this.plugin = plugin;
    }

    public static List<AgentTool> create(ChatGPTIntegration plugin) {
        return build(plugin, new InsightData());
    }

    static List<AgentTool> build(ChatGPTIntegration plugin, InsightData data) {
        var c = new InsightTools(plugin);
        InsightPack.register(c, data);
        InsightKits.register(c, data);
        InsightItems.register(c, data);
        InsightCollection.register(c, data);
        InsightVitals.register(c, data);
        InsightWorld.register(c, data);
        InsightHistory.register(c);
        InsightProgress.register(c, data);
        return List.copyOf(c.tools);
    }

    void read(String name, String purpose, BiFunction<Player, JsonObject, Object> action, Schema.Field... fields) {
        add(false, name, purpose, action, fields);
    }

    void world(String name, String purpose, BiFunction<Player, JsonObject, Object> action, Schema.Field... fields) {
        add(true, name, purpose, action, fields);
    }

    void sample(String name, String purpose, java.util.function.Function<ItemStack, Object> lookup) {
        read(
                name,
                purpose,
                (p, a) -> {
                    var pack = new Pack(p);
                    int slot = pack.select(a, "slot", 0);
                    var item = pack.require(slot);
                    return Map.of("slot", slot, "sample", item.getType().name(), "inspection", lookup.apply(item));
                },
                Schema.integer("slot", SLOTS + " Default main hand.", false));
    }

    private boolean allowed(Player p, boolean environment) {
        return p.isOnline()
                && p.hasPermission("pandagpt.use")
                && (!environment || plugin.settings().environmentEnabled());
    }
    // Unlike independent reads, these tools are only eligible in a direct conversation.
    private void add(
            boolean environment,
            String name,
            String purpose,
            BiFunction<Player, JsonObject, Object> action,
            Schema.Field... fields) {
        JsonObject schema = Schema.object(fields);
        var known = schema.getAsJsonObject("properties").keySet();
        tools.add(AgentTool.of(name, purpose, schema, p -> allowed(p, environment), null, (ctx, args) -> {
            if (ctx.turn() == null
                    || ctx.turn().kind() != AgentTurn.Kind.CONVERSATION
                    || !ctx.player().getUniqueId().equals(ctx.turn().player())
                    || !allowed(ctx.player(), environment))
                return ToolResult.error("Requester's online session, access or module changed.");
            if (args == null || !known.containsAll(args.keySet()))
                return ToolResult.error("Use only the listed fields for yourself.");
            try {
                for (var f : fields) {
                    if (!args.has(f.name())) {
                        if (f.required()) throw new InvalidInput("Missing " + f.name());
                        continue;
                    }
                    if (f.schema().has("enum")) {
                        String value = word(args, f.name());
                        if (!f.schema().getAsJsonArray("enum").contains(new JsonPrimitive(value)))
                            throw new InvalidInput("Unknown " + f.name());
                    }
                }
                var out = JSON.toJson(action.apply(ctx.player(), args));
                if (out.length() > 3800)
                    return ToolResult.error(
                            "Snapshot exceeds a single report. Narrow the request or inspect manually.");
                return ToolResult.ok(out);
            } catch (InvalidInput bad) {
                return ToolResult.error(bad.getMessage());
            } catch (RuntimeException | LinkageError failure) {
                return ToolResult.error("Paper could not report this snapshot. No value should be inferred.");
            }
        }));
    }

    static int value(JsonObject args, String key, int fallback, int min, int max) {
        return args.has(key) ? PlayerWorkbenchTools.number(args, key, min, max) : fallback;
    }

    static <T> T need(T value, String kind) {
        if (value == null) throw new InvalidInput("The sample has no " + kind + " component.");
        return value;
    }

    static Map<String, Object> list(List<?> values, int limit) {
        return Map.of(
                "total_entries",
                values.size(),
                "first_entries",
                values.subList(0, Math.min(limit, values.size())),
                "omitted",
                Math.max(0, values.size() - limit));
    }
}
