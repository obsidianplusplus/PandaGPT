package cn.panda.pandagpt.perception;

import cn.panda.pandagpt.vision.RaySample;
import java.util.*;

/**
 * 每像素四字节：可见方块表序号、向下取整的 1/256 格射线深度。只保留离线查询所需数据，
 * 不持有完整射线或图片。未知、未命中、超出方块表容量的像素不可互相替代。
 */
public final class ScenePixels {
    static final int MAX_BLOCKS = 2048;
    private static final short UNKNOWN = -1, NO_HIT = -2, UNINDEXED = -3;
    private final short[] indices;
    private final short[] depth;
    private final List<SceneObjects.Pos> positions;

    ScenePixels(List<RaySample> pixels, Map<SceneObjects.Pos, String> blocks) {
        indices = new short[pixels.size()];
        depth = new short[pixels.size()];
        Map<SceneObjects.Pos, Short> ids = new LinkedHashMap<>();
        for (var pos : blocks.keySet()) ids.put(pos, (short) ids.size());
        for (int i = 0; i < pixels.size(); i++) {
            RaySample p = pixels.get(i);
            if (p.kind() != RaySample.Kind.HIT) {
                indices[i] = p.kind() == RaySample.Kind.NO_HIT_WITHIN_RANGE ? NO_HIT : UNKNOWN;
                continue;
            }
            SceneObjects.Pos pos = SceneObjects.Pos.of(p);
            Short id = ids.get(pos);
            if (id == null && ids.size() < MAX_BLOCKS) {
                id = (short) ids.size();
                ids.put(pos, id);
                blocks.put(pos, p.blockData());
            }
            indices[i] = id == null || !p.blockData().equals(blocks.get(pos)) ? UNINDEXED : id;
            depth[i] = (short) Math.clamp((long) (p.distance() * 256), 0, 65535);
        }
        positions = List.copyOf(ids.keySet());
    }

    record Pixel(RaySample.Kind kind, SceneObjects.Pos block, double distance) {}

    Pixel at(int index) {
        return switch (indices[index]) {
            case UNKNOWN -> new Pixel(RaySample.Kind.UNSENT_OR_UNLOADED, null, 0);
            case NO_HIT -> new Pixel(RaySample.Kind.NO_HIT_WITHIN_RANGE, null, Double.POSITIVE_INFINITY);
            default ->
                new Pixel(
                        RaySample.Kind.HIT,
                        indices[index] == UNINDEXED ? null : positions.get(indices[index]),
                        Short.toUnsignedInt(depth[index]) / 256.0);
        };
    }
}
