package cn.panda.pandagpt.agent.tools;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import cn.panda.pandagpt.ChatGPTIntegration;
import cn.panda.pandagpt.agent.*;
import cn.panda.pandagpt.config.Settings;
import cn.panda.pandagpt.vision.BlockRaycaster;
import com.google.gson.*;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Exercise tool boundaries and check the compact plans against independent block-by-block models. */
class FieldEngineeringTest {
    private static final Gson JSON = new Gson();
    private final ChatGPTIntegration plugin = mock(ChatGPTIntegration.class);
    private final Settings settings = mock(Settings.class);
    private final World world = mock(World.class);
    private final Player player = mock(Player.class);
    private final UUID id = UUID.randomUUID();
    private final ToolContext context =
            new ToolContext(player, new AgentTurn(id, AgentTurn.Kind.CONVERSATION, "规划"), "zh_CN");
    private final List<AgentTool> live = FieldTools.create(plugin);
    private final Map<String, AgentTool> tools = Stream.concat(live.stream(), EngineeringTools.create().stream())
            .collect(Collectors.toMap(AgentTool::name, tool -> tool));

    @BeforeEach
    void setUp() {
        when(plugin.settings()).thenReturn(settings);
        when(settings.environmentEnabled()).thenReturn(true);
        when(player.hasPermission("pandagpt.use")).thenReturn(true);
        when(player.isOnline()).thenReturn(true);
        when(player.getUniqueId()).thenReturn(id);
        when(player.getWorld()).thenReturn(world);
        when(player.getLocation()).thenReturn(new Location(world, 0, 64, 0));
        when(world.getMinHeight()).thenReturn(-64);
        when(world.getMaxHeight()).thenReturn(320);
    }

    private ToolResult call(String name, Map<String, ?> args) {
        return tools.get(name)
                .call(context, JSON.toJsonTree(args).getAsJsonObject())
                .join();
    }

    private JsonObject read(String name, Map<String, ?> args) {
        var result = call(name, args);
        assertEquals(ToolResult.State.READ, result.state(), result.content());
        return JsonParser.parseString(result.content()).getAsJsonObject();
    }

    private void reject(String name, Map<String, ?> args) {
        var result = call(name, args);
        assertEquals(ToolResult.State.ERROR, result.state(), name + " " + result.content());
    }

    @Test
    void liveReadsRecheckEnvironmentPermissionAndRequesterAtInvocation() {
        assertEquals(17, tools.size());
        assertEquals(9, live.size());
        assertTrue(tools.values().stream().allMatch(AgentTool::independentRead));
        assertTrue(live.stream().allMatch(t -> t.available(player)));
        when(settings.environmentEnabled()).thenReturn(false);
        for (var tool : live) {
            assertFalse(tool.available(player));
            reject(tool.name(), Map.of());
        }
        assertEquals(4, read("circle_plan", Map.of("radius", 1)).get("blocks").getAsInt());
        when(settings.environmentEnabled()).thenReturn(true);
        when(player.hasPermission("pandagpt.use")).thenReturn(false);
        for (var tool : live) {
            assertFalse(tool.available(player));
            reject(tool.name(), Map.of());
        }
        when(player.hasPermission("pandagpt.use")).thenReturn(true);
        when(player.getUniqueId()).thenReturn(UUID.randomUUID());
        reject("chunk_layout", Map.of());
        when(player.getUniqueId()).thenReturn(id);
        when(player.isOnline()).thenReturn(false);
        reject("altitude_range", Map.of());
        verify(player, never()).getWorld();
        verify(player, never()).getLocation();
    }

