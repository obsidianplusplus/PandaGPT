package cn.panda.pandagpt.agent.tools;

import static cn.panda.pandagpt.agent.tools.ProjectTools.*;

import java.util.*;

final class SiteLayoutPlans {
    private SiteLayoutPlans() {}

    static List<Plan> list() {
        return List.of(
                plan(
                        "plot_chunks",
                        "区块覆盖",
                        "Count inclusive chunks touched by a rectangular XZ footprint, including negatives",
                        v -> plotChunks(v[0], v[1], v[2], v[3]),
                        new Input("x1", "起点X", -30000000, 30000000, -17),
                        new Input("z1", "起点Z", -30000000, 30000000, -2),
                        new Input("x2", "终点X", -30000000, 30000000, 17),
                        new Input("z2", "终点Z", -30000000, 30000000, 35)),
                plan(
                        "grid_snap",
                        "网格对齐",
                        "Snap a coordinate to the nearest point of a grid with custom origin, ties toward lower",
                        v -> gridSnap(v[0], v[1], v[2]),
                        new Input("coordinate", "当前坐标", -30000000, 30000000, -31),
                        new Input("origin", "网格原点", -30000000, 30000000, 3),
                        new Input("spacing", "间距", 1, 10000, 16)),
                plan(
                        "rotate_offset",
                        "图纸旋转",
                        "Rotate an XZ offset clockwise on a north-up map by quarter turns",
                        v -> rotateOffset(v[0], v[1], v[2]),
                        new Input("dx", "东向偏移", -30000000, 30000000, 12),
                        new Input("dz", "南向偏移", -30000000, 30000000, -4),
                        new Input("turns", "顺时针直角数", 0, 3, 1)),
                plan(
                        "mirror_build",
                        "镜像复制",
                        "Mirror an XZ point across an axis-aligned or diagonal line through a pivot",
                        v -> mirrorBuild(v[0], v[1], v[2], v[3], v[4]),
                        new Input("x", "坐标X", -30000000, 30000000, 9),
                        new Input("z", "坐标Z", -30000000, 30000000, 12),
                        new Input("pivot_x", "轴心X", -30000000, 30000000, 2),
                        new Input("pivot_z", "轴心Z", -30000000, 30000000, 4),
                        new Input("axis", "镜轴编号", 0, 3, 2)),
                plan(
                        "laser_angles",
                        "视角校准",
                        "Calculate Minecraft yaw and pitch for a relative XYZ displacement measured from the eyes",
                        v -> laserAngles(v[0], v[1], v[2]),
                        new Input("dx", "向东", -30000000, 30000000, 24),
                        new Input("dy", "向上", -30000000, 30000000, 8),
                        new Input("dz", "向南", -30000000, 30000000, -16)),
                plan(
                        "bearing_intersection",
                        "两线交会",
                        "Intersect two forward Minecraft yaw rays to estimate XZ. Reject near-parallel and behind-origin results",
                        v -> bearingIntersection(v[0], v[1], v[2], v[3], v[4], v[5]),
                        new Input("x1", "第一点X", -30000000, 30000000, 0),
                        new Input("z1", "第一点Z", -30000000, 30000000, 0),
                        new Input("yaw1", "第一水平角", -360, 360, -45),
                        new Input("x2", "第二点X", -30000000, 30000000, 100),
                        new Input("z2", "第二点Z", -30000000, 30000000, 0),
                        new Input("yaw2", "第二水平角", -360, 360, 45)),
                plan(
                        "grade_profile",
                        "坡道标高",
                        "Distribute a signed elevation change over a run using evenly rounded cumulative heights",
                        v -> gradeProfile(v[0], v[1]),
                        new Input("run", "水平距离", 1, 96, 24),
                        new Input("rise", "高差", -96, 96, 7)),
                plan(
                        "diagonal_path",
                        "像素斜线",
                        "Generate a connected 8-neighbor raster line from origin to relative XZ",
                        v -> diagonalPath(v[0], v[1]),
                        new Input("dx", "向东", -64, 64, 17),
                        new Input("dz", "向南", -64, 64, 6)),
                plan(
                        "road_crossing",
                        "直角道路并集",
                        "Count two perpendicular rectangular road strips with one full overlap and no end caps",
                        v -> roadCrossing(v[0], v[1], v[2], v[3]),
                        new Input("length_a", "甲路长度", 1, 10000, 61),
                        new Input("width_a", "甲路宽度", 1, 10000, 5),
                        new Input("length_b", "乙路长度", 1, 10000, 44),
                        new Input("width_b", "乙路宽度", 1, 10000, 3)),
                plan(
                        "bridge_piers",
                        "桥墩布点",
                        "Place end supports and evenly distribute bridge piers under a maximum clear center span",
                        v -> bridgePiers(v[0], v[1], v[2], v[3]),
                        new Input("span", "桥端间距", 1, 10000, 73),
                        new Input("gap", "最大柱距", 1, 10000, 12),
                        new Input("width", "每墩截面格数", 1, 10000, 4),
                        new Input("height", "平均墩高", 1, 10000, 8)),
                plan(
                        "square_check",
                        "矩形验方",
                        "Check whether two measured diagonals are consistent with a rectangular plan within a given tolerance in hundredths of a block",
                        v -> squareCheck(v[0], v[1], v[2], v[3], v[4]),
                        new Input("width", "宽度", 1, 10000, 30),
                        new Input("depth", "进深", 1, 10000, 40),
                        new Input("diag_a", "对角线甲百分格", 1, 2000000, 5000),
                        new Input("diag_b", "对角线乙百分格", 1, 2000000, 4970),
                        new Input("tolerance", "容差百分格", 0, 10000, 10)));
    }

