package cn.panda.pandagpt.perception;

import static cn.panda.pandagpt.perception.PerceptionFixtures.*;
import static org.junit.jupiter.api.Assertions.*;

import cn.panda.pandagpt.vision.Camera;
import cn.panda.pandagpt.vision.RaySample;
import java.util.*;
import org.junit.jupiter.api.Test;

class SceneViewTest {
    private static final RaySample UNKNOWN = RaySample.empty(RaySample.Kind.UNSENT_OR_UNLOADED);
    private static final RaySample CLEAR = RaySample.empty(RaySample.Kind.NO_HIT_WITHIN_RANGE);
    private static final PerceptionSettings SETTINGS = new PerceptionSettings(true, 30, 10, 20, 16, 2, true, 900, 2);
    private final UUID world = UUID.randomUUID(), owner = UUID.randomUUID();
    private final SceneHistory history = new SceneHistory(SETTINGS);

    private Observation blocks(long time, String first) {
        return scene(
                world,
                time,
                camera(3, 2),
                List.of(hit(0, 1, 4, first), UNKNOWN, hit(3, 1, 4, "FURNACE"), CLEAR, hit(4, 2, 6, "GLASS"), CLEAR),
                List.of());
    }

    private static EntityObservation mob(UUID id, String type, double z, long time) {
        return new EntityObservation(
                id,
                type,
                "",
                new Camera.Vec3(.5, 1.6, z),
                new SpatialSurvey.Box(-.1, .6, z - .3, 1.1, 2.6, z + .3),
                true,
                "NEARBY_NOT_VISIBILITY_CHECKED",
                0,
                0,
                0,
                0,
                0,
                time);
    }

    @Test
    void pixelQueriesUseTheOriginalGridAndDistinguishUnknownFromNoHit() {
        history.accept(owner, blocks(1000, "CHEST"));
        var view = history.get(owner, world, 1010);
        assertTrue(view.header().contains("samples=3x2"));
        assertTrue(view.pixel(0, 0).contains("state=minecraft:chest"));
        assertTrue(view.pixel(0, 0).contains("region=#1"));
        assertTrue(view.pixel(1000, 0).contains("sample_xy=2,0"));
        assertTrue(view.pixel(1000, 0).contains("state=minecraft:furnace"));
        assertTrue(view.pixel(500, 0).contains("unknown"));
        assertTrue(view.pixel(500, 1000).contains("minecraft:glass"));
        assertTrue(view.pixel(1000, 1000).contains("no block hit"));
        assertThrows(IllegalArgumentException.class, () -> view.pixel(-1, 20));
        assertThrows(IllegalArgumentException.class, () -> view.pixel(1001, 20));
    }

    @Test
    void originalStateIsPerSampleNotTheEntireMergedRegionAndIndexIsBounded() {
        RaySample off = hit(0, 0, 0, "REDSTONE_WIRE");
        RaySample on = new RaySample(
                RaySample.Kind.HIT,
                4.567,
                off.material(),
                "minecraft:redstone_wire[power=15]",
                "NORTH",
                0xffffff,
                9,
                new Camera.Vec3(1.5, .5, 0),
                1,
                0,
                0);
        history.accept(owner, scene(world, 1000, camera(2, 1), List.of(off, on), List.of()));
        var view = history.get(owner, world, 1000);
        assertTrue(view.pixel(0, 0).contains("region=#1"));
        assertTrue(view.pixel(1000, 0).contains("region=#1"));
        assertTrue(view.pixel(1000, 0).contains("power=15"));
        assertFalse(view.pixel(0, 0).contains("power=15"));
        List<RaySample> hits = new ArrayList<>();
        for (int i = 0; i < 2049; i++) hits.add(hit(i, 2, 0, "STONE"));
        hits.add(hits.getFirst());
        Map<SceneObjects.Pos, String> retained = new HashMap<>();
        var pixels = new ScenePixels(hits, retained);
        assertEquals(2048, retained.size());
        assertEquals(RaySample.Kind.HIT, pixels.at(2048).kind());
        assertNull(pixels.at(2048).block());
        assertEquals(pixels.at(0), pixels.at(2049));
    }

    @Test
    void crowdedViewsStillRetainTheCenterAndNumberedFocusAnchors() {
        List<RaySample> pixels = new ArrayList<>();
        for (int y = 0; y < 64; y++) for (int x = 0; x < 80; x++) pixels.add(hit(x, y, 4, "STONE"));
        pixels.set(pixels.size() - 1, hit(79, 63, 4, "BARREL"));
        var view = scene(world, 1000, camera(80, 64), pixels, List.of());
        history.accept(owner, view);
        assertEquals(2048, view.observedBlocks().size());
        assertNotNull(view.samples().at(32 * 80 + 40).block());
        assertTrue(history.get(owner, world, 1000).pixel(1000, 1000).contains("region=#1"));
        assertTrue(
                history.get(owner, world, 1000).search("", "", "", "barrel", 24).contains("#1 BARREL"));
    }

