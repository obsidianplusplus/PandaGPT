package cn.panda.pandagpt.perception;

import cn.panda.pandagpt.vision.Camera.Vec3;
import cn.panda.pandagpt.vision.RaySample;
import java.util.*;

/** 已校验的采样快照。查询只用复制后的方块、实体和相机数据，不触发新区块或世界读取。 */
public final class SceneView {
    private final Observation scene;
    private final long age;
    private final SceneHistory.Comparison comparison;

    SceneView(Observation scene, long age, SceneHistory.Comparison comparison) {
        this.scene = scene;
        this.age = age;
        this.comparison = comparison;
    }

    Observation observation() {
        return scene;
    }

    public String header() {
        return "capture=" + scene.captureId() + " age_ms=" + age + " samples="
                + scene.camera().width() + "x" + scene.camera().height() + " source=sampled_view_not_live\n";
    }

    private record Target(
            String id, String kind, String name, String details, double x, double y, double distance, Vec3 center) {
        String line() {
            return id + " " + name + " x=" + Math.round(x * 1000) + " y=" + Math.round(y * 1000) + " distance="
                    + round(distance) + " anchor_xyz=" + xyz(center) + " " + details;
        }
    }

    private List<Target> targets() {
        List<Target> result = new ArrayList<>();
        for (var s : scene.surfaces().objects()) {
            var p = s.blocks().getFirst();
            if (!s.state().equals(scene.observedBlocks().get(p))) continue;
            result.add(new Target(
                    "#" + s.id(),
                    "block",
                    s.material(),
                    "pixels=" + s.pixels() + " anchor_state=" + s.state(),
                    s.screenX(),
                    s.screenY(),
                    s.distance(),
                    new Vec3(p.x() + .5, p.y() + .5, p.z() + .5)));
        }
        for (int i = 0; i < scene.entities().size(); i++) {
            EntityObservation e = scene.entities().get(i);
            if (!e.visibility().equals("VISIBLE_SAMPLES")) continue;
            result.add(new Target(
                    "E" + (i + 1),
                    "entity",
                    e.type(),
                    "targeting_player=" + e.targetingPlayer() + (e.item().isEmpty() ? "" : " item=" + e.item()),
                    (e.left() + e.right() + 1) * .5 / scene.camera().width(),
                    (e.top() + e.bottom() + 1) * .5 / scene.camera().height(),
                    e.center().distance(scene.camera().origin()),
                    e.center()));
        }
        return result;
    }

    public String search(String side, String height, String kind, String match, int maxDistance) {
        if (maxDistance < 1 || maxDistance > 128)
            throw new IllegalArgumentException("max_distance must be 1-128 blocks.");
        String filter = ItemNames.normalize(match);
        if (!match.isBlank() && (filter.isBlank() || filter.length() > 80))
            throw new IllegalArgumentException("Use a short material, entity type or capture-local ID.");
        List<Target> matches = targets().stream()
                .filter(t -> kind.isEmpty() || kind.equals("any") || kind.equals(t.kind))
                .filter(t -> inBand(side, t.x, "left", "center", "right"))
                .filter(t -> inBand(height, t.y, "top", "middle", "bottom"))
                .filter(t -> t.distance <= maxDistance)
                .filter(t -> t.id.equals(filter) || t.name.contains(filter))
                .sorted(Comparator.comparingDouble(Target::distance))
                .toList();
        StringBuilder out = new StringBuilder("matches=" + matches.size()
                + " (up to 10 nearest; x/y 0-1000 from top left; # region centroid + nearest hit distance, anchor = first sampled block center; E bounding box center). "
                + "Sampled regions may split or merge. No match does not prove absence.");
        for (int i = 0; i < Math.min(matches.size(), 10); i++)
            out.append('\n').append(matches.get(i).line());
        return out.toString();
    }

    private static boolean inBand(String key, double v, String low, String middle, String high) {
        return key.isEmpty() || key.equals("any") || key.equals(v < 1.0 / 3 ? low : v < 2.0 / 3 ? middle : high);
    }

