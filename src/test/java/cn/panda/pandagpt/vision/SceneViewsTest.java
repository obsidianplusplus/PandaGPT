package cn.panda.pandagpt.vision;

import static cn.panda.pandagpt.vision.SceneRenderer.View.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import cn.panda.pandagpt.perception.EntityObservation;
import cn.panda.pandagpt.perception.Observation;
import cn.panda.pandagpt.perception.SceneObjects;
import cn.panda.pandagpt.perception.SpatialSurvey;
import cn.panda.pandagpt.vision.texture.BlockTextures;
import cn.panda.pandagpt.vision.texture.ResourcePack;
import com.google.gson.JsonParser;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.nio.file.Path;
import java.util.*;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

class SceneViewsTest {
    private static final RaySample MISS = RaySample.empty(RaySample.Kind.NO_HIT_WITHIN_RANGE);
    private static final RaySample UNKNOWN = RaySample.empty(RaySample.Kind.UNSENT_OR_UNLOADED);

    private static RaySample hit(String name, int rgb, int distance) {
        return new RaySample(
                RaySample.Kind.HIT,
                distance,
                name,
                "minecraft:" + name.toLowerCase(Locale.ROOT),
                "UP",
                rgb,
                15,
                new Camera.Vec3(.5, 1, distance + .5),
                0,
                0,
                distance);
    }

    private static SceneRenderer.Frame frame(int width, List<RaySample> pixels) {
        Camera c = new Camera(new Camera.Vec3(.5, 2, 0), 0, 0, width, pixels.size() / width, 70);
        return new SceneRenderer.Frame(UUID.randomUUID(), UUID.randomUUID(), "scene", c, 64, 0, 1, pixels);
    }

    private static EntityObservation entity(String type, String state, int x, boolean targeting) {
        return new EntityObservation(
                UUID.randomUUID(),
                type,
                "",
                new Camera.Vec3(1, 0, 3),
                new SpatialSurvey.Box(0, 0, 2, 2, 2, 4),
                targeting,
                state,
                x,
                0,
                x + 8,
                16,
                2,
                1);
    }

    private static Observation observation(SceneRenderer.Frame frame, EntityObservation... entities) {
        return new Observation(
                frame.captureId(),
                UUID.randomUUID(),
                1,
                frame.camera(),
                frame.range(),
                SceneObjects.analyze(frame.camera(), frame.pixels()),
                new SpatialSurvey.Report(List.of(), "test"),
                List.of(entities),
                Map.of());
    }

    private static BufferedImage read(byte[] data) throws Exception {
        return ImageIO.read(new ByteArrayInputStream(data));
    }

    private static int rgb(BufferedImage image, int x) {
        return image.getRGB(x, 0) & 0xffffff;
    }

    @Test
    void cleanImageIsPristineAndSpatialLensIsAlignedAndRangeIndependent() throws Exception {
        var f = frame(
                8,
                List.of(
                        hit("A", 0x222222, 2),
                        MISS,
                        hit("B", 0x333333, 8),
                        UNKNOWN,
                        hit("C", 0x444444, 16),
                        MISS,
                        hit("D", 0x555555, 32),
                        hit("E", 0x666666, 60)));
        var result = SceneRenderer.render(f);
        var spatial = read(result.spatialPng());
        assertEquals(0xffde77, rgb(spatial, 0));
        assertEquals(0x70dfb8, rgb(spatial, 2));
        assertEquals(0x238994, rgb(spatial, 4));
        assertEquals(0x54418a, rgb(spatial, 6));
        assertNotEquals(rgb(spatial, 1), rgb(spatial, 3));
        assertEquals(rgb(read(result.cleanPng()), 1), rgb(spatial, 1));
        assertEquals(rgb(read(result.cleanPng()), 3), rgb(spatial, 3));
        assertArrayEquals(result.cleanPng(), result.colorPng());
        assertTrue(result.legend(SPATIAL).contains("mint at 8"));
        assertTrue(result.legend(CLEAN).contains("no labels"));
        assertEquals(result.summary(ANNOTATED), result.summary());
        var longer = new SceneRenderer.Frame(f.player(), f.captureId(), f.world(), f.camera(), 128, 0, 1, f.pixels());
        assertArrayEquals(result.spatialPng(), SceneRenderer.render(longer).spatialPng());
    }

