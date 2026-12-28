---
name: shape-studio
description: 立体建筑与图形放样，纯计算和规划，参数可追问
tools: cylinder_shell, sphere_shell, ellipse_rows, pyramid_layers, arch_profile, spiral_stair, hip_roof, pixel_polygon, checker_tiles, window_bays, excavate_pit
keywords: 圆柱,球体,椭圆,金字塔,拱桥,螺旋,凉亭,塔楼,sphere,cylinder,ellipse
---
# 立体建筑与图形放样

全部为估算。先确认尺寸、单位、端点、价格与时间假设，缺关键参数时追问。不要声称查看了世界或完成任何操作。

- cylinder_shell · 圆筒墙体。外圈含边界，内圈半径等于外半径减壁厚，盖板只补空心处。
- sphere_shell · 整球壳体。给出赤道到顶部的每层块数，下半镜像但不重复赤道。厚度为半径加一时实心。
- ellipse_rows · 椭圆行宽。按整数点是否落在椭圆内判定。以中心行为首项向两边镜像。
- pyramid_layers · 金字塔分层。每层为正方形。空心只数该层外圈，内收较宽时可能不连续。
- arch_profile · 抛物拱线。按抛物线公式取整，当前列向前一列高度补齐大于一格的落差。
- spiral_stair · 方形螺旋梯。从西北角出发沿边顺时针，每格升一格。只显示第一圈 XZ，后续按圈重复。
- hip_roof · 四坡屋顶。每层向内缩一格，最短边不超过两格就封顶。只数放置位置。
- pixel_polygon · 正多边形顶点。坐标按格取整，太小的半径可能使顶点重合，会给出唯一点数。
- checker_tiles · 双色格纹。从左上角用第一色，边缘剩余格也计入。
- window_bays · 窗洞排版。横向居中排一层窗，奇数余量多的一格归右端，不计窗框装饰。
- excavate_pit · 基坑土方。衬层放在已挖空空间内，井口开放。未检查地形和实际可采材料。
