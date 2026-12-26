package cn.panda.pandagpt.vision;

import cn.panda.pandagpt.perception.EntityObservation;
import cn.panda.pandagpt.perception.Observation;
import cn.panda.pandagpt.perception.SceneObjects;
import java.awt.Rectangle;
import java.awt.geom.Line2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

/** 在像素坐标中统一排版，彩色图与空间图共用同一套标记；不依赖系统字体。 */
final class SceneOverlay {
    private static final int SURFACE = 0xf1fcff, ENTITY = 0xffde69, TARGETING = 0xff8875, INK = 0x101b2c;
    private static final int HEIGHT = 11;
    private static final int[][] DIRECTIONS = {{-1, -1}, {1, -1}, {-1, 1}, {1, 1}, {0, -1}, {0, 1}, {-1, 0}, {1, 0}};

    private record Candidate(String text, int x, int y, int priority, int size, EntityObservation entity) {
        int color() {
            return entity == null ? SURFACE : entity.targetingPlayer() ? TARGETING : ENTITY;
        }
    }

    /** 元数据仅记录屏幕锚点、徽标的左上角和尺寸。 */
    record Badge(String text, int anchorX, int anchorY, int left, int top, int width, int height) {}

    private record Mark(Candidate target, Rectangle rect, Line2D line) {}

    private final int width, height;
    private final Rectangle center;
    private final List<Mark> marks = new ArrayList<>();

    SceneOverlay(Observation observation) {
        width = observation.camera().width();
        height = observation.camera().height();
        center = new Rectangle(width / 2 - 3, height / 2 - 3, 7, 7);
        List<Candidate> candidates = new ArrayList<>();
        int number = 0;
        for (var e : observation.entities()) {
            number++;
            if (!"VISIBLE_SAMPLES".equals(e.visibility())) continue;
            candidates.add(new Candidate(
                    "E" + number,
                    e.left(),
                    e.top(),
                    e.targetingPlayer() ? 0 : 2,
                    (e.right() - e.left() + 1) * (e.bottom() - e.top() + 1),
                    e));
        }
        var surfaces = observation.surfaces();
        int[] ids = surfaces.objectPixels();
        addSurfaces(surfaces, ids, candidates);
        candidates.sort(Comparator.comparingInt(Candidate::priority)
                .thenComparing(Comparator.comparingInt(Candidate::size).reversed()));
        // 上限约为图像面积的 1/8；小尺寸图宁可省略标签，也不缩小字形或截断编号。
        int limit = Math.clamp(width * height / 1800, 1, 22);
        for (Candidate candidate : candidates) {
            if (marks.size() >= limit) break;
            place(candidate, ids);
        }
    }

    private void addSurfaces(SceneObjects.Analysis analysis, int[] ids, List<Candidate> candidates) {
        // 凹形/中空区域的重心可能位于别的物体上。引线必须落在已命中的同编号像素上。
        int central = ids[(height / 2) * width + width / 2];
        int[] anchor = new int[SceneObjects.MAX_OBJECTS + 1];
        Arrays.fill(anchor, -1);
        double[] best = new double[anchor.length];
        Arrays.fill(best, Double.POSITIVE_INFINITY);
        var objects = new SceneObjects.Surface[anchor.length];
        for (var surface : analysis.objects()) objects[surface.id()] = surface;
        for (int i = 0; i < ids.length; i++) {
            int id = ids[i];
            if (id == 0) continue;
            var s = objects[id];
            double dx = i % width + .5 - s.screenX() * width;
            double dy = i / width + .5 - s.screenY() * height;
            double cost = dx * dx + dy * dy;
            if (cost < best[id]) {
                best[id] = cost;
                anchor[id] = i;
            }
        }
        for (var s : analysis.objects()) {
            int point = anchor[s.id()];
            if (point < 0) continue;
            int priority = s.id() == central ? 1 : SceneObjects.interactive(s.material()) ? 3 : 4;
            if (priority == 4 && s.pixels() < 5) continue;
            candidates.add(new Candidate("#" + s.id(), point % width, point / width, priority, s.pixels(), null));
        }
    }

