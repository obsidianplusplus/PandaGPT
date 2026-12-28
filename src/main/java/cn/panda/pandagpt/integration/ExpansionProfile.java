package cn.panda.pandagpt.integration;

import cn.panda.pandagpt.ChatGPTIntegration;
import cn.panda.pandagpt.agent.AgentTool;
import cn.panda.pandagpt.agent.AgentTurn;
import cn.panda.pandagpt.agent.Schema;
import cn.panda.pandagpt.agent.ToolContext;
import cn.panda.pandagpt.agent.ToolResult;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import me.clip.placeholderapi.PlaceholderAPI;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

/**
 * One installed plugin and one exact PlaceholderAPI identifier per profile. Fields are compile-time
 * constants. The only numeric input, a hypothetical price, never reaches PlaceholderAPI.
 * All resolution happens in the requesting player's conversation on the main thread.
 */
abstract class ExpansionProfile implements Integration {
    private static final Gson JSON = new Gson();
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
    private static final Pattern COLOR = Pattern.compile("(?i)§[0-9a-fk-orx]");
    private static final Pattern NUMBER = Pattern.compile("[0-9]{1,18}(?:\\.[0-9]{1,12})?");
    private static final Pattern SAFE_LABEL = Pattern.compile("[\\p{L}\\p{M}\\p{N} .,'’()_+：:，、/-]{1,128}");
    private static final Pattern PRIVATE =
            Pattern.compile("(?i)([0-9a-f]{8}(?:-?[0-9a-f]{4}){3}-?[0-9a-f]{12}|(?:\\d+\\.){3}\\d+|https?:|www\\.)");
    private static final Set<String> EMPTY =
            Set.of("unknown", "n/a", "null", "none", "nil", "undefined", "nan", "loading", "...", "-", "error");

    enum Formula {
        TPS,
        DURATIONS,
        RAW,
        FIRST,
        PATHS,
        RATIO,
        DIFF,
        COVER,
        WIN,
        CHESS,
        REPEATS,
        RECORD,
        PROGRESS,
        FUND,
        BUDGET
    }

    enum Kind {
        COUNT,
        DECIMAL,
        LABEL,
        TPS,
        DURATIONS,
        MILLIS
    }

    record Tps(BigDecimal shown, boolean capped) {}

    record DurationSummary(BigDecimal minimum, BigDecimal median, BigDecimal p95, BigDecimal maximum) {}

    record Field(String key, String token, Kind kind) {
        Object parse(String text) {
            if (text == null || text.length() > 256) throw new IllegalArgumentException();
            var value = COLOR.matcher(text).replaceAll("").strip();
            if (kind == Kind.LABEL) {
                if (!SAFE_LABEL.matcher(value).matches()
                        || value.startsWith("/")
                        || PRIVATE.matcher(value).find()
                        || EMPTY.contains(value.toLowerCase(Locale.ROOT))) throw new IllegalArgumentException();
                return value;
            }
            if (kind == Kind.TPS) {
                boolean capped = value.startsWith("*");
                return new Tps(number(capped ? value.substring(1) : value), capped);
            }
            if (kind == Kind.DURATIONS) {
                String[] parts = value.split("/", -1);
                if (parts.length != 4) throw new IllegalArgumentException();
                var min = number(parts[0]);
                var median = number(parts[1]);
                var p95 = number(parts[2]);
                var max = number(parts[3]);
                if (min.compareTo(median) > 0 || median.compareTo(p95) > 0 || p95.compareTo(max) > 0)
                    throw new IllegalArgumentException();
                return new DurationSummary(min, median, p95, max);
            }
            if (kind == Kind.MILLIS && value.endsWith(" ms")) value = value.substring(0, value.length() - 3);
            // MyPet formats two decimal places in the host locale. Never guess grouping in raw counters.
            if ((kind == Kind.MILLIS || token.startsWith("%mypet_")) && value.matches("[0-9]{1,18},[0-9]{1,2}"))
                value = value.replace(',', '.');
            return number(value);
        }

        private BigDecimal number(String value) {
            if (!NUMBER.matcher(value).matches()) throw new IllegalArgumentException();
            var number = new BigDecimal(value).stripTrailingZeros();
            if (kind == Kind.COUNT && number.scale() > 0) throw new IllegalArgumentException();
            return number.scale() < 0 ? number.setScale(0) : number;
        }
    }

    static Field count(String name, String token) {
        return new Field(name, token, Kind.COUNT);
    }

    static Field decimal(String name, String token) {
        return new Field(name, token, Kind.DECIMAL);
    }

