package cn.panda.pandagpt.agent.tools;

import cn.panda.pandagpt.agent.*;
import com.google.gson.*;
import java.util.*;
import java.util.function.Function;

/** Shared, stateless integer calculators for model calls and explicit offline chat previews. */
public final class ProjectTools {
    private ProjectTools() {}

    private static final Gson JSON = new Gson();

    public record Input(String key, String title, long min, long max, long example) {
        Schema.Field field() {
            var f = Schema.integer(key, key.replace('_', ' ') + " (" + min + ".." + max + ")", true);
            f.schema().addProperty("minimum", min);
            f.schema().addProperty("maximum", max);
            return f;
        }

        public String label(boolean zh) {
            return zh ? title : key.replace('_', ' ');
        }

        long accept(String raw) {
            if (!raw.matches("-?[0-9]{1,10}(?:\\.0{1,6})?"))
                throw new IllegalArgumentException("Expected integer " + key);
            long value = Long.parseLong(raw.split("\\.", 2)[0]);
            require(value >= min && value <= max, key + " (" + min + ".." + max + ")");
            return value;
        }
    }

    public static final class Report {
        private final Map<String, Object> values = new LinkedHashMap<>();
        private final Map<String, String> labels = new LinkedHashMap<>();

        Report add(String key, String title, Object value) {
            labels.put(key, title);
            values.put(key, value);
            return this;
        }

        public String json() {
            return JSON.toJson(values);
        }

        public List<String> lines(boolean zh) {
            return values.entrySet().stream()
                    .map(e -> (zh ? labels.get(e.getKey()) : e.getKey().replace('_', ' ')) + " = " + e.getValue())
                    .toList();
        }
    }

    public record Plan(
            String id, String title, String description, List<Input> inputs, Function<long[], Report> calculation) {
        public String name(boolean zh) {
            return zh ? title : id;
        }

        public Report evaluate(List<String> parts) {
            require(parts.size() == inputs.size(), "Expected " + inputs.size() + " integers");
            long[] v = new long[inputs.size()];
            for (int i = 0; i < v.length; i++) v[i] = inputs.get(i).accept(parts.get(i));
            return calculation.apply(v);
        }

        AgentTool tool() {
            var schema = Schema.object(inputs.stream().map(Input::field).toArray(Schema.Field[]::new));
            schema.addProperty("additionalProperties", false);
            return AgentTool.readOnlyOf(
                    id,
                    description + ". Estimate only, no world or inventory access.",
                    schema,
                    p -> true,
                    null,
                    (ctx, args) -> {
                        try {
                            require(
                                    args != null && args.size() == inputs.size(),
                                    "Supply exactly the declared integer inputs");
                            List<String> fields = new ArrayList<>();
                            for (var input : inputs) {
                                var value = args.get(input.key());
                                require(
                                        value != null
                                                && value.isJsonPrimitive()
                                                && !value.getAsJsonPrimitive().isBoolean(),
                                        "Missing integer " + input.key());
                                fields.add(value.getAsString());
                            }
                            return ToolResult.ok(evaluate(fields).json());
                        } catch (IllegalArgumentException | ArithmeticException invalid) {
                            return ToolResult.error(invalid.getMessage());
                        }
                    });
        }
    }

    static void require(boolean ok, String message) {
        if (!ok) throw new IllegalArgumentException(message);
    }

    static double round(double value) {
        return Math.round(value * 10000.0) / 10000.0;
    }

    static long ceil(long value, long size) {
        return Math.ceilDiv(value, size);
    }

    static long gcd(long a, long b) {
        while (b != 0) {
            long t = a % b;
            a = b;
            b = t;
        }
        return a;
    }

    static long striped(long length, long width) {
        return length / (2 * width) * width + Math.min(width, length % (2 * width));
    }

    static long disk(long square) {
        if (square < 0) return 0;
        long count = 0;
        for (long z = 0; z * z <= square; z++) count += (z == 0 ? 1 : 2) * (2 * (long) Math.sqrt(square - z * z) + 1);
        return count;
    }

    static long[] shares(long total, long a, long b, long c) {
        long[] weights = {a, b, c}, portions = new long[3], rem = new long[3];
        long remaining = total, sum = a + b + c;
        for (int i = 0; i < 3; i++) {
            portions[i] = total * weights[i] / sum;
            rem[i] = total * weights[i] % sum;
            remaining -= portions[i];
        }
        while (remaining-- > 0) {
            int best = 0;
            for (int j = 1; j < 3; j++) if (rem[j] > rem[best]) best = j;
            portions[best]++;
            rem[best] = -1;
        }
        return portions;
    }

    static Plan plan(String name, String title, String desc, Function<long[], Report> math, Input... inputs) {
        return new Plan(name, title, desc, List.of(inputs), math);
    }

    public static List<Plan> plans() {
        return Plans.ALL;
    }
    // Lazy holder keeps static registration separate from shared arithmetic helpers.
    private static class Plans {
        static final List<Plan> ALL = java.util.stream.Stream.of(
                        SiteLayoutPlans.list(),
                        ShapeStudioPlans.list(),
                        SupplyLinePlans.list(),
                        MarketPlans.list(),
                        TimingLabPlans.list())
                .flatMap(Collection::stream)
                .toList();
    }

    public static List<AgentTool> create() {
        return plans().stream().map(Plan::tool).toList();
    }
}
