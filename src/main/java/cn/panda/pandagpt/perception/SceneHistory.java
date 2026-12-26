package cn.panda.pandagpt.perception;

import java.util.*;

/**
 * 主动观察与环境观察、准星分开。每名玩家最多保留一帧及其与上一帧的简短差异；
 * 失效的帧只能作为历史基准，不能作为当前画面。仅限服务器主线程。
 */
final class SceneHistory {
    private final int limit;
    private final long ttl;
    private final LinkedHashMap<UUID, Frame> frames = new LinkedHashMap<>();

    private static final class Frame {
        final Observation observation;
        final Comparison comparison;
        boolean stale;

        Frame(Observation observation, Comparison comparison) {
            this.observation = observation;
            this.comparison = comparison;
        }
    }

    record Comparison(UUID previousId, long previousTime, String report) {}

    SceneHistory(PerceptionSettings settings) {
        limit = Math.min(64, settings.maxPlayers());
        ttl = settings.sceneTtlSeconds() * 1000L;
    }

    void accept(UUID player, Observation current) {
        Frame previous = frames.remove(player);
        if (frames.size() == limit) frames.pollFirstEntry();
        Comparison comparison = previous == null || !compatible(previous.observation, current)
                ? null
                : compare(previous.observation, current);
        frames.put(player, new Frame(current, comparison));
    }

    private boolean compatible(Observation before, Observation after) {
        return before.world().equals(after.world())
                && !before.captureId().equals(after.captureId())
                && before.time() < after.time()
                && after.time() - before.time() <= ttl;
    }

    SceneView get(UUID player, UUID world, long now) {
        Frame frame = frames.get(player);
        if (frame == null || frame.stale) return null;
        Observation o = frame.observation;
        long age = now - o.time();
        if (!o.world().equals(world) || age < 0 || age > ttl) return null;
        var previous = frame.comparison;
        if (previous != null && now - previous.previousTime() > ttl) previous = null;
        return new SceneView(o, age, previous);
    }

    void invalidate(UUID world, SceneObjects.Pos pos) {
        for (Frame frame : frames.values()) {
            var o = frame.observation;
            if (!frame.stale && o.world().equals(world) && o.observedBlocks().containsKey(pos)) frame.stale = true;
        }
    }

    void remove(UUID player) {
        frames.remove(player);
    }

    void clear() {
        frames.clear();
    }

    /** 比较相同世界坐标和双方都可见的相同实体。视野缺失不构成新增或消失的证据。 */
    private static Comparison compare(Observation before, Observation now) {
        List<String> details = new ArrayList<>();
        int shared = 0, changed = 0;
        for (var entry : now.observedBlocks().entrySet()) {
            String old = before.observedBlocks().get(entry.getKey());
            if (old == null) continue;
            shared++;
            if (old.equals(entry.getValue())) continue;
            changed++;
            if (details.size() < 5) details.add(entry.getKey() + " " + old + " -> " + entry.getValue());
        }
        Map<UUID, EntityObservation> prior = new HashMap<>();
        for (var e : before.entities()) {
            if (e.visibility().equals("VISIBLE_SAMPLES")) prior.put(e.uuid(), e);
        }
        int matched = 0, moved = 0;
        for (int i = 0; i < now.entities().size(); i++) {
            var e = now.entities().get(i);
            if (!e.visibility().equals("VISIBLE_SAMPLES")) continue;
            var old = prior.get(e.uuid());
            if (old == null || old.observedAt() >= e.observedAt()) continue;
            matched++;
            var delta = e.center().add(old.center().scale(-1));
            if (delta.length() < .05) continue;
            moved++;
            if (moved <= 4) {
                var eye = now.camera().origin();
                double rangeChange = e.center().distance(eye) - old.center().distance(eye);
                details.add("E" + (i + 1) + " " + e.type() + " center_delta_xyz=" + SceneView.xyz(delta)
                        + " range_delta_to_fixed_current_eye=" + SceneView.round(rangeChange));
            }
        }
        String report = "previous_capture=" + before.captureId() + " interval_ms=" + (now.time() - before.time())
                + " shared_block_positions=" + shared + " states_changed=" + changed
                + " entities_visible_in_both=" + matched + " moved_at_least_0.05=" + moved
                + ". Only common samples count. No proof of presence/absence elsewhere. Current IDs only. Examples: "
                + details;
        return new Comparison(before.captureId(), before.time(), report);
    }
}
