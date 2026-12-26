package cn.panda.pandagpt.vision;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.*;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.BlockData;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;
import org.junit.jupiter.api.Test;

class BlockRaycasterTest {
    private final Camera camera = new Camera(new Camera.Vec3(.5, 64.5, .5), 0, 0, 3, 3, 70);
    private static final Set<Long> START = Set.of(BlockRaycaster.chunkKey(0, 0));

    private static World corridor() {
        World world = mock(World.class);
        when(world.getMinHeight()).thenReturn(-64);
        when(world.getMaxHeight()).thenReturn(320);
        when(world.isChunkLoaded(0, 0)).thenReturn(true);
        Block air = mock(Block.class);
        Material type = spy(Material.AIR);
        doReturn(true).when(type).isAir();
        when(air.getType()).thenReturn(type);
        when(world.getBlockAt(anyInt(), anyInt(), anyInt())).thenReturn(air);
        return world;
    }

    private static Block put(World world, int z, Material material) {
        Block block = mock(Block.class);
        Material type = spy(material);
        doReturn(false).when(type).isAir();
        when(block.getType()).thenReturn(type);
        BlockData data = mock(BlockData.class);
        when(block.getBlockData()).thenReturn(data);
        when(data.getMapColor()).thenReturn(Color.fromRGB(0x888888));
        when(data.getAsString()).thenReturn("minecraft:" + material.name().toLowerCase(Locale.ROOT));
        when(block.rayTrace(any(Location.class), any(Vector.class), anyDouble(), eq(FluidCollisionMode.ALWAYS)))
                .thenReturn(new RayTraceResult(new Vector(.5, 64.5, z), block, BlockFace.NORTH));
        when(world.getBlockAt(0, 64, z)).thenReturn(block);
        return block;
    }

    @Test
    void transparencyIsOptInAndDoesNotChangeFirstHit() {
        World world = corridor();
        put(world, 1, Material.GLASS);
        put(world, 2, Material.RED_STAINED_GLASS_PANE);
        put(world, 3, Material.STONE);
        var first = new BlockRaycaster(world, START).trace(camera, camera.forward(), 8);
        assertEquals("GLASS", first.material());
        assertNull(first.behind());
        verify(world, never()).getBlockAt(0, 64, 2);
        var limited = new BlockRaycaster(world, START, 1).trace(camera, camera.forward(), 8);
        assertEquals("RED_STAINED_GLASS_PANE", limited.behind().material());
        assertNull(limited.behind().behind());
        verify(world, never()).getBlockAt(0, 64, 3);
        var complete = new BlockRaycaster(world, START, 3).trace(camera, camera.forward(), 8);
        assertEquals(first.withBehind(complete.behind()), complete);
        RaySample wall = complete.behind().behind();
        assertEquals("STONE", wall.material());
        assertEquals(2.5, wall.distance());
        assertNull(wall.behind());
        verify(world, never()).getBlockAt(0, 64, 4);
        assertThrows(IllegalArgumentException.class, () -> new BlockRaycaster(world, START, 4));
        assertThrows(IllegalArgumentException.class, () -> new BlockRaycaster(world, START, -1));
    }

    @Test
    void transparentLayersShareCellAndRangeBudgetsEvenAcrossTicks() {
        World world = corridor();
        put(world, 1, Material.LIGHT_BLUE_STAINED_GLASS);
        put(world, 2, Material.WATER);
        var caster = new BlockRaycaster(world, START, 2);
        caster.beginTick(1);
        var trace = caster.begin(camera, camera.forward(), 4);
        int[] quota = {3};
        assertNull(trace.advance(() -> quota[0]-- > 0));
        assertTrue(trace.hasHit(0, 64, 1));
        assertTrue(trace.hasHit(0, 64, 2));
        assertFalse(trace.hasHit(0, 65, 2));
        assertEquals(3, caster.reads());
        caster.beginTick(2);
        quota[0] = 2;
        var result = trace.advance(() -> quota[0]-- > 0);
        assertEquals("LIGHT_BLUE_STAINED_GLASS", result.material());
        assertEquals("WATER", result.behind().material());
        assertEquals(
                RaySample.Kind.NO_HIT_WITHIN_RANGE, result.behind().behind().kind());
        assertEquals(5, caster.reads());
        assertSame(result, trace.advance(() -> fail("completed ray must not spend more budget")));
        verify(world, never()).getBlockAt(0, 64, 5);
    }

    @Test
    void transparentSurfacesCannotRevealUnsentUnloadedOrWithdrawnChunks() {
        World world = corridor();
        put(world, 15, Material.GLASS_PANE);
        var both = Set.of(BlockRaycaster.chunkKey(0, 0), BlockRaycaster.chunkKey(0, 1));
        var unsent = new BlockRaycaster(world, START, 2);
        unsent.beginTick(2, both);
        var result = unsent.trace(camera, camera.forward(), 24);
        assertEquals(RaySample.Kind.UNSENT_OR_UNLOADED, result.behind().kind());
        verify(world, never()).isChunkLoaded(0, 1);
        var caster = new BlockRaycaster(world, both, 2);
        caster.beginTick(1);
        var trace = caster.begin(camera, camera.forward(), 24);
        int[] quota = {16};
        assertNull(trace.advance(() -> quota[0]-- > 0));
        caster.beginTick(2, START);
        var withdrawn = trace.advance(() -> true);
        assertEquals(result, withdrawn);
        verify(world, never()).isChunkLoaded(0, 1);
        caster.beginTick(3, both);
        var unloaded = caster.trace(camera, camera.forward(), 24);
        assertEquals(result, unloaded);
        verify(world).isChunkLoaded(0, 1);
        verify(world, never()).getBlockAt(0, 64, 16);
    }