    @Test
    void rejectsMalformedNumbersMissingPairsAndOversizedPlans() {
        for (Object radius : List.of(0, 65, -1, false, "3.1415", 2.1, 1e30, 4294967297L, List.of(1), Map.of()))
            reject("circle_plan", Map.of("radius", radius));
        reject("circle_plan", Map.of("radius", 2, "thickness", 4));
        reject("dome_layers", Map.of("radius", 49));
        reject("gable_roof", Map.of("width", 3, "length", 1, "overhang", 17));
        reject("stair_layout", Map.of("rise", 3, "width", 0));
        reject("irrigation_grid", Map.of("width", 1, "depth", 513));
        reject("repeater_delay", Map.of("redstone_ticks", 1000001));
        reject("signal_reach", Map.of("dust", 1, "first_power", 0));
        reject("comparator_output", Map.of("rear", 15, "left", 16));
        reject("border_clearance", Map.of("z", 0));
        reject("chunk_layout", Map.of("x", -1));
        reject("chunk_layout", Map.of("x", -30000001, "z", 0));
        reject("local_offset", Map.of("forward", 3, "up", 4097));
        reject("travel_waypoints", Map.of("x", 1, "z", 2, "interval", 0));
    }

    @Test
    void circleRowsAndCountsMatchEveryLatticePointIncludingAxes() {
        for (int r : List.of(1, 2, 5, 13, 64)) {
            for (int thickness : List.of(1, r, r + 1)) {
                var plan = read("circle_plan", Map.of("radius", r, "thickness", thickness));
                assertEquals(2 * r + 1, plan.get("diameter").getAsInt());
                boolean[][] quadrant = new boolean[r + 1][r + 1];
                for (var span : plan.getAsJsonArray("rows_abs_z_min_abs_x_max_abs_x")) {
                    var row = span.getAsJsonArray();
                    int z = row.get(0).getAsInt(),
                            min = row.get(1).getAsInt(),
                            max = row.get(2).getAsInt();
                    assertTrue(min <= max);
                    for (int x = min; x <= max; x++) {
                        assertFalse(quadrant[z][x]);
                        quadrant[z][x] = true;
                    }
                }
                int blocks = 0;
                for (int z = -r; z <= r; z++) {
                    for (int x = -r; x <= r; x++) {
                        double distance = Math.sqrt(x * x + z * z);
                        boolean expected = distance <= r && distance > r - thickness;
                        assertEquals(expected, quadrant[Math.abs(z)][Math.abs(x)]);
                        if (expected) blocks++;
                    }
                }
                assertEquals(blocks, plan.get("blocks").getAsInt());
            }
        }
    }

    @Test
    void domeLayersMatchUpperHalfOfEnumeratedSphereFromEquatorToCap() {
        for (int r : List.of(1, 3, 7, 48)) {
            for (int thickness : List.of(1, 2, r + 1)) {
                var plan = read("dome_layers", Map.of("radius", r, "thickness", thickness));
                var layers = plan.getAsJsonArray("layers_bottom_up");
                assertTrue(plan.get("equator_included").getAsBoolean());
                assertEquals(r + 1, layers.size());
                int total = 0;
                for (int y = 0; y <= r; y++) {
                    int layer = 0;
                    for (int x = -r; x <= r; x++) {
                        for (int z = -r; z <= r; z++) {
                            double distance = Math.sqrt(x * x + y * y + z * z);
                            if (distance <= r && distance > r - thickness) layer++;
                        }
                    }
                    assertEquals(layer, layers.get(y).getAsInt());
                    total += layer;
                }
                assertEquals(total, plan.get("blocks").getAsInt());
            }
        }
    }

    @Test
    void gableOverhangExtendsBothAxesAndOnlyOddSpansNeedARidge() {
        var odd = read("gable_roof", Map.of("width", 5, "length", 8, "overhang", 2));
        assertEquals(9, odd.get("span").getAsInt());
        assertEquals(12, odd.get("length").getAsInt());
        assertEquals(48, odd.get("stairs_each_slope").getAsInt());
        assertEquals(96, odd.get("stairs_total").getAsInt());
        assertEquals(12, odd.get("ridge_full_blocks").getAsInt());
        assertEquals(5, odd.get("rows_bottom_to_peak").getAsInt());
        var even = read("gable_roof", Map.of("width", 6, "length", 8));
        assertEquals(0, even.get("ridge_full_blocks").getAsInt());
        assertEquals(48, even.get("stairs_total").getAsInt());
    }