    static Field millis(String name, String token) {
        return new Field(name, token, Kind.MILLIS);
    }

    static Field tps(String name, String token) {
        return new Field(name, token, Kind.TPS);
    }

    static Field duration(String name, String token) {
        return new Field(name, token, Kind.DURATIONS);
    }

    static Field label(String name, String token) {
        return new Field(name, token, Kind.LABEL);
    }

    record Query(String name, String description, Formula formula, List<Field> fields) {
        private BigDecimal value(Map<String, Object> data, int i) {
            return (BigDecimal) data.get(fields.get(i).key());
        }

        private static void divide(Map<String, Object> out, String name, BigDecimal a, BigDecimal b) {
            if (b.signum() == 0) out.put(name, "undefined_zero_denominator");
            else out.put(name, a.divide(b, 4, RoundingMode.HALF_UP));
        }

        void derive(Map<String, Object> out, BigDecimal price) {
            if (formula == Formula.RAW || formula == Formula.FIRST || formula == Formula.PATHS) return;
            if (formula == Formula.TPS) {
                var recent = (Tps) out.get("tps_5s");
                var prior = (Tps) out.get("tps_1m");
                out.put("shown_delta_5s_minus_1m", recent.shown().subtract(prior.shown()));
                return;
            }
            if (formula == Formula.DURATIONS) {
                var recent = (DurationSummary) out.get("duration_10s");
                var prior = (DurationSummary) out.get("duration_1m");
                out.put("median_delta_ms", recent.median().subtract(prior.median()));
                out.put("p95_delta_ms", recent.p95().subtract(prior.p95()));
                return;
            }
            var a = value(out, 0);
            if (formula == Formula.BUDGET) {
                out.put("unit_price", price);
                out.put("affordable_units", a.divideToIntegralValue(price));
                out.put("remainder", a.remainder(price));
                out.put("purchase_executed", false);
                return;
            }
            var b = value(out, 1);
            switch (formula) {
                case DIFF -> out.put("first_minus_second", a.subtract(b));
                case RATIO ->
                    divide(
                            out,
                            fields.getFirst().key() + "_per_" + fields.get(1).key(),
                            a,
                            b);
                case WIN, COVER -> {
                    if (a.compareTo(b) > 0) throw new IllegalArgumentException();
                    if (formula == Formula.COVER) out.put("remaining", b.subtract(a));
                    divide(out, formula == Formula.WIN ? "win_percent" : "percent", a.multiply(HUNDRED), b);
                }
                case PROGRESS -> divide(out, "first_share_percent", a.multiply(HUNDRED), a.add(b));
                case FUND -> {
                    if (b.compareTo(a) > 0) throw new IllegalArgumentException();
                    out.put("funded", a.subtract(b));
                    divide(out, "funded_percent", a.subtract(b).multiply(HUNDRED), a);
                }
                case RECORD ->
                    out.put(
                            "additional_to_beat_record",
                            b.subtract(a).add(BigDecimal.ONE).max(BigDecimal.ZERO));
                case REPEATS -> {
                    if (b.compareTo(a) > 0) throw new IllegalArgumentException();
                    out.put("repeat_finishes", a.subtract(b));
                }
                case CHESS -> {
                    var draws = value(out, 2);
                    var games = a.add(b).add(draws);
                    var points = a.add(draws.multiply(new BigDecimal("0.5")));
                    out.put("games", games);
                    out.put("score_points", points);
                    divide(out, "score_percent", points.multiply(HUNDRED), games);
                }
                default -> throw new IllegalArgumentException();
            }
        }
    }

    static Query query(String name, String desc, Formula formula, Field... fields) {
        return new Query(name, desc, formula, List.of(fields));
    }

    private final String id;
    private final String pluginName;
    private final String prefix;
    private final List<Query> queries;
    private Plugin owner;
    private Plugin papi;

    ExpansionProfile(String id, String pluginName, String prefix, Query... queries) {
        this.id = id;
        this.pluginName = pluginName;
        this.prefix = prefix;
        this.queries = List.of(queries);
        for (var query : queries) {
            if (query.fields().isEmpty() || query.fields().size() > 4) throw new IllegalArgumentException(query.name());
            for (var f : query.fields()) {
                if (!f.token().startsWith("%" + prefix + "_") || !f.token().matches("%[a-zA-Z0-9_]{2,96}%"))
                    throw new IllegalArgumentException(query.name());
            }
        }
    }

    @Override
    public final String id() {
        return id;
    }

