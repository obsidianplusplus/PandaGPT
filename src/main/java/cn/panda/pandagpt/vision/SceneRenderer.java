package cn.panda.pandagpt.vision;

import cn.panda.pandagpt.ai.AiRequest;
import cn.panda.pandagpt.perception.Observation;
import cn.panda.pandagpt.vision.texture.BlockTextures;
import com.google.gson.Gson;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.*;
import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageOutputStream;

/** 用同一批采样生成第一人称视图与像素对齐的辅助图。线程：渲染线程。 */
public final class SceneRenderer {
    private static final int MISS = 0x92b9da;
    private static final Gson JSON = new Gson();
    private static final String DISTANCE_KEY =
            "First-hit block ray distance: warm yellow at 0-2 blocks, mint at 8, teal at 16, violet at 32, dark purple beyond; dark edges mark depth breaks, faint seams mark face/material changes.";

    public enum View {
        ANNOTATED,
        CLEAN,
        SPATIAL
    }

    public record Frame(
            UUID player,
            UUID captureId,
            String world,
            Camera camera,
            int range,
            long startedAt,
            long completedAt,
            List<RaySample> pixels) {
        public Frame {
            pixels = List.copyOf(pixels);
            if (pixels.size() != camera.width() * camera.height())
                throw new IllegalArgumentException("Incomplete frame");
        }
    }

    public record Rendered(
            byte[] colorPng,
            byte[] depthPng,
            byte[] labelsPng,
            String metadata,
            String scene,
            byte[] cleanPng,
            byte[] spatialPng,
            String optics) {
        public Rendered(byte[] colorPng, byte[] depthPng, byte[] labelsPng, String metadata, String summary) {
            this(colorPng, depthPng, labelsPng, metadata, summary, null, null, "");
        }

        public AiRequest.Image image() {
            return image(View.ANNOTATED);
        }

        public AiRequest.Image image(View view) {
            byte[] bytes = switch (view) {
                case ANNOTATED -> colorPng;
                case CLEAN -> cleanPng;
                case SPATIAL -> spatialPng;
            };
            if (bytes == null) throw new IllegalStateException("View was not rendered: " + view);
            return new AiRequest.Image("image/png", Base64.getEncoder().encodeToString(bytes));
        }

        public String summary() {
            return summary(View.ANNOTATED);
        }

        public String summary(View view) {
            return scene + " " + legend(view);
        }

        public String legend(View view) {
            return "Raycast, NOT client screenshot. No HUD or entity models. Grey checks = unknown, blue background = no hit within range. "
                    + switch (view) {
                        case CLEAN -> "Clean color, no labels. " + optics;
                        case ANNOTATED -> "Annotated color. " + optics + BADGE_KEY;
                        case SPATIAL -> DISTANCE_KEY + BADGE_KEY;
                    };
        }
    }

    private static final String BADGE_KEY =
            " Where available: #=surface, E=visible entity bounds (coral=targeting player, yellow=other). Some tags omitted for space.";

    public static Rendered render(Frame frame) throws IOException {
        return render(frame, null);
    }

    public static Rendered render(Frame frame, BlockTextures textures) throws IOException {
        return render(frame, textures, null);
    }

    public static Rendered render(Frame frame, BlockTextures textures, Observation observation) throws IOException {
        return render(frame, textures, observation, null);
    }