    @Test
    void landingsOnlySeparateFlightsAndRunIncludesThem() {
        var stairs = read("stair_layout", Map.of("rise", 12, "width", 3, "landing_every", 4, "available_run", 14));
        assertEquals(36, stairs.get("stair_blocks").getAsInt());
        assertEquals(6, stairs.get("landing_blocks").getAsInt());
        assertEquals(14, stairs.get("run").getAsInt());
        assertTrue(stairs.get("fits").getAsBoolean());
        assertFalse(read("stair_layout", Map.of("rise", 12, "landing_every", 4, "available_run", 13))
                .get("fits")
                .getAsBoolean());
        assertEquals(12, read("stair_layout", Map.of("rise", 12)).get("run").getAsInt());
    }

    @Test
    void waterGridCoversEveryCellIncludingThinAndPartialStrips() {
        for (int width : List.of(1, 8, 9, 10, 23, 512)) {
            for (int depth : List.of(1, 9, 17, 18, 19, 512)) {
                var plan = read("irrigation_grid", Map.of("width", width, "depth", depth));
                var xs = plan.getAsJsonArray("water_x_offsets");
                var zs = plan.getAsJsonArray("water_z_offsets");
                boolean[][] hydrated = new boolean[width][depth];
                for (var sourceX : xs) {
                    for (var sourceZ : zs) {
                        int x = sourceX.getAsInt(), z = sourceZ.getAsInt();
                        assertTrue(x >= 0 && x < width && z >= 0 && z < depth);
                        for (int i = Math.max(0, x - 4); i <= Math.min(width - 1, x + 4); i++) {
                            for (int j = Math.max(0, z - 4); j <= Math.min(depth - 1, z + 4); j++)
                                hydrated[i][j] = true;
                        }
                    }
                }
                for (var row : hydrated) for (boolean wet : row) assertTrue(wet);
                int water = Math.ceilDiv(width, 9) * Math.ceilDiv(depth, 9);
                assertEquals(water, xs.size() * zs.size());
                assertEquals(water, plan.get("water_blocks").getAsInt());
                assertEquals(width * depth - water, plan.get("planting_cells").getAsInt());
            }
        }
    }

    @Test
    void repeaterChainHasExactDelayWithFewestPieces() {
        for (int ticks : List.of(1, 3, 4, 5, 7, 8, 999999, 1000000)) {
            var plan = read("repeater_delay", Map.of("redstone_ticks", ticks));
            int full = plan.get("four_tick_repeaters").getAsInt();
            int extra = plan.get("extra_repeater_setting_or_zero").getAsInt();
            assertTrue(extra >= 0 && extra < 4);
            assertEquals(ticks, full * 4 + extra);
            assertEquals(Math.ceilDiv(ticks, 4), plan.get("repeaters").getAsInt());
            assertEquals(2 * ticks, plan.get("game_ticks").getAsInt());
            assertEquals(ticks / 10.0, plan.get("nominal_seconds_at_20_tps").getAsDouble());
        }
    }

    @Test
    void weakDustInputOnlyNeedsBoostAfterLastPoweredPiece() {
        for (int power : List.of(1, 8, 15)) {
            for (int dust : List.of(1, power, power + 1, power + 15, power + 16, 1000000)) {
                var plan = read("signal_reach", Map.of("dust", dust, "first_power", power));
                int repeaters = plan.get("inserted_repeaters").getAsInt();
                assertTrue(power + 15 * repeaters >= dust);
                assertTrue(repeaters == 0 || power + 15 * (repeaters - 1) < dust);
                assertEquals(
                        dust + repeaters, plan.get("positions_with_repeaters").getAsInt());
                assertEquals(
                        Math.max(0, power - (dust - 1)),
                        plan.get("last_dust_without_repeaters").getAsInt());
            }
        }
    }

