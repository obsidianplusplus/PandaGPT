package cn.panda.pandagpt.agent.tools;

import static cn.panda.pandagpt.agent.Schema.*;
import static cn.panda.pandagpt.agent.tools.FieldTools.*;

import cn.panda.pandagpt.agent.AgentTool;
import cn.panda.pandagpt.agent.ToolResult;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import java.util.*;
import java.util.function.Function;

/** Reproducible planning functions. Counts describe the specified layout, never existing builds or commands. */
public final class EngineeringTools {
    private static final Gson JSON = new Gson();

    private EngineeringTools() {}

    private static AgentTool plan(
            String name, String description, JsonObject schema, Function<JsonObject, Object> calculate) {
        return AgentTool.readOnlyOf(name, description, schema, p -> true, null, (ctx, a) -> {
            try {
                return ToolResult.ok(JSON.toJson(calculate.apply(a)));
            } catch (IllegalArgumentException e) {
                return ToolResult.error(e.getMessage());
            }
        });
    }

    public static List<AgentTool> create() {
        return List.of(
                plan(
                        "circle_plan",
                        "Pixel circle or ring row spans and exact block count for an odd diameter around a single center.",
                        object(
                                integer("radius", "Block radius 1-64, diameter 2r+1", true),
                                integer("thickness", "1 to r+1. Default 1, r+1 fills the disk.", false)),
                        EngineeringTools::circle),
                plan(
                        "dome_layers",
                        "Upper hemispherical shell by layer, including equator but no base disk. Squared Euclidean lattice distance.",
                        object(
                                integer("radius", "Radius 1-48 around center block", true),
                                integer("thickness", "1 to r+1, default 1", false)),
                        EngineeringTools::dome),
                plan(
                        "gable_roof",
                        "Count a 45 degree gable roof with optional full overhang, two mirrored stair faces and solid ridge for odd spans. No end walls.",
                        object(
                                integer("width", "Wall span across the roof, 2-10000", true),
                                integer("length", "Length parallel to ridge, 1-10000", true),
                                integer("overhang", "Extra blocks on all four sides, 0-16", false)),
                        EngineeringTools::gable),
                plan(
                        "stair_layout",
                        "Plan a straight staircase with one rise per step and optional level landings. Reports footprint, pieces and fit.",
                        object(
                                integer("rise", "Total rise 1-4096", true),
                                integer("width", "Stair width, default 1", false),
                                integer(
                                        "landing_every",
                                        "Insert one flat row after this many steps, 0 disables",
                                        false),
                                integer("available_run", "Optional available horizontal rows", false)),
                        EngineeringTools::stairs),
                plan(
                        "irrigation_grid",
                        "Plan a flat rectangular farmland grid of same-level water sources and planting cells. Coordinates start at the corner, X and Z offsets.",
                        object(integer("width", "1-512", true), integer("depth", "1-512", true)),
                        EngineeringTools::water),
                plan(
                        "repeater_delay",
                        "Minimum chain of 1-4 tick repeaters for a desired delay in redstone ticks. No other delays assumed.",
                        object(integer("redstone_ticks", "Total desired delay 1-1000000 redstone ticks", true)),
                        a -> {
                            int t = num(a, "redstone_ticks", 1, 1000000);
                            return Map.of(
                                    "repeaters",
                                    (t + 3) / 4,
                                    "four_tick_repeaters",
                                    t / 4,
                                    "extra_repeater_setting_or_zero",
                                    t % 4,
                                    "game_ticks",
                                    t * 2,
                                    "nominal_seconds_at_20_tps",
                                    t / 10.0);
                        }),
                plan(
                        "signal_reach",
                        "Test a straight dust run, count repeater insertions needed between dust segments. No side inputs or connected components.",
                        object(
                                integer("dust", "Total dust pieces excluding repeaters, 1-1000000", true),
                                integer("first_power", "Strength on first dust, default 15", false)),
                        a -> {
                            int power = optional(a, "first_power", 15, 1, 15), dust = num(a, "dust", 1, 1000000);
                            int boosts = (Math.max(0, dust - power) + 14) / 15;
                            return Map.of(
                                    "last_dust_without_repeaters",
                                    Math.max(0, power - dust + 1),
                                    "inserted_repeaters",
                                    boosts,
                                    "max_dust_before_first_repeater",
                                    power,
                                    "max_dust_after_each",
                                    15,
                                    "positions_with_repeaters",
                                    dust + boosts);
                        }),
                plan(
                        "comparator_output",
                        "Compute the steady comparator output for compare and subtract modes from three actual input strengths.",
                        object(
                                integer("rear", "Rear input 0-15", true),
                                integer("left", "Left input 0-15, default 0", false),
                                integer("right", "Right input 0-15, default 0", false)),
                        a -> {
                            int back = num(a, "rear", 0, 15),
                                    side = Math.max(optional(a, "left", 0, 0, 15), optional(a, "right", 0, 0, 15));
                            return Map.of(
                                    "strongest_side",
                                    side,
                                    "compare_mode",
                                    back >= side ? back : 0,
                                    "subtract_mode",
                                    Math.max(0, back - side));
                        }));
    }