    /** only 为 null 时生成全套存档；禁用存档时仅编码所选视图，其余 PNG 返回 null，元数据为空字符串。 */
    public static Rendered render(Frame frame, BlockTextures textures, Observation observation, View only)
            throws IOException {
        if (observation != null
                && (!frame.captureId.equals(observation.captureId())
                        || !frame.camera.equals(observation.camera())
                        || frame.range != observation.range())) {
            throw new IllegalArgumentException("Observation is from another capture");
        }
        int width = frame.camera.width(), height = frame.camera.height();
        BufferedImage color = only == View.SPATIAL ? null : image(width, height);
        BufferedImage spatial = only == null || only == View.SPATIAL ? image(width, height) : null;
        Archive archive = only == null ? new Archive(width, height) : null;
        var sampler = textures == null || color == null ? null : new Sampler(textures);
        Map<String, Integer> counts = new TreeMap<>();
        int unknown = 0, miss = 0, missingTextures = 0, transparent = 0, blended = 0, estimated = 0;
        for (int index = 0; index < frame.pixels.size(); index++) {
            if (Thread.currentThread().isInterrupted()) throw new IOException("Rendering cancelled");
            int x = index % width, y = index / width;
            RaySample p = frame.pixels.get(index);
            int checker = ((x / 4 + y / 4) % 2 == 0) ? 0x777777 : 0x444444;
            if (p.kind() == RaySample.Kind.HIT) {
                counts.merge(p.material(), 1, Integer::sum);
                if (color != null) {
                    Pixel pixel = shade(p, sampler, checker, 1);
                    if (pixel.textureStatus == 2) missingTextures++;
                    if (pixel.alpha < 255) transparent++;
                    if (pixel.blended) blended++;
                    if (pixel.estimated) estimated++;
                    color.setRGB(x, y, pixel.rgb);
                    if (archive != null) archive.hit(index, x, y, p, pixel, frame.range);
                }
                if (spatial != null) {
                    int rgb = depthColor(p.distance());
                    if (depthBreak(frame.pixels, width, index, x, p)) rgb = scale(rgb, .57);
                    else if (x > 0 && seam(p, frame.pixels.get(index - 1))
                            || y > 0 && seam(p, frame.pixels.get(index - width))) rgb = scale(rgb, .81);
                    spatial.setRGB(x, y, rgb);
                }
            } else {
                boolean unavailable = p.kind() == RaySample.Kind.UNSENT_OR_UNLOADED;
                if (unavailable) unknown++;
                else miss++;
                if (archive != null) archive.mask[index] = p.kind().ordinal();
                int rgb = unavailable ? checker : MISS;
                if (color != null) color.setRGB(x, y, rgb);
                if (spatial != null) spatial.setRGB(x, y, rgb);
            }
        }
        byte[] clean = only == null || only == View.CLEAN ? png(color) : null;
        SceneOverlay overlay = observation == null || only == View.CLEAN ? null : new SceneOverlay(observation);
        if (overlay != null) {
            if (color != null) overlay.draw(color);
            if (spatial != null) overlay.draw(spatial);
        }
        byte[] annotated =
                only == null && overlay == null ? clean : (only == null || only == View.ANNOTATED) ? png(color) : null;
        String summary = "width=" + width + ", height=" + height
                + ", vertical_fov=" + frame.camera.verticalFov() + ", range=" + frame.range
                + ", unavailable_pixels=" + unknown + ", no_hit_within_range=" + miss
                + ", top first-hit materials="
                + counts.entrySet().stream()
                        .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                        .limit(12)
                        .toList();
        String optics = color == null
                ? ""
                : (textures == null
                                ? "Shaded map colors."
                                : "Resource-pack PNGs, missing_texture_pixels=" + missingTextures
                                        + " (map color fallback).")
                        + (transparent == 0
                                ? ""
                                : " Translucent pixels=" + transparent + ", sampled blends=" + blended
                                        + ", estimated alpha pixels=" + estimated
                                        + ". Unverified backing uses grey checks.");
        byte[] spatialPng = spatial == null ? null : png(spatial);
        if (archive == null) return new Rendered(annotated, null, null, "", summary, clean, spatialPng, optics);
        byte[] depth = png(archive.depth), labels = png(archive.labels);
        var hashes = new TreeMap<String, String>();
        try {
            var sha = java.security.MessageDigest.getInstance("SHA-256");
            Map.of(
                            "color.png",
                            annotated,
                            "clean.png",
                            clean,
                            "spatial.png",
                            spatialPng,
                            "depth.png",
                            depth,
                            "labels.png",
                            labels)
                    .forEach((name, bytes) -> hashes.put(name, HexFormat.of().formatHex(sha.digest(bytes))));
        } catch (java.security.NoSuchAlgorithmException impossible) {
            throw new IllegalStateException(impossible);
        }
        String metadata = archive.metadata(
                frame, textures, observation, overlay, missingTextures, transparent, blended, estimated, hashes);
        return new Rendered(annotated, depth, labels, metadata, summary, clean, spatialPng, optics);
    }

    private record Pixel(int rgb, int textureStatus, int alpha, boolean blended, boolean estimated) {}

    /** 单个材质损坏时只回退该状态。对一帧内的错误次数设上限，避免反复解码同一损坏资源。 */
    private static final class Sampler {
        private final BlockTextures textures;
        private final Set<String> invalid = new HashSet<>();

        Sampler(BlockTextures textures) {
            this.textures = textures;
        }

        BlockTextures.Pixel sample(RaySample p) throws IOException {
            if (invalid.size() >= 32 || invalid.contains(p.blockData())) return null;
            try {
                return textures.sample(p);
            } catch (IOException
                    | IllegalStateException
                    | IllegalArgumentException
                    | UnsupportedOperationException
                    | ClassCastException
                    | IndexOutOfBoundsException
                    | NullPointerException e) {
                // 资源包中的 JSON 字段可能缺失或类型不符；不输出私有路径或资源包内容。
                if (Thread.currentThread().isInterrupted()
                        || e instanceof java.io.InterruptedIOException
                        || e instanceof java.util.concurrent.CancellationException) throw e;
                invalid.add(p.blockData());
                return null;
            }
        }
    }

