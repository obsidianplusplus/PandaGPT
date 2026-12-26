package cn.panda.pandagpt.vision;

import java.util.Objects;

/** Lens determines which rays are sampled. View only determines which image is sent. */
public record VisionRequest(Lens lens, SceneRenderer.View view, boolean image) {
    public enum Lens {
        NORMAL,
        QUICK,
        ZOOM
    }

    public VisionRequest {
        Objects.requireNonNull(lens);
        Objects.requireNonNull(view);
    }

    public static VisionRequest scan() {
        return new VisionRequest(Lens.QUICK, SceneRenderer.View.ANNOTATED, false);
    }

    public static VisionRequest standard() {
        return new VisionRequest(Lens.NORMAL, SceneRenderer.View.ANNOTATED, true);
    }

    /** Keep the configured aspect ratio. Reserve some ticks for local survey, rendering and callback. */
    Camera camera(VisionSettings settings, Camera.Vec3 origin, double yaw, double pitch, boolean pressure) {
        int w = settings.width(), h = settings.height();
        double fov = settings.verticalFov();
        if (lens == Lens.ZOOM) fov = Math.toDegrees(2 * Math.atan(Math.tan(Math.toRadians(fov) / 2) / settings.zoom()));
        int cap = settings.raysPerTick() * (settings.timeoutTicks() - 5);
        if (lens == Lens.QUICK || pressure) cap = Math.min(cap, pressure ? 1024 : 2304);
        double scale = Math.min(1.0, Math.sqrt((double) cap / (w * h)));
        return new Camera(
                origin,
                yaw,
                pitch,
                Math.max(1, (int) Math.floor(w * scale)),
                Math.max(1, (int) Math.floor(h * scale)),
                fov);
    }

    long cooldown(VisionSettings settings) {
        return lens == Lens.QUICK ? settings.quickCooldownMillis() : settings.cooldownMillis();
    }
}
