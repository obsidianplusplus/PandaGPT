package cn.panda.pandagpt.perception;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SpatialMemoryTest {
    @TempDir
    Path folder;

    private SpatialMemory.Landmark landmark(UUID world, String name) {
        return new SpatialMemory.Landmark(
                name,
                world,
                new SceneObjects.Pos(-1, 64, 5),
                "minecraft:crafting_table",
                "explicit_player_mark",
                1000,
                1000);
    }

    @Test
    void confirmingByTokenUsesTheOriginalPlayerEvidenceAndRevisionOnlyOnce() throws Exception {
        UUID player = UUID.randomUUID(), world = UUID.randomUUID();
        try (var memory = new SpatialMemory(folder, 4, s -> fail(s))) {
            assertTrue(memory.persistLandmark(player, landmark(world, "Forge")).join());
            var event = memory.view(player).game().events().getFirst();
            var preview = memory.prepareForget(player, event.id()).join();
            UUID token = preview.token();
            var refused = java.util.concurrent.CompletionException.class;
            assertThrows(
                    refused,
                    () -> memory.confirmForgetByToken(UUID.randomUUID(), token, preview.confirmation())
                            .join());
            assertThrows(
                    refused,
                    () -> memory.confirmForgetByToken(player, token, "确认").join());
            assertTrue(memory.persistLandmark(player, landmark(world, "Tower")).join());
            assertThrows(
                    refused,
                    () -> memory.confirmForgetByToken(player, token, preview.confirmation())
                            .join());
            var fresh = memory.prepareForget(player, event.id()).join();
            assertTrue(memory.confirmForgetByToken(player, fresh.token(), fresh.confirmation())
                    .join());
            assertEquals(List.of(landmark(world, "Tower")), memory.view(player).landmarks());
            assertThrows(
                    refused,
                    () -> memory.confirmForgetByToken(player, fresh.token(), fresh.confirmation())
                            .join());
        }
    }

    @Test
    void explicitPlaceAcknowledgementChecksStorageAndReflectsFailures() throws Exception {
        UUID player = UUID.randomUUID(), world = UUID.randomUUID();
        var place = landmark(world, "Workbench");
        try (var memory = new SpatialMemory(folder, 4, s -> fail(s))) {
            assertTrue(memory.persistLandmark(player, place).get(5, java.util.concurrent.TimeUnit.SECONDS));
            assertEquals(List.of(place), memory.view(player).landmarks());
        }
        try (var reloaded = new SpatialMemory(folder, 4, s -> fail(s))) {
            reloaded.view(player);
            assertTrue(reloaded.drain(5000));
            assertEquals(List.of(place), reloaded.view(player).landmarks());
        }
        Path invalid = Files.writeString(folder.resolve("not-a-directory"), "occupied");
        try (var broken = new SpatialMemory(invalid, 4, ignored -> {})) {
            assertFalse(broken.persistLandmark(player, place).get(5, java.util.concurrent.TimeUnit.SECONDS));
            assertTrue(broken.view(player).landmarks().isEmpty());
        }
    }

    @Test
    void blockEventStormDoesNotFillTheIoQueueOrInvalidateAnotherWorld() throws Exception {
        UUID player = UUID.randomUUID(), world = UUID.randomUUID();
        List<String> errors = new java.util.concurrent.CopyOnWriteArrayList<>();
        try (var memory = new SpatialMemory(folder, 2, errors::add)) {
            memory.remember(player, landmark(world, "table"));
            assertTrue(memory.drain(5000));
            var entered = new java.util.concurrent.CountDownLatch(1);
            var release = new java.util.concurrent.CountDownLatch(1);
            memory.edit(player, data -> {
                entered.countDown();
                try {
                    release.await(5, java.util.concurrent.TimeUnit.SECONDS);
                } catch (InterruptedException e) {
                    throw new AssertionError(e);
                }
                return data;
            });
            assertTrue(entered.await(5, java.util.concurrent.TimeUnit.SECONDS));
            memory.invalidate(UUID.randomUUID(), new SceneObjects.Pos(-1, 64, 5));
            assertEquals(1000, memory.view(player).landmarks().getFirst().verifiedAt());
            for (int i = 0; i < 10000; i++) memory.invalidate(world, new SceneObjects.Pos(-1, 64, 5));
            assertEquals(0, memory.view(player).landmarks().getFirst().verifiedAt());
            release.countDown();
            assertTrue(memory.drain(5000));
            assertTrue(errors.isEmpty(), errors.toString());
            // 没有变化时重复读取复用同一个不可变快照。
            assertSame(memory.view(player), memory.view(player));
        }
    }

    @Test
    void aNewQueuedLandmarkIsInvalidatedBeforeItsFirstDiskWrite() throws Exception {
        UUID player = UUID.randomUUID(), world = UUID.randomUUID();
        try (var memory = new SpatialMemory(folder, 4, s -> fail(s))) {
            memory.view(player);
            assertTrue(memory.drain(5000));
            var entered = new java.util.concurrent.CountDownLatch(1);
            var release = new java.util.concurrent.CountDownLatch(1);
            memory.edit(player, data -> {
                entered.countDown();
                try {
                    release.await(5, java.util.concurrent.TimeUnit.SECONDS);
                } catch (InterruptedException e) {
                    throw new AssertionError(e);
                }
                return data;
            });
            assertTrue(entered.await(5, java.util.concurrent.TimeUnit.SECONDS));
            assertTrue(memory.remember(player, landmark(world, "new-table")));
            memory.invalidate(world, new SceneObjects.Pos(-1, 64, 5));
            release.countDown();
            assertTrue(memory.drain(5000));
            assertEquals(0, memory.view(player).landmarks().getFirst().verifiedAt());
        }
    }

    @Test
    void automaticDiscoveriesDoNotEvictExplicitPlayerLandmarks() throws Exception {
        UUID player = UUID.randomUUID(), world = UUID.randomUUID();
        try (var memory = new SpatialMemory(folder, 4, s -> fail(s))) {
            for (int i = 0; i < 32; i++) {
                memory.remember(player, landmark(world, "manual" + i));
                assertTrue(memory.drain(5000));
            }
            memory.remember(
                    player,
                    new SpatialMemory.Landmark(
                            "auto",
                            world,
                            new SceneObjects.Pos(3, 64, 3),
                            "minecraft:furnace",
                            "raycast_visible_surface",
                            2000,
                            2000));
            assertTrue(memory.drain(5000));
            assertEquals(32, memory.view(player).landmarks().size());
            assertTrue(memory.view(player).landmarks().stream()
                    .allMatch(l -> l.source().equals("explicit_player_mark")));
        }
    }

    @Test
    void invalidationWinsOverAnInFlightMemoryEditAndReleasedSlotsCanBeReused() throws Exception {
        UUID player = UUID.randomUUID(), world = UUID.randomUUID();
        try (var memory = new SpatialMemory(folder, 1, s -> fail(s))) {
            memory.remember(player, landmark(world, "table"));
            assertTrue(memory.drain(5000));
            var entered = new java.util.concurrent.CountDownLatch(1);
            var release = new java.util.concurrent.CountDownLatch(1);
            memory.edit(player, data -> {
                entered.countDown();
                try {
                    assertTrue(release.await(5, java.util.concurrent.TimeUnit.SECONDS));
                } catch (InterruptedException e) {
                    throw new AssertionError(e);
                }
                return new SpatialMemory.Data(data.landmarks(), "quiet", "", 1);
            });
            assertTrue(entered.await(5, java.util.concurrent.TimeUnit.SECONDS));
            memory.invalidate(world, new SceneObjects.Pos(-1, 64, 5));
            assertEquals(0, memory.view(player).landmarks().getFirst().verifiedAt());
            release.countDown();
            assertTrue(memory.drain(5000));
            assertEquals(0, memory.view(player).landmarks().getFirst().verifiedAt());
            memory.release(player);
            assertTrue(memory.drain(5000));
            UUID other = UUID.randomUUID();
            assertTrue(memory.remember(other, landmark(world, "other")));
            assertTrue(memory.drain(5000));
            assertEquals(1, memory.view(other).landmarks().size());
        }
    }

    @Test
    void persistsPrivateLandmarksModesGoalsAndInvalidationAcrossRestarts() throws Exception {
        UUID player = UUID.randomUUID(), other = UUID.randomUUID(), world = UUID.randomUUID();
        try (var memory = new SpatialMemory(folder, 4, s -> fail(s))) {
            assertTrue(memory.remember(player, landmark(world, "工作台")));
            assertTrue(memory.edit(player, d -> new SpatialMemory.Data(d.landmarks(), "quiet", "IRON_PICKAXE", 2)));
            assertTrue(memory.drain(5000));
            assertEquals(1, memory.view(player).landmarks().size());
            assertTrue(memory.view(other).landmarks().isEmpty());
            memory.invalidate(world, new SceneObjects.Pos(-1, 64, 5));
            assertEquals(0, memory.view(player).landmarks().getFirst().verifiedAt());
            assertTrue(memory.drain(5000));
        }
        try (var memory = new SpatialMemory(folder, 4, s -> fail(s))) {
            memory.view(player);
            assertTrue(memory.drain(5000));
            assertEquals("quiet", memory.view(player).mode());
            assertEquals("IRON_PICKAXE", memory.view(player).goal());
            assertEquals(2, memory.view(player).quantity());
            assertEquals(0, memory.view(player).landmarks().getFirst().verifiedAt());
            assertTrue(memory.context(player, UUID.randomUUID(), 3000).endsWith("[]"));
        }
    }

    @Test
    void corruptExistingFilesAreNeverOverwrittenAndPlayerCapacityIsBounded() throws Exception {
        UUID player = UUID.randomUUID();
        Path file = folder.resolve(player + ".json");
        Files.writeString(file, "broken-json");
        List<String> errors = new ArrayList<>();
        try (var memory = new SpatialMemory(folder, 1, errors::add)) {
            memory.remember(player, landmark(UUID.randomUUID(), "新地点"));
            assertTrue(memory.drain(5000));
            assertFalse(memory.ready(player));
            assertEquals("broken-json", Files.readString(file));
            assertFalse(memory.remember(UUID.randomUUID(), landmark(UUID.randomUUID(), "overflow")));
            assertFalse(errors.isEmpty());
        }
    }

    @Test
    void landmarkCountIsBoundedAndNamesReplaceOnlyWithinTheSameWorld() throws Exception {
        UUID player = UUID.randomUUID(), world = UUID.randomUUID();
        try (var memory = new SpatialMemory(folder, 4, s -> fail(s))) {
            for (int i = 0; i < 35; i++) {
                memory.remember(player, landmark(world, "p" + i));
                assertTrue(memory.drain(5000));
            }
            assertEquals(32, memory.view(player).landmarks().size());
            memory.remember(player, landmark(world, "p34"));
            assertTrue(memory.drain(5000));
            assertEquals(32, memory.view(player).landmarks().size());
        }
    }

    @Test
    void notesPersistAcrossReloadsAndLegacyFilesWithoutNotesStillLoad() throws Exception {
        UUID player = UUID.randomUUID(), legacy = UUID.randomUUID();
        Files.writeString(
                folder.resolve(legacy + ".json"),
                "{\"version\":1,\"data\":{\"landmarks\":[],\"mode\":\"assist\",\"goal\":\"\",\"quantity\":1}}");
        try (var memory = new SpatialMemory(folder, 4, s -> fail(s))) {
            memory.view(player);
            memory.view(legacy);
            assertTrue(memory.drain(5000));
            assertTrue(memory.view(legacy).notes().isEmpty());
            assertTrue(memory.addNote(player, new SpatialMemory.Note("喜欢中式建筑", "fact", 1)));
            assertTrue(memory.addNote(player, new SpatialMemory.Note("明天挖石英", "todo", 2)));
            memory.remember(player, landmark(UUID.randomUUID(), "家"));
            assertTrue(memory.drain(5000));
            assertTrue(memory.context(player, UUID.randomUUID(), 0).contains("[fact] 喜欢中式建筑"));
        }
        try (var reloaded = new SpatialMemory(folder, 4, s -> fail(s))) {
            reloaded.view(player);
            assertTrue(reloaded.drain(5000));
            assertEquals(2, reloaded.view(player).notes().size());
            assertEquals(1, reloaded.view(player).landmarks().size(), "remembering a place keeps the notes");
            reloaded.removeNotes(player, n -> n.text().contains("石英"));
            assertTrue(reloaded.drain(5000));
            assertEquals(
                    List.of("喜欢中式建筑"),
                    reloaded.view(player).notes().stream()
                            .map(SpatialMemory.Note::text)
                            .toList());
        }
    }
}