    @Test
    void comparatorUsesStrongestSideAndPassesEqualPowerOnlyInCompareMode() {
        for (int left : List.of(0, 9, 15)) {
            for (int right : List.of(0, 9, 15)) {
                var output = read("comparator_output", Map.of("rear", 9, "left", left, "right", right));
                assertEquals(
                        left > 9 || right > 9 ? 0 : 9,
                        output.get("compare_mode").getAsInt());
                assertEquals(
                        left == 0 && right == 0 ? 9 : 0,
                        output.get("subtract_mode").getAsInt());
            }
        }
        var sides = read("comparator_output", Map.of("rear", 15, "left", 3, "right", 8));
        assertEquals(7, sides.get("subtract_mode").getAsInt());
    }

    @Test
    void dimensionTraitsUseWorldRulesInsteadOfAssumingDimensionDefaults() {
        when(world.getEnvironment()).thenReturn(World.Environment.NETHER);
        when(world.isRespawnAnchorWorks()).thenReturn(true);
        when(world.hasCeiling()).thenReturn(true);
        when(world.getLogicalHeight()).thenReturn(128);
        when(world.getCoordinateScale()).thenReturn(5.5);
        var info = JSON.toJsonTree(FieldTools.traits(world, 37, false)).getAsJsonObject();
        assertEquals("NETHER", info.get("environment").getAsString());
        assertTrue(info.get("anchor_works").getAsBoolean());
        assertFalse(info.get("bed_works").getAsBoolean());
        assertTrue(info.get("ceiling").getAsBoolean());
        assertEquals(128, info.get("logical_height").getAsInt());
        assertEquals(5.5, info.get("coordinate_scale").getAsDouble());
        assertEquals(37, info.get("sleep_percentage").getAsInt());
        assertFalse(info.get("world_pvp").getAsBoolean());
    }

    @Test
    void bordersUseBlockCenterAndSeparatePersonalDisplayFromWorldLimit() {
        var global = mock(WorldBorder.class);
        var personal = mock(WorldBorder.class);
        when(world.getWorldBorder()).thenReturn(global);
        when(global.getCenter()).thenReturn(new Location(world, -10, 0, 0));
        when(global.getSize()).thenReturn(20.0);
        assertFalse(read("border_clearance", Map.of()).has("personal_display"));
        when(player.getWorldBorder()).thenReturn(personal);
        when(personal.getCenter()).thenReturn(new Location(world, -21, 0, -1));
        when(personal.getSize()).thenReturn(12.0);
        var bounds = read("border_clearance", Map.of("x", -21, "z", -4));
        var edge = bounds.getAsJsonObject("world");
        assertEquals("west", edge.get("closest_or_exceeded").getAsString());
        assertEquals(-0.5, edge.get("edge_clearance").getAsDouble());
        var display = bounds.getAsJsonObject("personal_display");
        assertEquals("north", display.get("closest_or_exceeded").getAsString());
        assertEquals(3.5, display.get("edge_clearance").getAsDouble());
    }

    @Test
    void heightIncludesLowestAndExcludesWorldMax() {
        var whole = read("altitude_range", Map.of("base_y", -64, "height", 384));
        assertTrue(whole.get("fits_vertical_bounds").getAsBoolean());
        assertEquals(319, whole.get("top_inclusive").getAsInt());
        assertEquals(384, whole.get("available_above_base_including_base").getAsInt());
        assertFalse(read("altitude_range", Map.of("base_y", -65))
                .get("fits_vertical_bounds")
                .getAsBoolean());
        assertFalse(read("altitude_range", Map.of("height", 257))
                .get("fits_vertical_bounds")
                .getAsBoolean());
        assertTrue(read("altitude_range", Map.of("height", 256))
                .get("fits_vertical_bounds")
                .getAsBoolean());
    }