    public String pixel(int x, int y) {
        if (x < 0 || x > 1000 || y < 0 || y > 1000)
            throw new IllegalArgumentException("Supply x and y, each 0-1000 from the top left.");
        if (scene.samples() == null) throw new IllegalArgumentException("No sample index. Use look again.");
        var camera = scene.camera();
        int px = Math.min(camera.width() - 1, x * camera.width() / 1000);
        int py = Math.min(camera.height() - 1, y * camera.height() / 1000);
        int index = py * camera.width() + px;
        var pixel = scene.samples().at(index);
        String prefix = "sample_xy=" + px + "," + py + " (zero-based, original ray grid, not exact crosshair) ";
        if (pixel.kind() == RaySample.Kind.UNSENT_OR_UNLOADED)
            return prefix + "unknown: unsent or unloaded sample. No inference.";
        // A visible box elsewhere on the screen is insufficient. This ray must also cross it before the block.
        double nearest = Math.min(scene.range(), pixel.distance() - .03);
        var direction = camera.ray(px, py);
        String entity = "";
        for (int i = 0; i < scene.entities().size(); i++) {
            var e = scene.entities().get(i);
            if (!e.visibility().equals("VISIBLE_SAMPLES")) continue;
            double entry = EntityObservation.intersect(e.box(), camera.origin(), direction);
            if (entry < nearest) {
                nearest = entry;
                entity = " nearest_entity_box=E" + (i + 1) + " " + e.type() + " entry_distance=" + round(entry);
            }
        }
        if (pixel.kind() == RaySample.Kind.NO_HIT_WITHIN_RANGE)
            return prefix + "no block hit within range (not proof of sky)." + entity;
        if (pixel.block() == null)
            return prefix + "block hit but exact state unavailable (sample index limit or conflict)." + entity;
        int region = scene.surfaces().regionAt(index);
        return prefix + "block=" + pixel.block() + " state="
                + scene.observedBlocks().get(pixel.block())
                + " ray_distance=" + round(pixel.distance()) + (region == 0 ? " unnumbered" : " region=#" + region)
                + entity;
    }

    public String measure(String from, String to) {
        List<Target> targets = targets();
        Target a = resolve(targets, from), b = resolve(targets, to);
        if (a == b) throw new IllegalArgumentException("Choose two different visible IDs.");
        var d = b.center.add(a.center.scale(-1));
        String horizontal = b.x > a.x ? "right" : b.x < a.x ? "left" : "aligned_x";
        String vertical = b.y > a.y ? "below" : b.y < a.y ? "above" : "aligned_y";
        return "from=" + a.id + " " + a.name + " " + xyz(a.center) + " to=" + b.id + " " + b.name + " " + xyz(b.center)
                + " delta_xyz=" + xyz(d) + " distance_3d=" + round(d.length()) + " horizontal="
                + round(Math.hypot(d.x(), d.z())) + " to_on_screen=" + horizontal + "," + vertical
                + ". Blocks between anchors (# first sampled block centers, E entity box centers); screen compares region/box centroids. Not a gap, route or reach check.";
    }

    private static Target resolve(List<Target> targets, String id) {
        return targets.stream()
                .filter(t -> t.id.equalsIgnoreCase(id))
                .findFirst()
                .orElseThrow(() ->
                        new IllegalArgumentException("Use visible #n or En IDs from this capture. Try search_scene."));
    }

    public String compare(String previousId) {
        if (comparison == null)
            throw new IllegalArgumentException(
                    "Need two recent player-requested looks in the same world. Missing overlap is not evidence of removal.");
        if (!previousId.isEmpty() && !comparison.previousId().toString().equalsIgnoreCase(previousId))
            throw new IllegalArgumentException("The supplied previous_id is not the preceding active capture.");
        return comparison.report();
    }

    static double round(double value) {
        return Math.round(value * 100) / 100.0;
    }

    static String xyz(Vec3 v) {
        return "(" + round(v.x()) + "," + round(v.y()) + "," + round(v.z()) + ")";
    }
}
