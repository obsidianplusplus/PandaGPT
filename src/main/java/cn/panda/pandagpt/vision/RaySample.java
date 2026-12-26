package cn.panda.pandagpt.vision;

import java.util.HashSet;
import java.util.Set;

/**
 * 一条射线的采样结果；不保留任何 Bukkit 活动对象，可跨线程传递。
 *
 * <p>第一命中始终用于准星、编号、深度和遮挡。behind 仅供渲染器作透明合成；null 表示没有继续采样，
 * 不能据此推断后方为空。各层距离均相对于同一个镜头原点。
 */
public record RaySample(
        Kind kind,
        double distance,
        String material,
        String blockData,
        String face,
        int rgb,
        int light,
        Camera.Vec3 hitPosition,
        int blockX,
        int blockY,
        int blockZ,
        Tint tint,
        RaySample behind) {
    public record Tint(double temperature, double humidity, String biome) {}

    private static final Tint PLAINS = new Tint(.8, .4, "minecraft:plains");
    private static final Set<String> TRANSLUCENT = transparentMaterials();

    // 明确白名单；遮光玻璃、冰、树叶和资源包自行改透明的实体方块均不允许穿透。
    private static Set<String> transparentMaterials() {
        var names = new HashSet<>(Set.of("GLASS", "GLASS_PANE", "WATER"));
        for (var dye : new String[] {
            "WHITE", "ORANGE", "MAGENTA", "LIGHT_BLUE", "YELLOW", "LIME", "PINK", "GRAY",
            "LIGHT_GRAY", "CYAN", "PURPLE", "BLUE", "BROWN", "GREEN", "RED", "BLACK"
        }) {
            names.add(dye + "_STAINED_GLASS");
            names.add(dye + "_STAINED_GLASS_PANE");
        }
        return Set.copyOf(names);
    }

    public boolean translucent() {
        return kind == Kind.HIT && TRANSLUCENT.contains(material);
    }

    RaySample withBehind(RaySample next) {
        return new RaySample(
                kind, distance, material, blockData, face, rgb, light, hitPosition, blockX, blockY, blockZ, tint, next);
    }

    public RaySample(
            Kind kind,
            double distance,
            String material,
            String blockData,
            String face,
            int rgb,
            int light,
            Camera.Vec3 hitPosition,
            int blockX,
            int blockY,
            int blockZ,
            Tint tint) {
        this(kind, distance, material, blockData, face, rgb, light, hitPosition, blockX, blockY, blockZ, tint, null);
    }

    public RaySample(
            Kind kind,
            double distance,
            String material,
            String blockData,
            String face,
            int rgb,
            int light,
            Camera.Vec3 hitPosition,
            int blockX,
            int blockY,
            int blockZ) {
        this(kind, distance, material, blockData, face, rgb, light, hitPosition, blockX, blockY, blockZ, PLAINS);
    }

    public enum Kind {
        HIT,
        NO_HIT_WITHIN_RANGE,
        UNSENT_OR_UNLOADED
    }

    private static final RaySample MISS =
            new RaySample(Kind.NO_HIT_WITHIN_RANGE, Double.NaN, "", "", "", 0, 15, null, 0, 0, 0);
    private static final RaySample UNKNOWN =
            new RaySample(Kind.UNSENT_OR_UNLOADED, Double.NaN, "", "", "", 0, 15, null, 0, 0, 0);

    public static RaySample empty(Kind kind) {
        return switch (kind) {
            case NO_HIT_WITHIN_RANGE -> MISS;
            case UNSENT_OR_UNLOADED -> UNKNOWN;
            case HIT -> new RaySample(kind, Double.NaN, "", "", "", 0, 15, null, 0, 0, 0);
        };
    }
}