    @Test
    void daylightTracksNextBoundaryAndDoesNotEstimateFrozenOrUnknownTime() {
        for (var phase : Map.of(0, "day", 12000, "sunset", 13000, "night", 23000, "sunrise")
                .entrySet()) {
            var at = JSON.toJsonTree(FieldTools.clock(phase.getKey(), false, true))
                    .getAsJsonObject();
            assertEquals(phase.getValue(), at.get("phase").getAsString());
            String key = "ticks_until_" + phase.getValue();
            assertEquals(24000, at.get(key).getAsInt());
            var before = JSON.toJsonTree(FieldTools.clock(phase.getKey() - 1, false, true))
                    .getAsJsonObject();
            assertEquals(1, before.get(key).getAsInt());
        }
        for (var time : List.of(
                FieldTools.clock(0, false, false), FieldTools.clock(0, true, true), FieldTools.clock(0, false, null))) {
            var frozen = JSON.toJsonTree(time).getAsJsonObject();
            assertFalse(frozen.get("countdown_available").getAsBoolean());
            assertFalse(frozen.has("ticks_until_day"));
        }
    }

    @Test
    void localClimateSamplesOnlySentLoadedInBoundsPlayerBlock() {
        when(player.getLocation()).thenReturn(new Location(world, -0.1, 64, -16.5));
        when(player.getSentChunkKeys()).thenReturn(Set.of());
        reject("local_climate", Map.of());
        verify(world, never()).isChunkLoaded(anyInt(), anyInt());
        when(player.getSentChunkKeys()).thenReturn(Set.of(BlockRaycaster.chunkKey(-1, -2)));
        reject("local_climate", Map.of());
        when(world.isChunkLoaded(-1, -2)).thenReturn(true);
        for (int y : List.of(-65, 320)) {
            when(player.getLocation()).thenReturn(new Location(world, -0.1, y, -16.5));
            reject("local_climate", Map.of());
        }
        verify(world, never()).getBlockAt(anyInt(), anyInt(), anyInt());
        when(player.getLocation()).thenReturn(new Location(world, -0.1, -64, -16.5));
        var block = mock(Block.class);
        when(world.getBlockAt(-1, -64, -17)).thenReturn(block);
        when(block.getTemperature()).thenReturn(0.25);
        when(block.getHumidity()).thenReturn(0.5);
        when(block.getLightFromSky()).thenReturn((byte) 13);
        when(block.getLightFromBlocks()).thenReturn((byte) 6);
        when(player.getPlayerWeather()).thenReturn(WeatherType.CLEAR);
        when(world.hasStorm()).thenReturn(true);
        var climate = read("local_climate", Map.of());
        assertEquals(0.25, climate.get("temperature").getAsDouble());
        assertEquals(0.5, climate.get("humidity").getAsDouble());
        assertEquals(13, climate.get("sky_light").getAsInt());
        assertEquals(6, climate.get("block_light").getAsInt());
        assertEquals("CLEAR", climate.get("personal_override").getAsString());
        assertTrue(climate.get("world_storm").getAsBoolean());
        verify(world).getBlockAt(-1, -64, -17);
    }

    @Test
    void compassRejectsOtherWorldIgnoresVerticalDistanceAndWrapsTurn() {
        var other = mock(World.class);
        when(player.getCompassTarget()).thenReturn(new Location(other, 5, 0, 0));
        reject("compass_bearing", Map.of());
        when(player.getCompassTarget()).thenReturn(new Location(world, 0, 200, 0));
        assertTrue(read("compass_bearing", Map.of()).get("at_target_xz").getAsBoolean());
        when(player.getLocation()).thenReturn(new Location(world, 0, 64, 0, 170, 45));
        when(player.getCompassTarget()).thenReturn(new Location(world, 5, 200, 0));
        var bearing = read("compass_bearing", Map.of());
        assertEquals(5.0, bearing.get("horizontal_blocks").getAsDouble());
        assertEquals(-90.0, bearing.get("yaw").getAsDouble());
        assertEquals(100.0, bearing.get("turn_right_degrees_signed").getAsDouble());
    }

