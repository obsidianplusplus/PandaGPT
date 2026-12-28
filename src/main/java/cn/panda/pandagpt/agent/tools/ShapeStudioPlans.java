package cn.panda.pandagpt.agent.tools;

import static cn.panda.pandagpt.agent.tools.ProjectTools.*;

import java.util.*;

final class ShapeStudioPlans {
    private ShapeStudioPlans() {}

    static List<Plan> list() {
        return List.of(
                plan(
                        "cylinder_shell",
                        "圆筒墙体",
                        "Count integer lattice cells in cylindrical walls of chosen thickness with optional end caps",
                        v -> cylinderShell(v[0], v[1], v[2], v[3]),
                        new Input("radius", "半径", 1, 128, 8),
                        new Input("height", "高度", 1, 10000, 12),
                        new Input("thickness", "壁厚", 1, 128, 2),
                        new Input("caps", "封口层数", 0, 2, 2)),
                plan(
                        "sphere_shell",
                        "整球壳体",
                        "Exact solid or hollow sphere lattice counts and per-layer upper half, symmetric across equator",
                        v -> sphereShell(v[0], v[1]),
                        new Input("radius", "半径", 1, 64, 9),
                        new Input("thickness", "厚度", 1, 65, 1)),
                plan(
                        "ellipse_rows",
                        "椭圆行宽",
                        "List exact raster row widths of a filled ellipse using semi-axes along X and Z",
                        v -> ellipseRows(v[0], v[1]),
                        new Input("radius_x", "横半轴", 1, 128, 12),
                        new Input("radius_z", "纵半轴", 1, 96, 7)),
                plan(
                        "pyramid_layers",
                        "金字塔分层",
                        "Square stepped pyramid courses with custom inset on every side",
                        v -> pyramidLayers(v[0], v[1]),
                        new Input("base", "底边", 1, 255, 29),
                        new Input("inset", "逐层内收", 1, 64, 2)),
                plan(
                        "arch_profile",
                        "抛物拱线",
                        "Generate a parabolic arch profile and bridge vertical gaps between adjacent columns",
                        v -> archProfile(v[0], v[1], v[2]),
                        new Input("span", "拱脚间距", 2, 96, 16),
                        new Input("rise", "拱高", 1, 96, 7),
                        new Input("depth", "纵深", 1, 10000, 3)),
                plan(
                        "spiral_stair",
                        "方形螺旋梯",
                        "Square helical step offsets around a central column and headroom between turns",
                        v -> spiralStair(v[0], v[1]),
                        new Input("radius", "中心到边距离", 1, 10, 2),
                        new Input("rise", "总升高", 1, 4096, 25)),
                plan(
                        "hip_roof",
                        "四坡屋顶",
                        "Rectangular hip roof with each course inset by one and a filled ridge",
                        v -> hipRoof(v[0], v[1]),
                        new Input("width", "宽度", 2, 512, 11),
                        new Input("depth", "进深", 2, 512, 19)),
                plan(
                        "pixel_polygon",
                        "正多边形顶点",
                        "Rounded XZ vertices of a regular polygon starting north with clockwise rotation",
                        v -> pixelPolygon(v[0], v[1], v[2]),
                        new Input("sides", "边数", 3, 32, 8),
                        new Input("radius", "外接圆半径", 1, 10000, 13),
                        new Input("rotation", "旋转角", -360, 360, 0)),
                plan(
                        "checker_tiles",
                        "双色格纹",
                        "Count two alternating square tile colors on a rectangle including edge fragments",
                        v -> checkerTiles(v[0], v[1], v[2]),
                        new Input("width", "宽度", 1, 10000, 23),
                        new Input("depth", "深度", 1, 10000, 18),
                        new Input("tile", "单格边长", 1, 10000, 4)),
                plan(
                        "window_bays",
                        "窗洞排版",
                        "Maximize identical windows with fixed gaps, edge piers and centered leftovers",
                        v -> windowBays(v[0], v[1], v[2], v[3], v[4], v[5]),
                        new Input("length", "墙长", 1, 10000, 39),
                        new Input("height", "墙高", 1, 10000, 7),
                        new Input("window", "窗宽", 1, 10000, 4),
                        new Input("glass_height", "窗高", 1, 10000, 3),
                        new Input("gap", "窗间墙宽", 1, 10000, 2),
                        new Input("edge", "端头留墙", 1, 10000, 2)),
                plan(
                        "excavate_pit",
                        "基坑土方",
                        "Count excavated rectangular layers and interior lining without double counting floor",
                        v -> excavatePit(v[0], v[1], v[2]),
                        new Input("width", "内宽", 1, 10000, 19),
                        new Input("depth", "内深", 1, 10000, 24),
                        new Input("height", "下挖", 1, 10000, 9)));
    }

    static Report cylinderShell(long radius, long height, long thickness, long caps) {
        require(thickness <= radius && caps <= height, "Check thickness or cap count");
        long whole = disk(radius * radius), hole = disk((radius - thickness) * (radius - thickness));
        return new Report()
                .add("wall_per_layer", "每层筒壁", whole - hole)
                .add("caps_extra", "封口额外", hole * caps)
                .add("total", "总用量", (whole - hole) * height + hole * caps);
    }