    @Test
    void opaqueAndUncertainShapesEndBackgroundSampling() {
        World world = corridor();
        put(world, 1, Material.GLASS);
        Block stop = put(world, 2, Material.TINTED_GLASS);
        var caster = new BlockRaycaster(world, START, 3);
        RaySample tinted = caster.trace(camera, camera.forward(), 8);
        assertEquals("TINTED_GLASS", tinted.behind().material());
        assertNull(tinted.behind().behind());
        when(stop.rayTrace(any(), any(), anyDouble(), any())).thenReturn(null);
        assertNull(caster.trace(camera, camera.forward(), 8).behind());
        when(stop.rayTrace(any(), any(), anyDouble(), any()))
                .thenReturn(new RayTraceResult(new Vector(.5, 64.5, 6), stop, BlockFace.NORTH));
        assertNull(caster.trace(camera, camera.forward(), 8).behind());
        verify(world, never()).getBlockAt(0, 64, 3);
    }

    @Test
    void longRaysYieldAndCacheIsDiscardedAtTickBoundaries() {
        World world = mock(World.class);
        Block air = mock(Block.class);
        Material material = spy(Material.AIR);
        doReturn(true).when(material).isAir();
        when(air.getType()).thenReturn(material);
        when(world.getMinHeight()).thenReturn(-64);
        when(world.getMaxHeight()).thenReturn(320);
        when(world.isChunkLoaded(anyInt(), anyInt())).thenReturn(true);
        when(world.getBlockAt(anyInt(), anyInt(), anyInt())).thenReturn(air);
        Set<Long> sent = new HashSet<>();
        for (int z = 0; z <= 6; z++) sent.add(BlockRaycaster.chunkKey(0, z));
        var raycaster = new BlockRaycaster(world, sent);
        raycaster.beginTick(1);
        var trace = raycaster.begin(camera, camera.forward(), 96);
        var budget = new cn.panda.pandagpt.performance.TickBudget(1000000000, 3, true);
        assertNull(trace.advance(budget::cell));
        assertEquals(3, raycaster.reads());
        assertEquals(
                RaySample.Kind.NO_HIT_WITHIN_RANGE, trace.advance(() -> true).kind());
        assertEquals(97, raycaster.reads());
        assertEquals(
                RaySample.Kind.NO_HIT_WITHIN_RANGE,
                raycaster
                        .begin(camera, camera.forward(), 96)
                        .advance(() -> true)
                        .kind());
        assertEquals(97, raycaster.reads());
        assertEquals(97, raycaster.cacheHits());
        raycaster.beginTick(2);
        raycaster.begin(camera, camera.forward(), 96).advance(() -> true);
        assertEquals(194, raycaster.reads());
        verify(world, times(2)).isChunkLoaded(0, 0);
    }

    @Test
    void neverReadsOrLoadsUnsentOrUnloadedChunks() {
        World world = mock(World.class);
        RaySample result = new BlockRaycaster(world, Set.of()).trace(camera, camera.forward(), 96);
        assertEquals(RaySample.Kind.UNSENT_OR_UNLOADED, result.kind());
        verify(world, never()).getBlockAt(anyInt(), anyInt(), anyInt());
        when(world.isChunkLoaded(0, 0)).thenReturn(false);
        result = new BlockRaycaster(world, Set.of(BlockRaycaster.chunkKey(0, 0))).trace(camera, camera.forward(), 96);
        assertEquals(RaySample.Kind.UNSENT_OR_UNLOADED, result.kind());
        verify(world, never()).getBlockAt(anyInt(), anyInt(), anyInt());
        verify(world, never()).getChunkAt(anyInt(), anyInt());
    }

    @Test
    void choosesTheNearestBlockAndCopiesSurfaceData() {
        World world = mock(World.class);
        Block air = mock(Block.class), wall = mock(Block.class);
        BlockData data = mock(BlockData.class);
        when(world.isChunkLoaded(0, 0)).thenReturn(true);
        when(world.getMinHeight()).thenReturn(-64);
        when(world.getMaxHeight()).thenReturn(320);
        Material airType = spy(Material.AIR), stoneType = spy(Material.STONE);
        doReturn(true).when(airType).isAir();
        doReturn(false).when(stoneType).isAir();
        when(air.getType()).thenReturn(airType);
        when(wall.getType()).thenReturn(stoneType);
        when(world.getBlockAt(anyInt(), anyInt(), anyInt())).thenReturn(air);
        when(world.getBlockAt(0, 64, 2)).thenReturn(wall);
        when(wall.rayTrace(any(Location.class), any(Vector.class), anyDouble(), eq(FluidCollisionMode.ALWAYS)))
                .thenReturn(new RayTraceResult(new Vector(.5, 64.5, 2), wall, BlockFace.NORTH));
        when(wall.getBlockData()).thenReturn(data);
        when(data.getMapColor()).thenReturn(Color.fromRGB(0x888888));
        when(data.getAsString()).thenReturn("minecraft:stone");
        when(wall.getLightLevel()).thenReturn((byte) 12);
        RaySample result =
                new BlockRaycaster(world, Set.of(BlockRaycaster.chunkKey(0, 0))).trace(camera, camera.forward(), 8);
        assertEquals(RaySample.Kind.HIT, result.kind());
        assertEquals(1.5, result.distance(), 1e-12);
        assertEquals("STONE", result.material());
        assertEquals("NORTH", result.face());
        verify(world, never()).getBlockAt(0, 64, 3);
    }

    @Test
    void chunkKeysMatchPaperForNegativeCoordinates() {
        for (int x : new int[] {-5, 0, 7})
            for (int z : new int[] {-3, 0, 9}) assertEquals(Chunk.getChunkKey(x, z), BlockRaycaster.chunkKey(x, z));
    }
}