    private void place(Candidate c, int[] ids) {
        int w = c.text.length() * 6 + 3;
        if (w > width || HEIGHT > height) return;
        Mark best = null;
        int lowestCost = Integer.MAX_VALUE;
        int pad = width >= w + 4 && height >= HEIGHT + 4 ? 2 : 0;
        for (int gap = 5; gap <= 20; gap += 7) {
            for (int[] dir : DIRECTIONS) {
                int x = c.x + dir[0] * gap - (1 - dir[0]) * w / 2;
                int y = c.y + dir[1] * gap - (1 - dir[1]) * HEIGHT / 2;
                var box = new Rectangle(
                        Math.clamp(x, pad, width - w - pad), Math.clamp(y, pad, height - HEIGHT - pad), w, HEIGHT);
                var margin = new Rectangle(box);
                margin.grow(1, 1);
                if (margin.contains(c.x, c.y) || margin.intersects(center)) continue;
                var line = new Line2D.Double(
                        c.x, c.y, Math.clamp(c.x, box.x, box.x + w - 1), Math.clamp(c.y, box.y, box.y + HEIGHT - 1));
                if (!center.contains(c.x, c.y) && center.intersectsLine(line)) continue;
                if (marks.stream()
                        .anyMatch(m -> margin.intersects(m.rect)
                                || margin.intersectsLine(m.line)
                                || m.rect.intersectsLine(line)
                                || m.line.intersectsLine(line))) continue;
                // 优先把徽标放在没有表面编号的空白处，避开实体框。长引线要付出额外代价。
                int cost = gap;
                for (int sy = box.y + 1; sy < box.y + box.height; sy += 4) {
                    for (int sx = box.x + 1; sx < box.x + box.width; sx += 6) {
                        if (ids[sy * width + sx] != 0) cost++;
                    }
                }
                if (overlapsEntity(box, c)) cost += 30;
                for (var previous : marks) if (overlapsEntity(box, previous.target)) cost += 30;
                if (cost < lowestCost) {
                    best = new Mark(c, box, line);
                    lowestCost = cost;
                }
            }
        }
        if (best != null) marks.add(best);
    }

    private static boolean overlapsEntity(Rectangle r, Candidate c) {
        var e = c.entity;
        return e != null && r.intersects(e.left(), e.top(), e.right() - e.left() + 1, e.bottom() - e.top() + 1);
    }

    List<Badge> badges() {
        return marks.stream()
                .map(m -> new Badge(m.target.text, m.target.x, m.target.y, m.rect.x, m.rect.y, m.rect.width, HEIGHT))
                .toList();
    }

    void draw(BufferedImage image) {
        for (var m : marks) {
            var c = m.target;
            if (c.entity != null) corners(image, c.entity, c.color());
        }
        for (var m : marks) {
            var c = m.target;
            int dx = (int) m.line.getX2() - c.x, dy = (int) m.line.getY2() - c.y;
            int steps = Math.max(Math.abs(dx), Math.abs(dy));
            for (int k = 0; k < steps; k++) {
                int x = c.x + Math.round((float) k * dx / steps);
                int y = c.y + Math.round((float) k * dy / steps);
                // 暗边让浅色背景上的锚点和细引线可见。
                dot(image, x + (Math.abs(dx) <= Math.abs(dy) ? 1 : 0), y + (Math.abs(dx) > Math.abs(dy) ? 1 : 0), INK);
                dot(image, x, y, c.color());
            }
        }
        for (var m : marks) {
            var r = m.rect;
            for (int y = r.y; y < r.y + HEIGHT; y++) {
                for (int x = r.x; x < r.x + r.width; x++) image.setRGB(x, y, INK);
            }
            tag(image, r.x + 2, r.y + 2, m.target.text, m.target.color());
        }
    }

    private void corners(BufferedImage image, EntityObservation e, int color) {
        int size = Math.min(5, Math.min(e.right() - e.left(), e.bottom() - e.top()) / 3);
        for (int dx : new int[] {-1, 1}) {
            for (int dy : new int[] {-1, 1}) {
                int x = dx > 0 ? e.left() : e.right(), y = dy > 0 ? e.top() : e.bottom();
                for (int k = 0; k <= size; k++) {
                    dot(image, x + k * dx, y, color);
                    dot(image, x, y + k * dy, color);
                }
            }
        }
    }

    private void dot(BufferedImage image, int x, int y, int color) {
        if (x >= 0 && x < width && y >= 0 && y < height && !center.contains(x, y)) image.setRGB(x, y, color);
    }

    private static final String[] DIGITS = {
        "0E11131519110E", "040C040404040E", "0E11010204081F", "1E01010601011E", "02060A121F0202",
        "1F10101E01011E", "0E10101E11110E", "1F010204080808", "0E11110E11110E", "0E11110F01010E"
    };

    private static void tag(BufferedImage image, int x, int y, String text, int rgb) {
        for (char letter : text.toCharArray()) {
            String glyph = letter >= '0' && letter <= '9'
                    ? DIGITS[letter - '0']
                    : letter == 'E' ? "1F10101E10101F" : "0A1F0A0A1F0A00";
            for (int row = 0; row < 7; row++) {
                int bits = Integer.parseInt(glyph, row * 2, row * 2 + 2, 16);
                for (int col = 0; col < 5; col++)
                    if ((bits & (1 << (4 - col))) != 0) image.setRGB(x + col, y + row, rgb);
            }
            x += 6;
        }
    }
}