    @Test
    void queriesPreserveIdsFilterByThirdsAndMeasureAnchorCenters() {
        history.accept(owner, blocks(1000, "CHEST"));
        var view = history.get(owner, world, 1010);
        assertTrue(view.search("left", "top", "block", "chest", 4).contains("#1 CHEST"));
        assertTrue(view.search("right", "top", "block", "furnace", 4).contains("#2 FURNACE"));
        assertTrue(view.search("center", "bottom", "block", "", 4).contains("GLASS"));
        assertTrue(view.search("right", "bottom", "block", "", 4).contains("matches=0"));
        assertTrue(view.search("left", "top", "block", "chest", 3).contains("matches=0"));
        assertTrue(view.search("any", "any", "any", "#2", 10).contains("#2 FURNACE"));
        String relation = view.measure("#1", "#2");
        assertTrue(relation.contains("distance_3d=3.0"), relation);
        assertTrue(relation.contains("to_on_screen=right,aligned_y"));
        assertTrue(view.measure("#2", "#1").contains("delta_xyz=(-3.0,0.0,0.0)"));
        assertThrows(IllegalArgumentException.class, () -> view.measure("#1", "#1"));
        assertThrows(IllegalArgumentException.class, () -> view.measure("#1", "E1"));
    }

    @Test
    void occludedAndOutOfFrameEntitiesRemainPrivateAndIdsStayAligned() {
        var hidden = mob(UUID.randomUUID(), "SKELETON", 6, 1000);
        var active = mob(UUID.randomUUID(), "ZOMBIE", 2.5, 1000);
        var behind = mob(UUID.randomUUID(), "CREEPER", -3, 1000);
        var first = scene(
                world,
                1000,
                camera(33, 19),
                Collections.nCopies(33 * 19, hit(0, 1, 4, "STONE")),
                List.of(hidden, active, behind));
        history.accept(owner, first);
        var view = history.get(owner, world, 1010);
        String result = view.search("center", "middle", "entity", "", 24);
        assertTrue(result.contains("E2 ZOMBIE"), result);
        assertTrue(first.context().contains("E2 ZOMBIE"));
        assertFalse(first.context().contains("SKELETON"));
        assertFalse(first.context().contains("CREEPER"));
        assertFalse(result.contains("SKELETON"));
        assertFalse(result.contains("CREEPER"));
        assertThrows(IllegalArgumentException.class, () -> view.measure("E1", "E2"));
        assertTrue(view.measure("E2", "#1").contains("STONE"));
        assertTrue(view.pixel(500, 500).contains("E2 ZOMBIE"));
        assertFalse(view.pixel(100, 100).contains("ZOMBIE"));
    }

    @Test
    void aBoxVisibleElsewhereCannotPierceTheNearerBlockAtTheRequestedPixel() {
        var entity = mob(UUID.randomUUID(), "ZOMBIE", 5, 1000);
        var pixels = new ArrayList<>(Collections.nCopies(65 * 37, CLEAR));
        pixels.set(18 * 65 + 32, hit(0, 1, 4, "STONE"));
        history.accept(owner, scene(world, 1000, camera(65, 37), pixels, List.of(entity)));
        var view = history.get(owner, world, 1000);
        assertTrue(view.search("", "", "entity", "", 24).contains("E1 ZOMBIE"));
        assertFalse(view.pixel(500, 500).contains("ZOMBIE"));
    }

    @Test
    void onlySharedEvidenceIsComparedEvenAfterAChangeEvent() {
        var before = blocks(1000, "CHEST");
        history.accept(owner, before);
        history.invalidate(world, new SceneObjects.Pos(0, 1, 4));
        assertNull(history.get(owner, world, 1100));
        history.accept(owner, scene(world, 2000, camera(2, 1), List.of(hit(0, 1, 4, "STONE"), UNKNOWN), List.of()));
        var view = history.get(owner, world, 2010);
        String report = view.compare(before.captureId().toString());
        assertTrue(report.contains("shared_block_positions=1 states_changed=1"));
        assertTrue(report.contains("minecraft:chest -> minecraft:stone"));
        assertFalse(report.contains("GLASS"));
        assertFalse(report.contains("furnace"));
        assertThrows(IllegalArgumentException.class, () -> view.compare("bad"));
        assertThrows(
                IllegalArgumentException.class,
                () -> history.get(owner, world, 11001).compare(""));
    }

    @Test
    void entityDeltasCompareTheSameVisibleEntityAgainstAFixedEye() {
        var id = UUID.randomUUID();
        var hidden = mob(UUID.randomUUID(), "SKELETON", 10, 1000);
        var camera = camera(65, 37);
        var samples = Collections.nCopies(65 * 37, hit(0, 1, 4, "STONE"));
        history.accept(owner, scene(world, 1000, camera, samples, List.of(mob(id, "ZOMBIE", 3.5, 1000), hidden)));
        history.accept(owner, scene(world, 2000, camera, samples, List.of(hidden, mob(id, "ZOMBIE", 2.5, 2000))));
        String comparison = history.get(owner, world, 2100).compare("");
        assertTrue(comparison.contains("E2 ZOMBIE"), comparison);
        assertTrue(comparison.contains("range_delta_to_fixed_current_eye=-1.0"));
        assertFalse(comparison.contains("SKELETON"));
    }

    @Test
    void worldPlayerTtlAndCapacityAreEnforcedAndUnknownNeverMeansGone() {
        history.accept(owner, blocks(1000, "CHEST"));
        assertNull(history.get(owner, world, 999));
        assertNull(history.get(owner, world, 11001));
        assertNull(history.get(owner, UUID.randomUUID(), 1000));
        assertNull(history.get(UUID.randomUUID(), world, 1000));
        var otherWorld = UUID.randomUUID();
        history.accept(owner, scene(otherWorld, 2000, camera(1, 1), List.of(UNKNOWN), List.of()));
        assertThrows(
                IllegalArgumentException.class,
                () -> history.get(owner, otherWorld, 2000).compare(""));
        history.accept(UUID.randomUUID(), blocks(2001, "CHEST"));
        history.accept(UUID.randomUUID(), blocks(2002, "CHEST"));
        assertNull(history.get(owner, otherWorld, 2002));
    }
}
