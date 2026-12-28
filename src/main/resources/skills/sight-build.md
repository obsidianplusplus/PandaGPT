---
name: sight-build
description: 施工、支撑与材质检查，实时准星单目标核查
tools: mining_fit, push_reaction, mount_faces, collision_fit, block_lighting, water_state, scaffold_reach, stair_joint, slab_pair, door_hinge, wall_posts, snow_depth
keywords: 硬度,挖掘速度,支撑,碰撞,楼梯方向,脚手架,门朝向,含水,scaffold,hinge
---
# 施工、支撑与材质检查

请玩家将准星对准八格内目标。只在本次读数适用时引用，查询失败请说明现场条件，不推测容器内容或隐藏状态。

- mining_fit · 核对方块是否要求正确工具、主手是否适合、在当前条件下的名义破坏刻数。保护和实际掉落未知
- push_reaction · 读取方块自身移动反应和可替换性，未模拟整条推动链或世界限制
- mount_faces · 对六个面分别测试完整、中心和刚性支撑，不代替具体放置规则
- collision_fit · 返回局部碰撞盒数量、最高点和可穿过标记。复杂形状仅列前八个盒子
- block_lighting · 对比发光值、天空光、方块光和总光照，不作为刷怪判定
- water_state · 命中首个流体表面或方块，液体等级零为源。区分下落、流动与含水
- scaffold_reach · 读取距离与最大距离，计算达到上限前的余量。新增支点会改变结果
- stair_joint · 读取朝向、上半或下半、转角形状与含水标志
- slab_pair · 区分上下半块与双层，输出是否还有半格。未检查玩家材料
- door_hinge · 读取铰链侧、朝向、上下半部、开关和当下供电。无法确定最后操作者
- wall_posts · 读取四面高低连接及中心柱，不预言邻格修改后的形状
- snow_depth · 当前层数、上限、层数缺口和标称可见高度，不等于碰撞高度