    // 仅按白名单方块的实际透光程度合成。最前命中始终决定语义和深度，不输出后方坐标或物体信息。
    private static Pixel shade(RaySample p, Sampler textures, int checker, int layer) throws IOException {
        double faceShade = switch (p.face()) {
            case "UP" -> 1;
            case "DOWN" -> .55;
            case "NORTH", "SOUTH" -> .8;
            default -> .7;
        };
        double light = .25 + .75 * Math.clamp(p.light(), 0, 15) / 15.0;
        var texel = textures == null ? null : textures.sample(p);
        boolean resolved = texel != null && texel.resolved();
        int status = textures == null ? 0 : resolved ? 1 : 2;
        int rgb = scale(resolved ? texel.argb() : p.rgb(), faceShade * light);
        int alpha = resolved ? texel.argb() >>> 24 : 255;
        RaySample behind = layer < 4 && p.translucent() ? p.behind() : null;
        if (behind != null
                && behind.kind() == RaySample.Kind.HIT
                && (!Double.isFinite(behind.distance()) || behind.distance() <= p.distance())) behind = null;
        boolean estimate = !resolved && behind != null;
        if (estimate)
            alpha = switch (p.material()) {
                case "WATER" -> 180;
                case "GLASS", "GLASS_PANE" -> 65;
                default -> 117;
            };
        if (alpha == 255) return new Pixel(rgb, status, alpha, false, false);
        int backdrop = checker;
        boolean blended = false;
        if (behind != null && behind.kind() == RaySample.Kind.NO_HIT_WITHIN_RANGE) {
            backdrop = MISS;
            blended = true;
        } else if (behind != null && behind.kind() == RaySample.Kind.HIT) {
            Pixel next = shade(behind, textures, checker, layer + 1);
            backdrop = next.rgb;
            estimate |= next.estimated;
            blended = true;
        }
        return new Pixel(mix(backdrop, rgb, alpha), status, alpha, blended, estimate);
    }

    /** 固定距离标尺，改变视距或镜头时颜色含义不变。 */
    private static int depthColor(double distance) {
        if (distance <= 2) return 0xffde77;
        if (distance <= 8) return mix(0xffde77, 0x70dfb8, (int) ((distance - 2) * 255 / 6));
        if (distance <= 16) return mix(0x70dfb8, 0x238994, (int) ((distance - 8) * 255 / 8));
        if (distance <= 32) return mix(0x238994, 0x54418a, (int) ((distance - 16) * 255 / 16));
        return mix(0x54418a, 0x251c4d, (int) Math.min(255, (distance - 32) * 255 / 96));
    }

    private static boolean seam(RaySample a, RaySample b) {
        return b.kind() == RaySample.Kind.HIT
                && (!a.material().equals(b.material()) || !a.face().equals(b.face()));
    }

    private static boolean depthBreak(List<RaySample> pixels, int width, int i, int x, RaySample p) {
        // 仅压暗深度突变处的远侧一像素；未知与未命中永远不产生轮廓。
        double nearer = p.distance() - Math.max(.4, p.distance() * .08);
        return x > 0 && pixels.get(i - 1).distance() < nearer
                || x + 1 < width && pixels.get(i + 1).distance() < nearer
                || i >= width && pixels.get(i - width).distance() < nearer
                || i + width < pixels.size() && pixels.get(i + width).distance() < nearer;
    }

    private static int scale(int rgb, double factor) {
        int r = (int) (((rgb >> 16) & 255) * factor),
                g = (int) (((rgb >> 8) & 255) * factor),
                b = (int) ((rgb & 255) * factor);
        return (r << 16) | (g << 8) | b;
    }

    private static int mix(int background, int foreground, int alpha) {
        int rgb = 0;
        for (int shift = 0; shift <= 16; shift += 8)
            rgb |= ((((foreground >> shift) & 255) * alpha + ((background >> shift) & 255) * (255 - alpha)) / 255)
                    << shift;
        return rgb;
    }

    private static BufferedImage image(int width, int height) {
        return new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
    }

    // 禁用存档时不分配按像素的元数据和辅助图。
    private static final class Archive {
        final BufferedImage depth, labels;
        final Map<String, Integer> ids = new LinkedHashMap<>();
        final Map<String, String> palette = new LinkedHashMap<>();
        final int[] materialIds, mask, textureMask, alphaMask;
        final Double[] distances;

        Archive(int width, int height) {
            depth = image(width, height);
            labels = image(width, height);
            int length = width * height;
            distances = new Double[length];
            materialIds = new int[length];
            mask = new int[length];
            textureMask = new int[length];
            alphaMask = new int[length];
        }