    static Report plotChunks(long x1, long z1, long x2, long z2) {
        long w = Math.abs((x1 >> 4) - (x2 >> 4)) + 1, d = Math.abs((z1 >> 4) - (z2 >> 4)) + 1;
        return new Report()
                .add("chunks_x", "横向区块", w)
                .add("chunks_z", "纵向区块", d)
                .add("chunks_total", "总区块", w * d)
                .add("unused_columns", "覆盖区内额外方块列", w * d * 256 - (Math.abs(x1 - x2) + 1) * (Math.abs(z1 - z2) + 1));
    }

    static Report gridSnap(long coordinate, long origin, long spacing) {
        long lo = origin + Math.floorDiv(coordinate - origin, spacing) * spacing,
                hi = lo + spacing,
                closest = coordinate - lo <= hi - coordinate ? lo : hi;
        return new Report()
                .add("lower", "较低轴", lo)
                .add("next", "下一轴", hi)
                .add("nearest", "最近轴", closest)
                .add("move", "调整格数", closest - coordinate);
    }

    static Report rotateOffset(long dx, long dz, long turns) {
        for (int i = 0; i < turns; i++) {
            long old = dx;
            dx = -dz;
            dz = old;
        }
        return new Report().add("east", "向东", dx).add("south", "向南", dz);
    }

    static Report mirrorBuild(long x, long z, long pivot_x, long pivot_z, long axis) {
        long a = x - pivot_x, b = z - pivot_z;
        return new Report()
                .add(
                        "x",
                        "镜像X",
                        pivot_x
                                + switch ((int) axis) {
                                    case 0 -> a;
                                    case 1 -> -a;
                                    case 2 -> b;
                                    default -> -b;
                                })
                .add(
                        "z",
                        "镜像Z",
                        pivot_z
                                + switch ((int) axis) {
                                    case 0 -> -b;
                                    case 1 -> b;
                                    case 2 -> a;
                                    default -> -a;
                                });
    }

    static Report laserAngles(long dx, long dy, long dz) {
        double h = Math.hypot(dx, dz);
        require(h > 0 || dy != 0, "Choose a different point");
        return new Report()
                .add("yaw", "水平角", h == 0 ? "any" : round(Math.toDegrees(Math.atan2(-dx, dz))))
                .add("pitch", "俯仰角", round(-Math.toDegrees(Math.atan2(dy, h))))
                .add("distance", "直线距离", round(Math.hypot(h, dy)));
    }

    static Report bearingIntersection(long x1, long z1, long yaw1, long x2, long z2, long yaw2) {
        double a = Math.toRadians(yaw1),
                b = Math.toRadians(yaw2),
                u = -Math.sin(a),
                v = Math.cos(a),
                m = -Math.sin(b),
                n = Math.cos(b),
                den = u * n - v * m;
        require(Math.abs(den) > .05, "Bearings too close to parallel");
        double t = ((x2 - x1) * n - (z2 - z1) * m) / den, s = ((x2 - x1) * v - (z2 - z1) * u) / den;
        require(t > 0 && s > 0, "No intersection ahead of both observers");
        return new Report()
                .add("x", "交点X", round(x1 + t * u))
                .add("z", "交点Z", round(z1 + t * v))
                .add("first_range", "距第一点", round(t))
                .add("second_range", "距第二点", round(s));
    }

    static Report gradeProfile(long run, long rise) {
        require(Math.abs(rise) <= run, "Rise cannot exceed run");
        List<Long> heights = new ArrayList<>();
        for (int i = 0; i <= run; i++) heights.add(Math.round(i * rise / (double) run));
        return new Report().add("relative_y", "相对标高", heights).add("level_steps", "平走步数", run - Math.abs(rise));
    }

    static Report diagonalPath(long dx, long dz) {
        long n = Math.max(Math.abs(dx), Math.abs(dz));
        require(n > 0, "Empty segment");
        List<List<Long>> points = new ArrayList<>();
        for (long i = 0; i <= n; i++)
            points.add(List.of(Math.round(i * dx / (double) n), Math.round(i * dz / (double) n)));
        return new Report()
                .add("offsets", "路径偏移", points)
                .add("positions", "总格数", n + 1)
                .add("diagonal_steps", "对角步数", Math.min(Math.abs(dx), Math.abs(dz)));
    }

    static Report roadCrossing(long length_a, long width_a, long length_b, long width_b) {
        require(length_a >= width_b && length_b >= width_a, "Incomplete crossing");
        long overlap = width_a * width_b;
        return new Report()
                .add("shared", "重叠格数", overlap)
                .add("surface", "路面格数", length_a * width_a + length_b * width_b - overlap);
    }

    static Report bridgePiers(long span, long gap, long width, long height) {
        long gaps = ceil(span, gap);
        List<Long> positions = new ArrayList<>();
        for (int i = 0; i <= Math.min(47, gaps); i++) positions.add(Math.round(i * span / (double) gaps));
        return new Report()
                .add("support_count", "墩总数", gaps + 1)
                .add("first_48_offsets", "前48个位置", positions)
                .add("blocks", "墩用料", (gaps + 1) * width * height);
    }

    static Report squareCheck(long width, long depth, long diag_a, long diag_b, long tolerance) {
        double wanted = Math.hypot(width, depth),
                error = Math.max(Math.abs(diag_a / 100.0 - wanted), Math.abs(diag_b / 100.0 - wanted));
        return new Report()
                .add("expected", "理论长度", round(wanted))
                .add("max_error", "最大误差", round(error))
                .add("within_tolerance", "是否达标", error <= tolerance / 100.0 + 1e-9);
    }
}