    @Test
    void nonArchivalRenderingOnlyEncodesSelectedViewAndAvoidsTextureWorkForSpatial() throws Exception {
        var f = frame(80, Collections.nCopies(80 * 48, hit("STONE", 0x777777, 9)));
        var obs = observation(f, entity("COW", "VISIBLE_SAMPLES", 12, false));
        var full = SceneRenderer.render(f, null, obs);
        assertArrayEquals(SceneRenderer.render(f).colorPng(), full.cleanPng());
        assertFalse(Arrays.equals(full.cleanPng(), full.colorPng()));
        var textures = mock(BlockTextures.class);
        for (var view : SceneRenderer.View.values()) {
            var fast = SceneRenderer.render(f, view == SPATIAL ? textures : null, obs, view);
            assertEquals(full.image(view), fast.image(view));
            assertEquals(full.legend(view), fast.legend(view));
            assertTrue(fast.metadata().isEmpty());
            assertNull(fast.depthPng());
            assertNull(fast.labelsPng());
            assertEquals(view == CLEAN, fast.cleanPng() != null);
            assertEquals(view == SPATIAL, fast.spatialPng() != null);
            assertEquals(view == ANNOTATED, fast.colorPng() != null);
            assertThrows(IllegalStateException.class, () -> fast.image(view == SPATIAL ? CLEAN : SPATIAL));
        }
        verifyNoInteractions(textures);
        assertThrows(IllegalArgumentException.class, () -> SceneRenderer.render(frame(80, f.pixels()), null, obs));
    }

    @Test
    void denseLabelsFitScreenAvoidCenterAndUseRealPixelsEvenOnHollowShapes() throws Exception {
        int w = 160, h = 90;
        var pixels = new ArrayList<>(Collections.nCopies(w * h, MISS));
        for (int y = 10; y <= 80; y++)
            for (int x = 20; x <= 140; x++) {
                if (x == 20 || y == 10 || x == 140 || y == 80) pixels.set(y * w + x, hit("BRICKS", 0x783633, 16));
            }
        pixels.set(h / 2 * w + w / 2, hit("FURNACE", 0x666666, 6));
        for (int x = 0; x < w; x += 4) pixels.set(3 * w + x, hit("CHEST", 0x876446, 4));
        var f = frame(w, pixels);
        var hidden = entity("HIDDEN_MOB", "OCCLUDED_SAMPLES", 0, true);
        var visible = entity("ZOMBIE", "VISIBLE_SAMPLES", w - 9, true);
        var obs = observation(f, hidden, visible);
        var rendered = SceneRenderer.render(f, null, obs);
        var data = JsonParser.parseString(rendered.metadata()).getAsJsonObject();
        assertTrue(data.getAsJsonArray("entities").get(0).isJsonNull());
        assertFalse(rendered.metadata().contains(hidden.type()));
        assertFalse(rendered.metadata().contains(hidden.uuid().toString()));
        var badges = new SceneOverlay(obs).badges();
        assertEquals("E2", badges.getFirst().text());
        assertEquals(badges.size(), data.getAsJsonArray("badges").size());
        assertTrue(badges.size() >= 3 && badges.size() <= 8);
        List<Rectangle> boxes = new ArrayList<>();
        var ids = obs.surfaces().objectPixels();
        assertTrue(badges.stream().anyMatch(b -> b.text().equals("#" + ids[h / 2 * w + w / 2])));
        for (var b : badges) {
            Rectangle r = new Rectangle(b.left(), b.top(), b.width(), b.height());
            assertTrue(new Rectangle(w, h).contains(r));
            assertFalse(boxes.stream().anyMatch(box -> box.intersects(r)));
            boxes.add(r);
            if (b.text().startsWith("#")) {
                assertEquals("#" + ids[b.anchorY() * w + b.anchorX()], b.text());
            }
        }
        var clean = read(rendered.cleanPng());
        var annotated = read(rendered.colorPng());
        for (int y = h / 2 - 3; y <= h / 2 + 3; y++)
            for (int x = w / 2 - 3; x <= w / 2 + 3; x++) assertEquals(clean.getRGB(x, y), annotated.getRGB(x, y));
        var ring = frame(
                w,
                pixels.stream()
                        .map(p -> p.material().equals("BRICKS") ? p : MISS)
                        .toList());
        var badge = new SceneOverlay(observation(ring)).badges().getFirst();
        assertEquals(
                "BRICKS",
                ring.pixels().get(badge.anchorY() * w + badge.anchorX()).material());
    }

