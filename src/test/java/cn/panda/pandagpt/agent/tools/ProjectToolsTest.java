package cn.panda.pandagpt.agent.tools;

import static org.junit.jupiter.api.Assertions.*;

import cn.panda.pandagpt.agent.ToolResult;
import com.google.gson.*;
import java.util.*;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

class ProjectToolsTest {
    private static final Map<String, String> CHECKS = Map.ofEntries(
            Map.entry("plot_chunks", "chunks_total 16"),
            Map.entry("grid_snap", "nearest -29"),
            Map.entry("rotate_offset", "east 4"),
            Map.entry("mirror_build", "x 10"),
            Map.entry("laser_angles", "distance 29.9333"),
            Map.entry("bearing_intersection", "z 50.0"),
            Map.entry("grade_profile", "level_steps 17"),
            Map.entry("diagonal_path", "positions 18"),
            Map.entry("road_crossing", "surface 422"),
            Map.entry("bridge_piers", "support_count 8"),
            Map.entry("square_check", "within_tolerance false"),
            Map.entry("cylinder_shell", "caps_extra 226"),
            Map.entry("sphere_shell", "total 962"),
            Map.entry("ellipse_rows", "floor 259"),
            Map.entry("pyramid_layers", "rims_only 449"),
            Map.entry("arch_profile", "blocks_with_bridges 57"),
            Map.entry("spiral_stair", "steps_per_turn 16"),
            Map.entry("hip_roof", "ridge 9"),
            Map.entry("pixel_polygon", "unique 8"),
            Map.entry("checker_tiles", "first_color 208"),
            Map.entry("window_bays", "windows 6"),
            Map.entry("excavate_pit", "free_volume 2992"),
            Map.entry("line_bottleneck", "backlog 90"),
            Map.entry("feed_buffer", "drain_minutes 12"),
            Map.entry("parallel_furnaces", "fuel 49"),
            Map.entry("nested_cargo", "boxes_if_possible 7"),
            Map.entry("round_trip_time", "seconds 870"),
            Map.entry("reorder_level", "threshold 470"),
            Map.entry("cascade_craft", "raw 25"),
            Map.entry("recipe_mix", "products 33"),
            Map.entry("reserve_yield", "input 755"),
            Map.entry("storage_partition", "saved 2"),
            Map.entry("unit_offer", "cost_a 180"),
            Map.entry("mixed_offer", "cost 165"),
            Map.entry("commission_quote", "net 1259"),
            Map.entry("break_even", "units 325"),
            Map.entry("loot_split", "extra_recipients 3"),
            Map.entry("weighted_shares", "a 51"),
            Map.entry("event_teams", "teams 5"),
            Map.entry("round_robin", "minutes 216"),
            Map.entry("drop_probability", "expected 2.5"),
            Map.entry("attempt_budget", "attempts 598"),
            Map.entry("container_signal", "signal 6"),
            Map.entry("sorter_threshold", "filter_items 42"),
            Map.entry("clock_alignment", "first_tick 27"),
            Map.entry("pulse_train", "high_ticks 32"),
            Map.entry("binary_panel", "high_bit_left 10101101"));

    @TestFactory
    List<DynamicTest> everyExampleAndEachInvalidField() {
        List<DynamicTest> tests = new ArrayList<>();
        var tools = ProjectTools.create();
        assertEquals(CHECKS.size(), tools.size());
        for (var plan : ProjectTools.plans()) {
            var tool = tools.stream()
                    .filter(t -> t.name().equals(plan.id()))
                    .findFirst()
                    .orElseThrow();
            tests.add(DynamicTest.dynamicTest(plan.id(), () -> {
                var args = new JsonObject();
                for (var f : plan.inputs()) args.addProperty(f.key(), f.example());
                var actual = tool.call(null, args).join();
                assertEquals(ToolResult.State.READ, actual.state(), actual.content());
                var expected = CHECKS.get(plan.id()).split(" ");
                assertEquals(
                        expected[1],
                        JsonParser.parseString(actual.content())
                                .getAsJsonObject()
                                .get(expected[0])
                                .getAsString(),
                        plan.id());
                assertEquals(
                        actual.content(),
                        plan.evaluate(plan.inputs().stream()
                                        .map(f -> Long.toString(f.example()))
                                        .toList())
                                .json());
                for (var input : plan.inputs()) {
                    for (var bad : List.of(
                            "1e15",
                            "1.2",
                            "-9223372036854775808",
                            Long.toString(input.min() - 1),
                            Long.toString(input.max() + 1))) {
                        args.addProperty(input.key(), bad);
                        assertEquals(
                                ToolResult.State.ERROR,
                                tool.call(null, args).join().state(),
                                input.key());
                    }
                    args.addProperty(input.key(), input.example());
                }
                args.addProperty("player", "someone");
                assertEquals(
                        ToolResult.State.ERROR, tool.call(null, args).join().state());
            }));
        }
        return tests;
    }

    @Test
    void crossChecksAgainstExhaustiveEnumeration() {
        for (int r = 1; r < 10; r++)
            for (int thickness = 1; thickness <= r + 1; thickness++) {
                long solid = 0;
                for (int x = -r; x <= r; x++)
                    for (int y = -r; y <= r; y++)
                        for (int z = -r; z <= r; z++) {
                            int sq = x * x + y * y + z * z;
                            if (sq <= r * r && (thickness > r || sq > (r - thickness) * (r - thickness))) solid++;
                        }
                assertEquals(
                        solid,
                        JsonParser.parseString(ShapeStudioPlans.sphereShell(r, thickness)
                                        .json())
                                .getAsJsonObject()
                                .get("total")
                                .getAsLong());
            }
        for (int n = 1; n < 500; n++) {
            var shares = ProjectTools.shares(n, 3, 2, 6);
            assertEquals(n, Arrays.stream(shares).sum());
            assertTrue(Math.abs(shares[2] - n * 6.0 / 11) < 1);
        }
        for (int target = 1; target <= 150; target++) {
            long optimum = Long.MAX_VALUE;
            for (int a = 0; a < 32; a++)
                for (int b = 0; b < 18; b++) if (5 * a + 9 * b >= target) optimum = Math.min(optimum, a * 7L + b * 11L);
            assertEquals(
                    optimum,
                    JsonParser.parseString(
                                    MarketPlans.mixedOffer(target, 5, 7, 9, 11).json())
                            .getAsJsonObject()
                            .get("cost")
                            .getAsLong());
        }
    }

    @Test
    void impossibleAndAmbiguousCasesRemainExplicit() {
        assertThrows(IllegalArgumentException.class, () -> SiteLayoutPlans.bearingIntersection(0, 0, 10, 10, 0, 10));
        assertThrows(IllegalArgumentException.class, () -> SiteLayoutPlans.bearingIntersection(0, 0, 45, 10, 0, -45));
        assertThrows(IllegalArgumentException.class, () -> TimingLabPlans.binaryPanel(128, 7));
        assertThrows(IllegalArgumentException.class, () -> TimingLabPlans.containerSignal(1, 64, 65));
        assertTrue(TimingLabPlans.clockAlignment(2, 0, 4, 1).json().contains("none"));
        assertTrue(SupplyLinePlans.feedBuffer(8, 40, 8, 64).json().contains("no_recovery"));
        assertTrue(MarketPlans.breakEven(100, 4, 4).json().contains("unreachable"));
    }
}
