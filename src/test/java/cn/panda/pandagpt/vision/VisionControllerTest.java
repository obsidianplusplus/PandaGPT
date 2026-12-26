package cn.panda.pandagpt.vision;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import cn.panda.pandagpt.*;
import cn.panda.pandagpt.config.Settings;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.*;
import org.bukkit.Location;
import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitScheduler;
import org.bukkit.scheduler.BukkitTask;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class VisionControllerTest {
    @Test
    void ambientObservationIsSilentUsesBoundedSamplingAndNeverWritesPngOrCallsAi() throws Exception {
        Fixture f = fixture();
        when(f.player.getLocation()).thenReturn(new Location(f.world, .5, 64, .5));
        BukkitScheduler scheduler = mock(BukkitScheduler.class);
        when(f.plugin.getServer().getScheduler()).thenReturn(scheduler);
        BlockingQueue<Runnable> callbacks = new LinkedBlockingQueue<>();
        when(scheduler.runTask(eq(f.plugin), any(Runnable.class))).thenAnswer(i -> {
            callbacks.add(i.getArgument(1));
            return mock(BukkitTask.class);
        });
        var perception = mock(cn.panda.pandagpt.perception.PerceptionController.class);
        try (var vision = new VisionController(f.plugin, f.settings.vision(), folder)) {
            vision.attach(perception, f.settings.perception());
            assertTrue(vision.observe(f.player));
            for (int i = 0; i < 160 && callbacks.isEmpty(); i++) vision.tick();
            Runnable callback = callbacks.poll(5, TimeUnit.SECONDS);
            assertNotNull(callback);
            callback.run();
            var observation = org.mockito.ArgumentCaptor.forClass(cn.panda.pandagpt.perception.Observation.class);
            verify(perception).accept(eq(f.player), observation.capture());
            assertEquals(32, observation.getValue().camera().width());
            assertEquals(18, observation.getValue().camera().height());
            assertFalse(java.nio.file.Files.exists(folder.resolve("captures")));
            verify(f.player, never()).sendMessage(any(net.kyori.adventure.text.Component.class));
            verify(f.world, never()).getBlockAt(anyInt(), anyInt(), anyInt());
        }
    }

    @Test
    void exhaustedBudgetSkipsWorldReadsAndPressurePausesAmbientWork() {
        Fixture f = fixture();
        when(f.player.getLocation()).thenReturn(new Location(f.world, .5, 64, .5));
        try (var vision = new VisionController(f.plugin, f.settings.vision(), folder)) {
            vision.attach(mock(cn.panda.pandagpt.perception.PerceptionController.class), f.settings.perception());
            assertTrue(vision.observe(f.player));
            vision.tick(new cn.panda.pandagpt.performance.TickBudget(0, 8192, true));
            verify(f.world, never()).isChunkLoaded(anyInt(), anyInt());
            when(f.plugin.getServer().getAverageTickTime()).thenReturn(48.0);
            for (int i = 0; i < 40; i++) vision.tick();
            verify(f.world, never()).isChunkLoaded(anyInt(), anyInt());
            assertTrue(vision.status().contains("pressure=true"));
        }
    }

    @TempDir
    Path folder;

    private record Fixture(ChatGPTIntegration plugin, Player player, World world, Settings settings) {}

    private Fixture fixture() {
        ChatGPTIntegration plugin = mock(ChatGPTIntegration.class);
        Server server = mock(Server.class);
        Player player = mock(Player.class);
        World world = mock(World.class);
        var config = TestSupport.config();
        config.set("panda.vision.width", 16);
        config.set("panda.vision.height", 16);
        config.set("panda.vision.rays_per_tick", 16);
        config.set("panda.vision.time_budget_ms", 5);
        // 这些生命周期测试使用显式的地图色模式。
        config.set("panda.vision.textures.enabled", false);
        Settings settings = Settings.load(config);
        when(plugin.settings()).thenReturn(settings);
        when(plugin.getServer()).thenReturn(server);
        when(player.getUniqueId()).thenReturn(UUID.randomUUID());
        when(player.getWorld()).thenReturn(world);
        when(world.getUID()).thenReturn(UUID.randomUUID());
        when(server.getPlayer(player.getUniqueId())).thenReturn(player);
        when(player.isOnline()).thenReturn(true);
        when(player.hasPermission(anyString())).thenReturn(true);
        when(player.getEyeLocation()).thenReturn(new Location(world, .5, 64.5, .5));
        when(player.getClientViewDistance()).thenReturn(8);
        when(player.getSendViewDistance()).thenReturn(8);
        // 每条射线在读取世界之前就以“未知”结束。
        when(player.getSentChunkKeys()).thenReturn(Set.of());
        return new Fixture(plugin, player, world, settings);
    }

    @Test
    void strictTextureModeRefusesCaptureWhenAssetsAreMissing() {
        Fixture f = fixture();
        var config = TestSupport.config();
        config.set("panda.vision.textures.enabled", true);
        config.set("panda.vision.textures.fallback", false);
        var settings = Settings.load(config);
        try (var vision = new VisionController(f.plugin, settings.vision(), folder)) {
            var refused = vision.look(f.player, false);
            assertTrue(refused.isCompletedExceptionally());
            assertTrue(vision.status().contains("captures=0"));
            assertTrue(vision.status().contains("assets_present=false"));
            verify(f.player, never()).getEyeLocation();
            verify(f.world, never()).getBlockAt(anyInt(), anyInt(), anyInt());
        }
    }

    @Test
    void inspectTargetUsesOneBudgetedRayWithoutTexturesImagesOrUnsentReads() throws Exception {
        Fixture f = fixture();
        var config = TestSupport.config();
        config.set("panda.vision.textures.enabled", true);
        var settings = Settings.load(config);
        var perception = mock(cn.panda.pandagpt.perception.PerceptionController.class);
        try (var vision = new VisionController(f.plugin, settings.vision(), folder)) {
            vision.attach(perception, settings.perception());
            when(f.player.hasPermission("pandagpt.vision")).thenReturn(false);
            assertTrue(vision.inspectTarget(f.player).isCompletedExceptionally());
            when(f.player.hasPermission("pandagpt.vision")).thenReturn(true);
            var request = vision.inspectTarget(f.player);
            vision.tick(new cn.panda.pandagpt.performance.TickBudget(0, 8192, true));
            assertFalse(request.isDone());
            vision.tick(new cn.panda.pandagpt.performance.TickBudget(1_000_000_000, 8192, true));
            var capture = request.get(5, TimeUnit.SECONDS);
            assertNull(capture.image());
            assertFalse(capture.saved());
            assertEquals(1, capture.observation().camera().width());
            assertEquals(1, capture.observation().camera().height());
            assertTrue(capture.summary().contains("Unknown"));
            assertTrue(capture.observation().observedBlocks().isEmpty());
            verify(perception).acceptTarget(f.player, capture.observation());
            verify(perception, never()).accept(any(), any());
            verify(f.world, never()).getBlockAt(anyInt(), anyInt(), anyInt());
            assertFalse(java.nio.file.Files.exists(folder.resolve("captures")));
        }
    }

    @Test
    void inspectTargetReturnsTheFirstHitAndTheCaptureScopedRegion() throws Exception {
        Fixture f = fixture();
        when(f.player.getSentChunkKeys()).thenReturn(Set.of(BlockRaycaster.chunkKey(0, 0)));
        when(f.world.isChunkLoaded(0, 0)).thenReturn(true);
        when(f.world.getMaxHeight()).thenReturn(320);
        var air = mock(org.bukkit.block.Block.class);
        var wall = mock(org.bukkit.block.Block.class);
        var data = mock(org.bukkit.block.data.BlockData.class);
        var empty = spy(org.bukkit.Material.AIR);
        var solid = spy(org.bukkit.Material.STONE);
        doReturn(true).when(empty).isAir();
        doReturn(false).when(solid).isAir();
        when(air.getType()).thenReturn(empty);
        when(wall.getType()).thenReturn(solid);
        when(wall.getBlockData()).thenReturn(data);
        when(data.getAsString()).thenReturn("minecraft:stone");
        when(data.getMapColor()).thenReturn(org.bukkit.Color.GRAY);
        when(f.world.getBlockAt(anyInt(), anyInt(), anyInt())).thenReturn(air);
        when(f.world.getBlockAt(0, 64, 2)).thenReturn(wall);
        when(wall.rayTrace(any(), any(), anyDouble(), eq(org.bukkit.FluidCollisionMode.ALWAYS)))
                .thenReturn(new org.bukkit.util.RayTraceResult(
                        new org.bukkit.util.Vector(.5, 64.5, 2), wall, org.bukkit.block.BlockFace.NORTH));
        try (var vision = new VisionController(f.plugin, f.settings.vision(), folder)) {
            var request = vision.inspectTarget(f.player);
            vision.tick(new cn.panda.pandagpt.performance.TickBudget(1_000_000_000, 8192, true));
            var capture = request.get(5, TimeUnit.SECONDS);
            assertTrue(capture.summary()
                    .contains("capture=" + capture.observation().captureId()));
            assertTrue(capture.summary().contains("#1 STONE"));
            assertEquals(
                    "minecraft:stone", capture.observation().surfaces().get(1).state());
            verify(f.world, never()).getBlockAt(0, 64, 3);
        }
    }

    @Test
    void captureNeedsPermissionAndMovementCancelsTheJob() {
        Fixture f = fixture();
        try (var vision = new VisionController(f.plugin, f.settings.vision(), folder)) {
            when(f.player.hasPermission("pandagpt.vision")).thenReturn(false);
            assertTrue(vision.look(f.player, false).isCompletedExceptionally());
            assertTrue(vision.status().contains("captures=0"));
            when(f.player.hasPermission("pandagpt.vision")).thenReturn(true);
            var pending = vision.look(f.player, false);
            assertTrue(vision.status().contains("captures=1"));
            when(f.player.getEyeLocation()).thenReturn(new Location(f.world, 10, 64.5, .5));
            vision.tick();
            assertTrue(vision.status().contains("captures=0"));
            // 移动导致的取消以本地化原因结束 future，Agent 会把原因告诉玩家。
            var error = assertThrows(java.util.concurrent.ExecutionException.class, pending::get);
            assertEquals(
                    "vision.moved",
                    ((cn.panda.pandagpt.i18n.Localized) error.getCause())
                            .localized()
                            .key());
            var retry = vision.look(f.player, false);
            assertFalse(retry.isDone());
            when(f.player.getEyeLocation()).thenReturn(new Location(f.world, 20, 64.5, .5));
            vision.tick();
            assertTrue(retry.isCompletedExceptionally());
            assertTrue(vision.look(f.player, false).isCompletedExceptionally());
            verify(f.world, never()).getBlockAt(anyInt(), anyInt(), anyInt());
        }
    }

    @Test
    void onlyChangesToSampledBlocksCancelACapture() {
        Fixture f = fixture();
        try (var vision = new VisionController(f.plugin, f.settings.vision(), folder)) {
            vision.look(f.player, false);
            vision.tick();
            // 附近的流水或红石变化不在已命中的方块中，不应取消采样。
            vision.changed(f.world.getUID(), new cn.panda.pandagpt.perception.SceneObjects.Pos(1, 64, 1));
            assertTrue(vision.status().contains("captures=1"));
        }
    }

    @Test
    void perTickQuotaIsSharedAndCancelPreventsFutureWorldReads() {
        Fixture f = fixture();
        when(f.player.getSentChunkKeys()).thenReturn(Set.of(BlockRaycaster.chunkKey(0, 0)));
        Player other = mock(Player.class);
        when(other.getUniqueId()).thenReturn(UUID.randomUUID());
        when(other.getWorld()).thenReturn(f.world);
        when(other.isOnline()).thenReturn(true);
        when(other.hasPermission(anyString())).thenReturn(true);
        when(other.getEyeLocation()).thenReturn(new Location(f.world, .5, 64.5, .5));
        when(other.getClientViewDistance()).thenReturn(8);
        when(other.getSendViewDistance()).thenReturn(8);
        when(other.getSentChunkKeys()).thenReturn(Set.of(BlockRaycaster.chunkKey(0, 0)));
        when(f.plugin.getServer().getPlayer(other.getUniqueId())).thenReturn(other);
        try (var vision = new VisionController(f.plugin, f.settings.vision(), folder)) {
            vision.look(f.player, false);
            vision.look(other, false);
            vision.tick();
            assertTrue(vision.status().contains("captures=2"));
            // 16 条射线的预算是共享的，而不是每名玩家 16 条。
            verify(f.world, atMost(16)).isChunkLoaded(0, 0);
            vision.cancel(f.player.getUniqueId());
            vision.cancel(other.getUniqueId());
            vision.tick();
            assertTrue(vision.status().contains("captures=0"));
            verify(f.world, never()).getBlockAt(anyInt(), anyInt(), anyInt());
        }
    }

    private void finish(Fixture f, VisionController vision) throws Exception {
        var scheduler = mock(BukkitScheduler.class);
        when(f.plugin.getServer().getScheduler()).thenReturn(scheduler);
        BlockingQueue<Runnable> callbacks = new LinkedBlockingQueue<>();
        when(scheduler.runTask(eq(f.plugin), any(Runnable.class))).thenAnswer(invocation -> {
            callbacks.add(invocation.getArgument(1));
            return mock(BukkitTask.class);
        });
        for (int i = 0; i < 120 && callbacks.isEmpty(); i++)
            vision.tick(new cn.panda.pandagpt.performance.TickBudget(1_000_000_000, 8192, true));
        Runnable done = callbacks.poll(5, TimeUnit.SECONDS);
        assertNotNull(done);
        done.run();
    }

    @Test
    void quickScanProvidesPrivateBoundedGridAndLeavesTheFullLensAvailable() throws Exception {
        Fixture f = fixture();
        when(f.player.getLocation()).thenReturn(new Location(f.world, .5, 64, .5));
        var perception = mock(cn.panda.pandagpt.perception.PerceptionController.class);
        try (var vision = new VisionController(f.plugin, f.settings.vision(), folder)) {
            vision.attach(perception, f.settings.perception());
            var scan = vision.scan(f.player);
            finish(f, vision);
            assertEquals(75, scan.get().points().size());
            assertTrue(scan.get().points().stream().allMatch(p -> p.kind() == RaySample.Kind.UNSENT_OR_UNLOADED));
            assertEquals(48, scan.get().observation().range());
            verify(perception).acceptScan(f.player, scan.get().observation());
            verify(perception, never()).accept(any(), any());
            verify(perception, never()).accept(any(), any(), anyBoolean());
            assertFalse(java.nio.file.Files.exists(folder.resolve("captures")));
            assertTrue(vision.scan(f.player).isCompletedExceptionally());
            assertFalse(vision.look(f.player, false).isDone());
        }
    }

    @Test
    void geometryWorksWithoutTexturesAndRecordsNoImagesEvenWithSaveEnabled() throws Exception {
        Fixture f = fixture();
        var config = TestSupport.config();
        config.set("panda.vision.textures.fallback", false);
        config.set("panda.vision.textures.enabled", true);
        config.set("panda.vision.save_images", true);
        var settings = Settings.load(config);
        when(f.player.getLocation()).thenReturn(new Location(f.world, .5, 64, .5));
        var perception = mock(cn.panda.pandagpt.perception.PerceptionController.class);
        try (var vision = new VisionController(f.plugin, settings.vision(), folder)) {
            vision.attach(perception, settings.perception());
            var capture = vision.look(f.player, false, VisionRequest.scan());
            finish(f, vision);
            assertNull(capture.get().image());
            assertFalse(capture.get().saved());
            assertTrue(capture.get().summary().contains("samples=64x36"));
            assertTrue(capture.get().summary().contains("unavailable=2304"));
            assertTrue(capture.get().summary().contains("Text-only"));
            verify(perception).accept(f.player, capture.get().observation(), true);
            assertFalse(java.nio.file.Files.exists(folder.resolve("captures")));
        }
    }

    @Test
    void missingPackFallsBackAndOnlyTheRequestedViewIsEncodedWithoutArchives() throws Exception {
        Fixture f = fixture();
        var config = TestSupport.config();
        config.set("panda.vision.width", 32);
        config.set("panda.vision.height", 18);
        config.set("panda.vision.textures.enabled", true);
        config.set("panda.vision.save_images", false);
        try (var vision = new VisionController(f.plugin, Settings.load(config).vision(), folder)) {
            var capture = vision.look(
                    f.player, false, new VisionRequest(VisionRequest.Lens.ZOOM, SceneRenderer.View.CLEAN, true));
            finish(f, vision);
            assertNotNull(capture.get().image());
            assertFalse(capture.get().saved());
            assertTrue(capture.get().summary().contains("Map-color fallback."));
            assertTrue(capture.get().summary().contains("Clean color"));
            assertTrue(vision.status().contains("texture_fallbacks=1"));
            assertFalse(java.nio.file.Files.exists(folder.resolve("captures")));
        }
    }

    @Test
    void cancellingPendingLookStopsTicksAndDoesNotPublishAScene() {
        Fixture f = fixture();
        try (var vision = new VisionController(f.plugin, f.settings.vision(), folder)) {
            var pending = vision.look(f.player, false, VisionRequest.scan());
            pending.cancel(false);
            vision.tick();
            assertTrue(vision.status().contains("captures=0"));
            verify(f.world, never()).getBlockAt(anyInt(), anyInt(), anyInt());
        }
    }

    @Test
    void lookCompletesWithAnImageAndSavesAlignedFiles() throws Exception {
        Fixture f = fixture();
        BukkitScheduler scheduler = mock(BukkitScheduler.class);
        when(f.plugin.getServer().getScheduler()).thenReturn(scheduler);
        BlockingQueue<Runnable> callbacks = new LinkedBlockingQueue<>();
        when(scheduler.runTask(eq(f.plugin), any(Runnable.class))).thenAnswer(invocation -> {
            callbacks.add(invocation.getArgument(1));
            return mock(BukkitTask.class);
        });
        try (var vision = new VisionController(f.plugin, f.settings.vision(), folder)) {
            var capture = vision.look(f.player, false);
            for (int i = 0; i < 60 && callbacks.isEmpty(); i++) vision.tick();
            Runnable complete = callbacks.poll(5, TimeUnit.SECONDS);
            assertNotNull(complete);
            complete.run();
            assertTrue(capture.isDone());
            assertNotNull(capture.get().image());
            assertTrue(capture.get().summary().contains("NOT client screenshot"));
            assertTrue(vision.status().contains("captures=0"));
            var files =
                    folder.resolve("captures").resolve(f.player.getUniqueId().toString());
            for (String name :
                    List.of("color.png", "clean.png", "spatial.png", "depth.png", "labels.png", "metadata.json"))
                assertTrue(java.nio.file.Files.size(files.resolve(name)) > 0);
            var digests = com.google.gson.JsonParser.parseString(
                            java.nio.file.Files.readString(files.resolve("metadata.json")))
                    .getAsJsonObject()
                    .getAsJsonObject("image_sha256");
            assertEquals(5, digests.size());
            for (String name : digests.keySet()) {
                var bytes = java.nio.file.Files.readAllBytes(files.resolve(name));
                assertEquals(
                        HexFormat.of()
                                .formatHex(java.security.MessageDigest.getInstance("SHA-256")
                                        .digest(bytes)),
                        digests.get(name).getAsString());
            }
            assertEquals(
                    16,
                    javax.imageio.ImageIO.read(files.resolve("color.png").toFile())
                            .getWidth());
        }
    }
}