    @Test
    void opticallyBlendedGlassKeepsNearestSurfaceSemanticsAndOcclusion() throws Exception {
        var back = hit("GOLD_BLOCK", 0x00ff00, 7);
        var glass = hit("GLASS", 0xff0000, 2).withBehind(back);
        var opaque = hit("GLASS_PANE", 0xff0000, 2).withBehind(back);
        var blocked = hit("TINTED_GLASS", 0xff0000, 2).withBehind(back);
        var incomplete = hit("WATER", 0xff0000, 2).withBehind(UNKNOWN);
        var missing = hit("STONE", 0x324456, 1);
        var textures = mock(BlockTextures.class);
        when(textures.sample(glass)).thenReturn(new BlockTextures.Pixel(0x80ff0000, true));
        when(textures.sample(back)).thenReturn(new BlockTextures.Pixel(0xff00ff00, true));
        when(textures.sample(opaque)).thenReturn(new BlockTextures.Pixel(0xffff0000, true));
        when(textures.sample(blocked)).thenReturn(new BlockTextures.Pixel(0x00000000, true));
        when(textures.sample(incomplete)).thenReturn(new BlockTextures.Pixel(0x00000000, true));
        when(textures.sample(missing)).thenReturn(new BlockTextures.Pixel(0, false));
        var f = frame(5, List.of(glass, opaque, blocked, incomplete, missing));
        var rendered = SceneRenderer.render(f, textures);
        var color = read(rendered.cleanPng());
        assertEquals(0x807f00, rgb(color, 0));
        assertEquals(0xff0000, rgb(color, 1));
        assertEquals(0x777777, rgb(color, 2));
        assertEquals(0x777777, rgb(color, 3));
        assertEquals(0x324456, rgb(color, 4));
        verify(textures, times(1)).sample(back);
        var data = JsonParser.parseString(rendered.metadata()).getAsJsonObject();
        assertEquals(2, data.getAsJsonArray("distance_blocks").get(0).getAsInt());
        assertEquals(1, data.get("composited_pixels").getAsInt());
        assertEquals(0, data.get("estimated_alpha_pixels").getAsInt());
        assertEquals(1, data.get("missing_texture_pixels").getAsInt());
        assertFalse(rendered.metadata().contains("GOLD_BLOCK"));
        assertFalse(rendered.summary().contains("GOLD_BLOCK"));
    }

    @Test
    void spatialSeamsAndDepthBreaksDoNotAlterTheRawImages() throws Exception {
        var near = hit("STONE", 0x898989, 2);
        var far = hit("STONE", 0x898989, 8);
        var seam = hit("ANDESITE", 0x898989, 8);
        var result = SceneRenderer.render(frame(5, List.of(near, far, far, seam, seam)));
        var depth = read(result.depthPng());
        var spatial = read(result.spatialPng());
        var clean = read(result.cleanPng());
        assertEquals(rgb(depth, 1), rgb(depth, 3));
        assertEquals(rgb(clean, 0), rgb(clean, 3));
        assertTrue(rgb(spatial, 1) < rgb(spatial, 3));
        assertTrue(rgb(spatial, 3) < rgb(spatial, 2));
        assertEquals(rgb(spatial, 2), rgb(spatial, 4));
    }

    @Test
    void vanillaGlassRevealsTheSampledBackgroundOnlyOnClearTexels() throws Exception {
        String path = System.getProperty("pandagpt.test.assets");
        Assumptions.assumeTrue(path != null, "Supply -Dpandagpt.test.assets=<official pack>");
        var stone = hit("STONE", 0x777777, 5);
        List<RaySample> pixels = new ArrayList<>();
        for (int z = 0; z < 16; z++)
            for (int x = 0; x < 16; x++) {
                var point = new Camera.Vec3((x + .5) / 16, 1, 2 + (z + .5) / 16);
                pixels.add(new RaySample(RaySample.Kind.HIT, 2, "GLASS", "minecraft:glass", "UP", 0, 15, point, 0, 0, 2)
                        .withBehind(stone));
            }
        try (var textures = new BlockTextures(new ResourcePack(List.of(Path.of(path)), 8))) {
            var result = SceneRenderer.render(frame(16, pixels), textures);
            var color = read(result.cleanPng());
            int clear = 0;
            int back = textures.sample(stone).argb();
            for (int i = 0; i < pixels.size(); i++) {
                var texel = textures.sample(pixels.get(i));
                assertTrue(texel.resolved());
                int argb = texel.argb();
                boolean transparent = argb >>> 24 == 0;
                if (transparent) clear++;
                assertEquals(transparent ? back : argb, color.getRGB(i % 16, i / 16));
            }
            assertTrue(clear > 0 && clear < 256);
            var metadata = JsonParser.parseString(result.metadata()).getAsJsonObject();
            assertEquals(clear, metadata.get("composited_pixels").getAsInt());
            assertEquals(0, metadata.get("estimated_alpha_pixels").getAsInt());
        }
    }

