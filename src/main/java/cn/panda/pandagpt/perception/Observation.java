package cn.panda.pandagpt.perception;

import cn.panda.pandagpt.vision.*;
import java.util.*;

/** 一次已完成的观察：表面区域、局部空间报告、实体与方块状态快照。不可变，可跨线程传递。 */
public record Observation(
        UUID captureId,
        UUID world,
        long time,
        Camera camera,
        int range,
        SceneObjects.Analysis surfaces,
        SpatialSurvey.Report spatial,
        List<EntityObservation> entities,
        Map<SceneObjects.Pos, String> observedBlocks,
        ScenePixels samples) {
    public Observation {
        entities = List.copyOf(entities);
        observedBlocks = Map.copyOf(observedBlocks);
    }

    public Observation(
            UUID captureId,
            UUID world,
            long time,
            Camera camera,
            int range,
            SceneObjects.Analysis surfaces,
            SpatialSurvey.Report spatial,
            List<EntityObservation> entities,
            Map<SceneObjects.Pos, String> observedBlocks) {
        this(captureId, world, time, camera, range, surfaces, spatial, entities, observedBlocks, null);
    }

    public static Observation create(
            UUID id,
            UUID world,
            long time,
            Camera camera,
            int range,
            List<RaySample> pixels,
            SpatialSurvey.Report spatial,
            List<EntityObservation> entities) {
        Map<SceneObjects.Pos, String> blocks = new LinkedHashMap<>();
        var surfaces = SceneObjects.analyze(camera, pixels);
        // 先保留编号锚点和中央采样；远景地形过多时仍能核对这些主要目标。
        for (var surface : surfaces.objects()) blocks.put(surface.blocks().getFirst(), surface.state());
        var center = pixels.get(camera.height() / 2 * camera.width() + camera.width() / 2);
        if (center.kind() == RaySample.Kind.HIT) blocks.putIfAbsent(SceneObjects.Pos.of(center), center.blockData());
        var samples = new ScenePixels(pixels, blocks);
        return new Observation(
                id,
                world,
                time,
                camera,
                range,
                surfaces,
                spatial,
                EntityObservation.project(entities, camera, range, pixels),
                blocks,
                samples);
    }

    public String context() {
        StringBuilder out =
                new StringBuilder("capture=" + captureId + ", world_uuid=" + world + ", sampled_at_ms=" + time + "\n");
        out.append(surfaces.context()).append('\n').append(spatial.context()).append('\n');
        out.append(
                "Sample-visible entities only (bounding boxes, x/y 0-1 from top left; empty does not prove absence):\n");
        int number = 0;
        for (EntityObservation e : entities) {
            number++;
            if (!e.visibility().equals("VISIBLE_SAMPLES")) continue;
            out.append("E")
                    .append(number)
                    .append(" ")
                    .append(e.type())
                    .append(e.item().isEmpty() ? "" : " item=" + e.item())
                    .append(" x=")
                    .append(Math.round((e.left() + e.right() + 1) * 50.0 / camera.width()) / 100.0)
                    .append(" y=")
                    .append(Math.round((e.top() + e.bottom() + 1) * 50.0 / camera.height()) / 100.0)
                    .append(" targeting_player=")
                    .append(e.targetingPlayer())
                    .append(" distance=")
                    .append(Math.round(e.center().distance(camera.origin()) * 10) / 10.0)
                    .append('\n');
        }
        return out.toString();
    }
}