        void hit(int index, int x, int y, RaySample p, Pixel pixel, int range) {
            int id = ids.computeIfAbsent(p.material(), name -> ids.size() + 1);
            int labelColor = (id * 0x9E3779) & 0xFFFFFF;
            palette.computeIfAbsent(p.material(), name -> String.format("#%06X", labelColor));
            labels.setRGB(x, y, labelColor);
            int gray = (int) Math.round(255 * (1 - Math.min(p.distance(), range) / range));
            depth.setRGB(x, y, gray * 0x010101);
            distances[index] = Math.round(p.distance() * 1000) / 1000.0;
            materialIds[index] = id;
            textureMask[index] = pixel.textureStatus;
            alphaMask[index] = pixel.textureStatus == 1 ? pixel.alpha : 0;
        }

        String metadata(
                Frame frame,
                BlockTextures textures,
                Observation observation,
                SceneOverlay overlay,
                int missingTextures,
                int transparent,
                int blended,
                int estimated,
                Map<String, String> hashes) {
            Map<String, Object> metadata = new LinkedHashMap<>();
            metadata.put("capture_id", frame.captureId);
            metadata.put("image_sha256", hashes);
            metadata.put("player_uuid", frame.player);
            metadata.put("world", frame.world);
            metadata.put("camera", frame.camera);
            metadata.put("range_blocks", frame.range);
            metadata.put("started_at_ms", frame.startedAt);
            metadata.put("completed_at_ms", frame.completedAt);
            metadata.put("pixel_order", "row-major, top-left origin");
            metadata.put("material_ids", ids);
            metadata.put("material_id_pixels", materialIds);
            metadata.put("labels_palette", palette);
            if (observation != null) {
                metadata.put("scene_objects", observation.surfaces().objects());
                metadata.put("scene_object_id_pixels", observation.surfaces().objectPixels());
                metadata.put(
                        "visible_opening_candidates", observation.surfaces().openingCandidates());
                metadata.put("local_collision_report", observation.spatial());
                metadata.put(
                        "entities",
                        observation.entities().stream()
                                .map(e -> "VISIBLE_SAMPLES".equals(e.visibility()) ? e : null)
                                .toList());
                metadata.put(
                        "entity_overlay",
                        "Bounding-box samples only. E is a 1-based index. Unverified entities are redacted. Depth and labels exclude entities.");
                metadata.put("badges", overlay.badges());
            }
            metadata.put("texture_mode", textures == null ? "map_colors" : "resource_pack_png");
            metadata.put("resource_packs", textures == null ? List.of() : textures.packNames());
            metadata.put(
                    "texture_mask_codes", Map.of("NOT_TEXTURED", 0, "PNG_RESOLVED", 1, "MISSING_MODEL_OR_TEXTURE", 2));
            metadata.put("texture_mask", textureMask);
            metadata.put("texture_alpha", alphaMask);
            metadata.put("missing_texture_pixels", missingTextures);
            metadata.put("partial_alpha_pixels", transparent);
            metadata.put("composited_pixels", blended);
            metadata.put("estimated_alpha_pixels", estimated);
            metadata.put("mask_codes", Map.of("HIT", 0, "NO_HIT_WITHIN_RANGE", 1, "UNSENT_OR_UNLOADED", 2));
            metadata.put("mask", mask);
            metadata.put("distance_blocks", distances);
            metadata.put(
                    "depth_png", "255=near, 0=range or invalid; consult mask. Values are ray distance, not camera Z.");
            metadata.put(
                    "labels_png",
                    "Class colors are in labels_palette. Black means no hit; consult mask for inaccessible pixels.");
            metadata.put(
                    "clean_png", "Color before labels, lines and corners. Missing textures use shaded map colors.");
            metadata.put("spatial_png", DISTANCE_KEY + BADGE_KEY);
            metadata.put(
                    "limitations",
                    "Server collision reconstruction. Not a client screenshot. No HUD or entity models. Lighting and tints are approximate. "
                            + "Color blends sampled glass and water layers only. Without texture alpha these are estimates. Grey checks indicate unknown backing or inaccessible pixels. "
                            + "Masks, labels and distance describe the first hit. Blue background means no hit within range, not verified sky. "
                            + "The client pack, FOV and rendering may differ. World may change during multi-tick capture.");
            return JSON.toJson(metadata);
        }
    }

    private static byte[] png(BufferedImage image) throws IOException {
        if (Thread.currentThread().isInterrupted()) throw new IOException("Rendering cancelled");
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try (var stream = new MemoryCacheImageOutputStream(output)) {
            if (!ImageIO.write(image, "png", stream)) throw new IOException("PNG writer unavailable");
        }
        return output.toByteArray();
    }

    private SceneRenderer() {}
}