    @Test
    void vanillaStainedGlassPanesAndWaterReadSpriteAlpha() throws Exception {
        String path = System.getProperty("pandagpt.test.assets");
        Assumptions.assumeTrue(path != null, "Supply -Dpandagpt.test.assets=<official pack>");
        List<RaySample> layers = new ArrayList<>();
        var floor = hit("STONE", 0, 5);
        String properties = "[north=true,south=true,east=false,west=false,waterlogged=false]";
        for (String material : List.of("GLASS_PANE", "RED_STAINED_GLASS_PANE")) {
            layers.add(new RaySample(
                            RaySample.Kind.HIT,
                            2,
                            material,
                            "minecraft:" + material.toLowerCase(Locale.ROOT) + properties,
                            "WEST",
                            0,
                            15,
                            new Camera.Vec3(7.0 / 16, .5, 2.25),
                            0,
                            0,
                            2)
                    .withBehind(floor));
        }
        layers.add(hit("RED_STAINED_GLASS", 0, 2).withBehind(floor));
        layers.add(hit("WATER", 0, 2).withBehind(floor));
        try (var textures = new BlockTextures(new ResourcePack(List.of(Path.of(path)), 8))) {
            for (var layer : layers) {
                var texel = textures.sample(layer);
                assertTrue(texel.resolved(), layer.material());
                int alpha = texel.argb() >>> 24;
                assertTrue(alpha < 255, layer.material());
                if (!layer.material().equals("GLASS_PANE")) assertTrue(alpha > 0, layer.material());
            }
            var result = SceneRenderer.render(frame(4, layers), textures);
            var data = JsonParser.parseString(result.metadata()).getAsJsonObject();
            assertEquals(4, data.get("composited_pixels").getAsInt());
            assertEquals(0, data.get("estimated_alpha_pixels").getAsInt());
            assertEquals(0, data.get("missing_texture_pixels").getAsInt());
        }
    }

    @Test
    void badTextureOnlyFailsOncePerStateAndCancellationStillPropagates() throws Exception {
        var bad = hit("BAD", 0x123456, 1);
        var f = frame(16, Collections.nCopies(256, bad));
        var textures = mock(BlockTextures.class);
        when(textures.sample(bad))
                .thenThrow(new java.io.IOException("private pack path"))
                .thenThrow(new java.io.InterruptedIOException());
        var rendered = SceneRenderer.render(f, textures);
        verify(textures, times(1)).sample(bad);
        assertEquals(0x123456, rgb(read(rendered.cleanPng()), 0));
        assertFalse(rendered.summary().contains("private"));
        assertThrows(java.io.InterruptedIOException.class, () -> SceneRenderer.render(f, textures));
    }

    @Test
    void estimatedTransparencyUsesOnlyOrderedAllowedLayers() throws Exception {
        var near = hit("GLASS", 0xff0000, 1);
        var middle = hit("WATER", 0x00ff00, 3);
        var far = hit("STONE", 0x0000ff, 6);
        var f = frame(3, List.of(near.withBehind(middle.withBehind(far)), far.withBehind(near), near));
        var rendered = SceneRenderer.render(f);
        var data = JsonParser.parseString(rendered.metadata()).getAsJsonObject();
        assertEquals(1, data.get("estimated_alpha_pixels").getAsInt());
        var color = read(rendered.cleanPng());
        assertEquals(0x418637, rgb(color, 0));
        assertEquals(0x0000ff, rgb(color, 1));
        assertEquals(0xff0000, rgb(color, 2));
        assertEquals(0xffde77, rgb(read(rendered.spatialPng()), 0));
    }
}
