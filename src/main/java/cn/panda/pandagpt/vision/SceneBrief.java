package cn.panda.pandagpt.vision;

import cn.panda.pandagpt.perception.EntityObservation;
import cn.panda.pandagpt.perception.Observation;
import java.util.*;

/** Present high-value evidence first so dense scenes cannot truncate all hazards and visible entities. */
final class SceneBrief {
    private SceneBrief() {}

    static List<RaySample> sights(SceneRenderer.Frame frame) {
        int w = frame.camera().width(), offset = frame.camera().height() / 2 * w;
        return List.of(
                frame.pixels().get(offset + w / 6),
                frame.pixels().get(offset + w / 2),
                frame.pixels().get(offset + 5 * w / 6));
    }

    static String describe(SceneRenderer.Frame frame, Observation o, VisionRequest request, List<RaySample> sights) {
        Camera c = frame.camera();
        int unknown = 0, miss = 0;
        Map<String, Integer> counts = new HashMap<>();
        for (RaySample ray : frame.pixels())
            switch (ray.kind()) {
                case HIT -> counts.merge(ray.material(), 1, Integer::sum);
                case UNSENT_OR_UNLOADED -> unknown++;
                case NO_HIT_WITHIN_RANGE -> miss++;
            }
        StringBuilder out = new StringBuilder("Server raycast capture=")
                .append(frame.captureId())
                .append(" lens=")
                .append(request.lens())
                .append(" samples=")
                .append(c.width())
                .append("x")
                .append(c.height())
                .append(" fov_y=")
                .append(round(c.verticalFov()))
                .append(" range=")
                .append(frame.range())
                .append(" unavailable=")
                .append(unknown)
                .append(" no_hit=")
                .append(miss)
                .append(" sampled_at_ms=")
                .append(frame.completedAt())
                .append("\nMid-row L / center / R, approximate rays: ");
        for (int i = 0; i < sights.size(); i++) {
            if (i > 0) out.append(" / ");
            RaySample ray = sights.get(i);
            if (ray.kind() != RaySample.Kind.HIT) out.append(ray.kind());
            else
                out.append(ray.material())
                        .append(" ")
                        .append(round(ray.distance()))
                        .append(" blocks");
        }
        out.append("\nVisible surface samples: ")
                .append(counts.entrySet().stream()
                        .sorted(Map.Entry.<String, Integer>comparingByValue()
                                .reversed()
                                .thenComparing(Map.Entry.comparingByKey()))
                        .limit(8)
                        .toList())
                .append(". No hit ≠ sky. Unknown ≠ empty.\n");
        if (o == null)
            return out.append("Region, entity and collision analysis unavailable.")
                    .toString();
        out.append("Local collision probes ahead/lateral (no path guarantee):");
        for (var route : o.spatial().routes()) {
            out.append(" ")
                    .append(route.ahead())
                    .append("/")
                    .append(route.lateral())
                    .append("=")
                    .append(route.result());
            if (route.result().equals("HAZARD") || route.result().equals("DROP"))
                out.append("(").append(route.detail()).append(")");
        }
        out.append("\nVisible sampled boxes only, not exhaustive. x,y in thousandths from top left. d in blocks.\n");
        int id = 0;
        for (EntityObservation entity : o.entities()) {
            id++;
            if (!"VISIBLE_SAMPLES".equals(entity.visibility())) continue;
            out.append("E")
                    .append(id)
                    .append(" ")
                    .append(entity.type())
                    .append(" ")
                    .append(entity.item())
                    .append(" x=")
                    .append((entity.left() + entity.right() + 1) * 500 / c.width())
                    .append(" y=")
                    .append((entity.top() + entity.bottom() + 1) * 500 / c.height())
                    .append(" d=")
                    .append(round(entity.center().distance(c.origin())))
                    .append(entity.targetingPlayer() ? " TARGETING_PLAYER" : "")
                    .append("\n");
        }
        out.append("Surface anchors (# only valid for this capture; d=nearest sampled point).\n");
        for (var s : o.surfaces().objects()) {
            if (out.length() > 3300) {
                out.append("More regions omitted.\n");
                break;
            }
            out.append("#")
                    .append(s.id())
                    .append(" ")
                    .append(s.material())
                    .append(" x=")
                    .append(Math.round(s.screenX() * 1000))
                    .append(" y=")
                    .append(Math.round(s.screenY() * 1000))
                    .append(" d=")
                    .append(round(s.distance()))
                    .append(" px=")
                    .append(s.pixels())
                    .append("\n");
        }
        return out.append("Enclosure=")
                .append(o.spatial().enclosure().status())
                .append(" opening candidates (not proof): ")
                .append(o.surfaces().openingCandidates())
                .toString();
    }

    private static double round(double n) {
        return Math.round(n * 10) / 10.0;
    }
}
