---
name: site-layout
description: 选址与放样，纯计算和规划，参数可追问
tools: plot_chunks, grid_snap, rotate_offset, mirror_build, laser_angles, bearing_intersection, grade_profile, diagonal_path, road_crossing, bridge_piers, square_check
keywords: 放样,等分,转向,对角线,建筑朝向,配准,视角,chunk area,triangulate
---
# 选址与放样

全部为估算。先确认尺寸、单位、端点、价格与时间假设，缺关键参数时追问。不要声称查看了世界或完成任何操作。

- plot_chunks · 区块覆盖。区块坐标向下取整，边界两端都计入。
- grid_snap · 网格对齐。给出左右两条候选轴和最近的调整量，等距取小值。
- rotate_offset · 图纸旋转。以原点为轴，X 正向为东，Z 正向为南。
- mirror_build · 镜像复制。编号 0 为 X 不变，1 为 Z 不变，2 为正对角线，3 为负对角线。
- laser_angles · 视角校准。直接上下看时水平角不唯一。坐标差从眼睛计算。
- bearing_intersection · 两线交会。用水平角猜测交点，夹角太小会拒绝。只做几何估算，未定位真实结构。
- grade_profile · 坡道标高。列表含起点。每步最大一格，取整可能导致相邻平台长度相差一格。
- diagonal_path · 像素斜线。按长轴逐格取整，含首尾。对角线角接触，铺路时可能要加宽。
- road_crossing · 直角道路并集。假定两路完全横穿对方，交叉部分只铺一次。
- bridge_piers · 桥墩布点。两端都设墩。长桥显示前 48 个位置，总数按全长计算。
- square_check · 矩形验方。对角线与容差用百分之一格。两条对角线都要达标，无法代替现场验角。