    // A negative squared radius designates an empty slice.
    private static int half(int squared) {
        return squared < 0 ? -1 : (int) Math.sqrt(squared);
    }

    private static int square(int x) {
        return x * x;
    }

    static Map<String, Object> circle(JsonObject a) {
        int r = num(a, "radius", 1, 64), t = optional(a, "thickness", 1, 1, r + 1), inner = r - t;
        int count = 0;
        List<List<Integer>> rows = new ArrayList<>();
        for (int z = 0; z <= r; z++) {
            int high = half(square(r) - square(z)), hole = inner < 0 ? -1 : half(square(inner) - square(z));
            int row = 2 * high + 1 - (hole < 0 ? 0 : 2 * hole + 1);
            count += z == 0 ? row : 2 * row;
            if (row > 0) rows.add(List.of(z, hole + 1, high));
        }
        return Map.of(
                "diameter",
                2 * r + 1,
                "blocks",
                count,
                "rows_abs_z_min_abs_x_max_abs_x",
                rows,
                "rule",
                "Mirror across X and Z, counting the center axes once.");
    }

    static Map<String, Object> dome(JsonObject a) {
        int r = num(a, "radius", 1, 48), t = optional(a, "thickness", 1, 1, r + 1), inner = r - t;
        int total = 0;
        List<Integer> rows = new ArrayList<>();
        for (int y = 0; y <= r; y++) {
            int outerSq = square(r) - square(y), innerSq = inner < 0 ? -1 : square(inner) - square(y);
            int layer = 0;
            for (int z = 0; z <= half(outerSq); z++) {
                int high = half(outerSq - square(z)), hole = half(innerSq - square(z));
                layer += (z == 0 ? 1 : 2) * (2 * high + 1 - (hole < 0 ? 0 : 2 * hole + 1));
            }
            rows.add(layer);
            total += layer;
        }
        return Map.of("blocks", total, "diameter", 2 * r + 1, "layers_bottom_up", rows, "equator_included", true);
    }

    static Map<String, Integer> gable(JsonObject a) {
        int e = optional(a, "overhang", 0, 0, 16),
                w = num(a, "width", 2, 10000) + 2 * e,
                d = num(a, "length", 1, 10000) + 2 * e;
        return Map.of(
                "span",
                w,
                "length",
                d,
                "stairs_each_slope",
                w / 2 * d,
                "stairs_total",
                2 * (w / 2) * d,
                "ridge_full_blocks",
                w % 2 * d,
                "rows_bottom_to_peak",
                (w + 1) / 2);
    }

    static Map<String, Object> stairs(JsonObject a) {
        int n = num(a, "rise", 1, 4096),
                w = optional(a, "width", 1, 1, 4096),
                frequency = optional(a, "landing_every", 0, 0, 4096);
        int flats = frequency == 0 ? 0 : (n - 1) / frequency, run = n + flats;
        Map<String, Object> result =
                new LinkedHashMap<>(Map.of("stair_blocks", n * w, "landing_blocks", flats * w, "run", run, "width", w));
        if (a.has("available_run")) result.put("fits", run <= num(a, "available_run", 1, 1000000));
        return result;
    }

    private static List<Integer> sources(int n) {
        List<Integer> offsets = new ArrayList<>();
        for (int start = 0; start < n; start += 9) offsets.add(start + (Math.min(9, n - start) - 1) / 2);
        return offsets;
    }

    static Map<String, Object> water(JsonObject a) {
        int w = num(a, "width", 1, 512), d = num(a, "depth", 1, 512);
        var x = sources(w);
        var z = sources(d);
        int water = x.size() * z.size();
        return Map.of(
                "water_blocks",
                water,
                "planting_cells",
                w * d - water,
                "water_x_offsets",
                x,
                "water_z_offsets",
                z,
                "rule",
                "Place water at every X/Z combination. Assumes flat ground, normal hydration, no freezing or evaporation.");
    }
}
