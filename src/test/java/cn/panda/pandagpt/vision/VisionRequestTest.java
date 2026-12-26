package cn.panda.pandagpt.vision;

import static org.junit.jupiter.api.Assertions.*;

import cn.panda.pandagpt.TestSupport;
import java.util.*;
import org.junit.jupiter.api.Test;

class VisionRequestTest {
    private final Camera.Vec3 eye = new Camera.Vec3(20, 70, 12);

    @Test
    void zoomResamplesANarrowerConeAndEnforcesTheCorrespondingAngularTolerance() {
        var s = VisionSettings.load(TestSupport.config());
        var normal = VisionRequest.standard().camera(s, eye, 45, 0, false);
        var zoom =
                new VisionRequest(VisionRequest.Lens.ZOOM, SceneRenderer.View.CLEAN, true).camera(s, eye, 45, 0, false);
        assertEquals(normal.width(), zoom.width());
        assertEquals(normal.forward(), zoom.forward());
        assertEquals(
                3,
                Math.tan(Math.toRadians(normal.verticalFov() / 2)) / Math.tan(Math.toRadians(zoom.verticalFov() / 2)),
                1e-6);
        assertTrue(normal.matches(eye, 47, 0, s));
        assertFalse(zoom.matches(eye, 47, 0, s));
        var point = eye.add(normal.ray(96, 45).scale(10));
        assertEquals(3, (zoom.project(point)[0] - 80) / (normal.project(point)[0] - 80), 1e-6);
    }

    @Test
    void cameraCapsAndLocalSamplingRespectBudgetAndTopLeftCoordinates() {
        var c = TestSupport.config();
        var s = VisionSettings.load(c);
        var pressure = VisionRequest.standard().camera(s, eye, 0, 0, true);
        assertTrue(pressure.width() * pressure.height() <= 1024);
        c.set("panda.vision.width", 320);
        c.set("panda.vision.height", 180);
        var adjusted = VisionRequest.standard().camera(VisionSettings.load(c), eye, 0, 0, false);
        assertTrue(adjusted.width() * adjusted.height() <= s.raysPerTick() * (s.timeoutTicks() - 5));
        var quick = VisionRequest.scan().camera(s, eye, 0, 0, false);
        assertEquals(64, quick.width());
        assertEquals(36, quick.height());
        var grid = new ArrayList<>(Collections.nCopies(64 * 36, RaySample.empty(RaySample.Kind.NO_HIT_WITHIN_RANGE)));
        grid.set(18 * 64 + 32, RaySample.empty(RaySample.Kind.UNSENT_OR_UNLOADED));
        var scan = VisionController.Scan.sample(quick, grid, null);
        assertEquals(RaySample.Kind.UNSENT_OR_UNLOADED, scan.points().get(37).kind());
        assertEquals(
                RaySample.Kind.NO_HIT_WITHIN_RANGE, scan.points().getFirst().kind());
    }

    @Test
    void invalidLensAndLayerSettingsAreRejected() {
        for (var key : List.of("transparent_layers", "zoom", "quick_cooldown_seconds")) {
            var c = TestSupport.config();
            c.set("panda.vision." + key, -1);
            assertThrows(IllegalArgumentException.class, () -> VisionSettings.load(c));
        }
    }
}