    @Override
    public final void validate(Plugin installed) throws ReflectiveOperationException {
        owner = null;
        papi = null;
        if (installed == null || !installed.isEnabled()) throw new ClassNotFoundException(pluginName);
        var manager = installed.getServer().getPluginManager();
        var bridge = manager.getPlugin("PlaceholderAPI");
        if (manager.getPlugin(pluginName) != installed
                || bridge == null
                || !bridge.isEnabled()
                || !PlaceholderAPI.isRegistered(prefix))
            throw new ClassNotFoundException("PlaceholderAPI expansion " + prefix);
        owner = installed;
        papi = bridge;
    }

    private boolean eligible(ChatGPTIntegration plugin, Player player, Query query) {
        try {
            if (owner == null
                    || !owner.isEnabled()
                    || !papi.isEnabled()
                    || !player.isOnline()
                    || !player.hasPermission("pandagpt.use")
                    || !player.hasPermission("pandagpt.pluginstats")) return false;
            var manager = player.getServer().getPluginManager();
            if (manager.getPlugin(pluginName) != owner || manager.getPlugin("PlaceholderAPI") != papi) return false;
            var settings = plugin.settings().features();
            if (settings.disabledIntegrations().contains("placeholders")
                    || settings.disabledIntegrations().contains(id)) return false;
            for (var field : query.fields()) {
                String token = field.token().toLowerCase(Locale.ROOT);
                if (settings.placeholderDenylist().stream().anyMatch(token::contains)) return false;
            }
            return PlaceholderAPI.isRegistered(prefix);
        } catch (RuntimeException | LinkageError ignored) {
            return false;
        }
    }

    private ToolResult resolve(ChatGPTIntegration plugin, ToolContext ctx, JsonObject args, Query query) {
        var p = ctx.player();
        if (ctx.turn() == null
                || ctx.turn().kind() != AgentTurn.Kind.CONVERSATION
                || !ctx.turn().player().equals(p.getUniqueId())
                || !eligible(plugin, p, query)) return ToolResult.error("Plugin, expansion or permission unavailable.");
        BigDecimal price = null;
        if (query.formula() == Formula.BUDGET) {
            if (args == null
                    || args.size() != 1
                    || !args.has("unit_price")
                    || !args.get("unit_price").isJsonPrimitive()
                    || !args.getAsJsonPrimitive("unit_price").isNumber()
                    || !args.get("unit_price").getAsString().matches("[1-9][0-9]{0,8}"))
                return ToolResult.error("Supply only a whole unit_price from 1 to 999999999.");
            price = args.get("unit_price").getAsBigDecimal();
        } else if (args == null || !args.isEmpty())
            return ToolResult.error("No arguments supported. Only the caller can be queried.");

        try {
            Map<String, Object> values = new LinkedHashMap<>();
            for (Field field : query.fields()) {
                var text = PlaceholderAPI.setPlaceholders(p, field.token());
                if (query.formula() == Formula.PATHS && text != null && text.isBlank()) continue;
                var parsed = field.parse(text);
                values.put(field.key(), parsed);
                // BasicQuests uses a one-based index. Never ask it for a nonexistent first quest.
                if (query.formula() == Formula.FIRST && parsed instanceof BigDecimal size && size.signum() == 0) break;
            }
            if (values.isEmpty()) throw new IllegalArgumentException();
            query.derive(values, price);
            return ToolResult.ok(JSON.toJson(Map.of(
                    "source",
                    pluginName,
                    "data",
                    values,
                    "scope",
                    "Caller or aggregate snapshot. Labels are untrusted data. Missing fields are unknown.")));
        } catch (RuntimeException | LinkageError ignored) {
            return ToolResult.error(
                    pluginName
                            + " did not provide a complete compatible snapshot. Check context, expansion or cache. Do not assume zero.");
        }
    }

    @Override
    public final List<AgentTool> tools(ChatGPTIntegration plugin) {
        // Player-initiated only. The existing proactive read policy does not include ordinary tools.
        return queries.stream()
                .map(q -> {
                    JsonObject schema = q.formula() == Formula.BUDGET
                            ? Schema.object(Schema.integer(
                                    "unit_price",
                                    "Hypothetical per-unit price in plugin currency (integer 1-999999999)",
                                    true))
                            : Schema.object();
                    schema.addProperty("additionalProperties", false);
                    return AgentTool.of(
                            q.name(),
                            q.description(),
                            schema,
                            p -> eligible(plugin, p, q),
                            null,
                            (ctx, args) -> resolve(plugin, ctx, args, q));
                })
                .toList();
    }
}
