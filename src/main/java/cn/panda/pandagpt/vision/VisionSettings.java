package cn.panda.pandagpt.vision;

import cn.panda.pandagpt.i18n.LocalizedException;
import java.util.List;
import org.bukkit.configuration.file.FileConfiguration;

/** 视觉重建配置快照。 */
public record VisionSettings(
        boolean enabled,
        int width,
        int height,
        double verticalFov,
        int maxDistance,
        int raysPerTick,
        long nanosPerTick,
        int maxCaptures,
        int timeoutTicks,
        long cooldownMillis,
        double movementTolerance,
        double angleTolerance,
        int maxParticles,
        boolean saveImages,
        boolean textured,
        List<String> texturePacks,
        boolean autoDownload,
        int textureCacheMiB,
        int cellsPerTick,
        int transparentLayers,
        boolean textureFallback,
        double zoom,
        long quickCooldownMillis) {

    public static VisionSettings load(FileConfiguration c) {
        int width = number(c, "width", 160, 16, 320);
        int height = number(c, "height", 90, 16, 180);
        return new VisionSettings(
                c.getBoolean("panda.vision.enabled", true),
                width,
                height,
                decimal(c, "vertical_fov", 70, 30, 110),
                number(c, "max_distance", 96, 8, 128),
                number(c, "rays_per_tick", 256, 16, 2048),
                (long) (decimal(c, "time_budget_ms", 2, .25, 5) * 1_000_000),
                number(c, "max_concurrent_captures", 2, 1, 4),
                number(c, "timeout_ticks", 200, 20, 600),
                number(c, "cooldown_seconds", 10, 1, 3600) * 1000L,
                decimal(c, "movement_tolerance", .35, 0, 2),
                decimal(c, "angle_tolerance", 3, .1, 15),
                number(c, "max_debug_particles", 64, 0, 256),
                c.getBoolean("panda.vision.save_images", true),
                c.getBoolean("panda.vision.textures.enabled", true),
                packs(c),
                c.getBoolean("panda.vision.textures.auto_download", true),
                number(c, "textures.cache_mib", 64, 8, 256),
                number(c, "cells_per_tick", 8192, 64, 32768),
                number(c, "transparent_layers", 2, 0, 3),
                c.getBoolean("panda.vision.textures.fallback", true),
                decimal(c, "zoom", 3, 1.5, 5),
                number(c, "quick_cooldown_seconds", 2, 1, 3600) * 1000L);
    }

    private static List<String> packs(FileConfiguration c) {
        List<String> paths = c.contains("panda.vision.textures.packs")
                ? c.getStringList("panda.vision.textures.packs")
                : List.of("assets/vanilla-26.3.zip");
        if (paths.isEmpty() || paths.size() > 8 || paths.stream().anyMatch(String::isBlank)) {
            throw new LocalizedException("config.packs_invalid");
        }
        return List.copyOf(paths);
    }

    private static int number(FileConfiguration c, String name, int fallback, int min, int max) {
        double value = decimal(c, name, fallback, min, max);
        if (value != Math.rint(value)) {
            throw new LocalizedException("config.not_integer", "panda.vision." + name);
        }
        return (int) value;
    }

    private static double decimal(FileConfiguration c, String name, double fallback, double min, double max) {
        String key = "panda.vision." + name;
        Object raw = c.get(key);
        if (raw != null && !(raw instanceof Number)) {
            throw new LocalizedException("config.not_number", key);
        }
        double value = c.getDouble(key, fallback);
        if (!Double.isFinite(value) || value < min || value > max) {
            throw new LocalizedException("config.out_of_range", key, min, max);
        }
        return value;
    }
}