    static Report sphereShell(long radius, long thickness) {
        require(thickness <= radius + 1, "Thickness exceeds solid fill");
        long total = 0, inner = radius - thickness;
        List<Long> levels = new ArrayList<>();
        for (long y = 0; y <= radius; y++) {
            long n = disk(radius * radius - y * y) - (inner < 0 ? 0 : disk(inner * inner - y * y));
            levels.add(n);
            total += n * (y == 0 ? 1 : 2);
        }
        return new Report().add("equator_up", "从赤道往上", levels).add("total", "全球总量", total);
    }

    static Report ellipseRows(long radius_x, long radius_z) {
        long a = radius_x * radius_x, b = radius_z * radius_z, total = 0;
        List<Long> widths = new ArrayList<>();
        for (int z = 0; z <= radius_z; z++) {
            long width = 2 * (long) Math.sqrt(a * (b - z * z) / b) + 1;
            total += z == 0 ? width : 2 * width;
            widths.add(width);
        }
        return new Report().add("center_out", "由中间到边缘", widths).add("floor", "铺满格数", total);
    }

    static Report pyramidLayers(long base, long inset) {
        long filled = 0, rims = 0;
        List<Long> sides = new ArrayList<>();
        for (long s = base; s > 0; s -= 2 * inset) {
            filled += s * s;
            rims += s == 1 ? 1 : 4 * s - 4;
            sides.add(s);
        }
        return new Report()
                .add("sides", "逐层边长", sides)
                .add("solid", "实心", filled)
                .add("rims_only", "只筑外圈", rims);
    }

    static Report archProfile(long span, long rise, long depth) {
        List<Long> ys = new ArrayList<>();
        long last = 0, blocks = 1;
        ys.add(0L);
        for (long x = 1; x <= span; x++) {
            long y = Math.round(4.0 * rise * x * (span - x) / (span * span));
            ys.add(y);
            blocks += Math.max(1, Math.abs(y - last));
            last = y;
        }
        return new Report().add("profile", "逐列高度", ys).add("blocks_with_bridges", "含补齐用量", blocks * depth);
    }

    static Report spiralStair(long radius, long rise) {
        long ring = 8 * radius, n = 2 * radius;
        List<List<Long>> row = new ArrayList<>();
        for (long i = 0; i < Math.min(rise, ring); i++) {
            long t = i % n - radius;
            row.add(
                    switch ((int) (i / n)) {
                        case 0 -> List.of(t, -radius);
                        case 1 -> List.of(radius, t);
                        case 2 -> List.of(-t, radius);
                        default -> List.of(-radius, -t);
                    });
        }
        return new Report()
                .add("first_turn", "首圈偏移", row)
                .add("steps_per_turn", "每圈步数", ring)
                .add("open_between_turns", "上下圈间空格", ring - 1)
                .add("complete_turns", "完整圈数", rise / ring);
    }

    static Report hipRoof(long width, long depth) {
        long rows = (Math.min(width, depth) - 1) / 2, cap = (width - 2 * rows) * (depth - 2 * rows);
        return new Report()
                .add("courses", "层数", rows + 1)
                .add("corners", "转角", 4 * rows)
                .add("straight", "直坡", width * depth - cap - 4 * rows)
                .add("ridge", "顶部", cap);
    }

    static Report pixelPolygon(long sides, long radius, long rotation) {
        List<List<Long>> vertices = new ArrayList<>();
        for (int i = 0; i < sides; i++) {
            double theta = Math.toRadians(rotation + 360.0 * i / sides);
            vertices.add(List.of(Math.round(radius * Math.sin(theta)), Math.round(-radius * Math.cos(theta))));
        }
        return new Report()
                .add("vertices", "顶点偏移", vertices)
                .add("unique", "不同顶点数", new HashSet<>(vertices).size())
                .add("ideal_side", "理想边长", round(2 * radius * Math.sin(Math.PI / sides)));
    }

    static Report checkerTiles(long width, long depth, long tile) {
        long a = striped(width, tile), b = striped(depth, tile), first = a * b + (width - a) * (depth - b);
        return new Report().add("first_color", "第一色", first).add("second_color", "第二色", width * depth - first);
    }

    static Report windowBays(long length, long height, long window, long glass_height, long gap, long edge) {
        require(height >= glass_height && length >= edge * 2 + window, "Window cannot fit");
        long count = (length - 2 * edge + gap) / (window + gap),
                sides = length - count * window - (count - 1) * gap,
                glass = count * window * glass_height;
        return new Report()
                .add("windows", "窗数", count)
                .add("left", "左侧", sides / 2)
                .add("right", "右侧", sides - sides / 2)
                .add("glass", "玻璃", glass)
                .add("wall", "墙体", length * height - glass);
    }

    static Report excavatePit(long width, long depth, long height) {
        long core = Math.max(0, width - 2) * Math.max(0, depth - 2) * (height - 1);
        return new Report()
                .add("excavation", "挖除", width * depth * height)
                .add("lining", "内衬", width * depth * height - core)
                .add("free_volume", "剩余空间", core);
    }
}