    @Test
    void chunkAndRegionFloorDivideAcrossNegativeBoundariesWithoutWorldAccess() {
        when(player.getLocation()).thenReturn(new Location(world, -0.25, -16.1, -512.1));
        var chunk = read("chunk_layout", Map.of());
        assertEquals(JsonParser.parseString("[-1,-33]"), chunk.get("chunk_xz"));
        assertEquals(JsonParser.parseString("[15,15]"), chunk.get("local_xz"));
        assertEquals(JsonParser.parseString("[-16,-528]"), chunk.get("min_xz"));
        assertEquals(JsonParser.parseString("[-1,-513]"), chunk.get("max_xz"));
        assertEquals(JsonParser.parseString("[-1,-2]"), chunk.get("region_xz"));
        assertEquals(-2, chunk.get("at_current_y_section").getAsInt());
        var edge = read("chunk_layout", Map.of("x", -512, "z", 512));
        assertEquals(JsonParser.parseString("[-1,1]"), edge.get("region_xz"));
        assertEquals(JsonParser.parseString("[0,0]"), edge.get("local_xz"));
        verifyNoInteractions(world);
    }

    @Test
    void cardinalOffsetsDoNotFloorTinyNegativeRoundingErrorsIntoAdjacentBlocks() {
        when(player.getLocation()).thenReturn(new Location(world, 0, 64, 0, 180, 90));
        var north = read("local_offset", Map.of("forward", 10));
        assertEquals(JsonParser.parseString("[0,64,-10]"), north.get("block_xyz"));
        when(player.getLocation()).thenReturn(new Location(world, 0, 64, 0, 90, -80));
        var west = read("local_offset", Map.of("forward", -5, "up", 2));
        assertEquals(JsonParser.parseString("[5,66,0]"), west.get("block_xyz"));
        when(player.getLocation()).thenReturn(new Location(world, -0.5, 64.8, -0.5, 0, 45));
        var south = read("local_offset", Map.of("forward", 2, "right", 3, "up", -1));
        assertEquals(JsonParser.parseString("[-4,63,1]"), south.get("block_xyz"));
    }

    @Test
    void waypointsPaginateDiagonalRouteAndHandleZeroDistanceWithoutTerrainLookup() {
        var first = read("travel_waypoints", Map.of("x", -51, "z", 68, "interval", 5));
        assertEquals(17, first.get("legs").getAsInt());
        assertEquals(16, first.get("next_offset").getAsInt());
        assertFalse(first.get("terrain_checked").getAsBoolean());
        var points = first.getAsJsonArray("checkpoints_xz");
        assertEquals(16, points.size());
        assertEquals(JsonParser.parseString("[-3,4]"), points.get(0));
        assertEquals(JsonParser.parseString("[-48,64]"), points.get(15));
        var last = read("travel_waypoints", Map.of("x", -51, "z", 68, "interval", 5, "offset", 16));
        assertEquals(JsonParser.parseString("[[-51,68]]"), last.get("checkpoints_xz"));
        assertEquals(-1, last.get("next_offset").getAsInt());
        reject("travel_waypoints", Map.of("x", -51, "z", 68, "interval", 5, "offset", 17));
        var zero = read("travel_waypoints", Map.of("x", 0, "z", 0, "interval", 10));
        assertEquals(0, zero.get("legs").getAsInt());
        assertEquals(0, zero.getAsJsonArray("checkpoints_xz").size());
        verifyNoInteractions(world);
    }
}
