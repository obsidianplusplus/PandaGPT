<!-- nav:top -->
<div align="right">

🌐 **简体中文** · [English](../en/Field-Engineering.md) · 📖 [README](../../../README.md) · 🏠 [Wiki 首页](Home.md)

</div>
<!-- /nav:top -->

# 现场勘察与工程计算

在聊天里输入 `panda 半径 10 的半球穹顶每层要多少方块？如果从 Y=310 开始，高度够吗？` Panda 可以先算出包含赤道的 **11 层、581 块**，再按当前世界的建造上限检查顶点 Y=320。若该世界最高可放置的方块在 Y=319，赤道至多放在 Y=309。这个结果只回答高度问题，施工前仍需检查空间和领地权限。

## 使用条件

- 以下 17 个工具全部只读。玩家可用默认称呼 `panda` 加表中的问题直接提问。工具 ID 和 JSON 参数供服主核对调用，聊天中不必填写。
- `field-survey` 和 `orienteering` 共 9 项，读取当前世界或玩家位置，要求 `panda.environment_awareness.enabled: true`。`construction` 和 `circuits` 共 8 项，仅根据输入计算，无需环境读取。检查 `panda.agent.disabled_skills` 是否关闭了相关技能，调整后执行 `/pandaadmin reload`。
- 数值参数均为整数，表中范围含两端。未标明可选或默认值的参数必填。所有绝对 `x`、`z` 参数范围均为 −30,000,000 至 30,000,000，每次需成对提供。当前世界的坐标不会自动换算到其他维度。
- 这些工具不加载远端区块、不放置方块、不传送。方块数按建造时实际摆放的件数统计，不含工作台配方余料、损耗、支架或装饰。

## 现场勘察 · `field-survey`

| 工具 | 参数 | 可以这样问 |
| --- | --- | --- |
| `dimension_traits` | 无 | 这个维度能用床或重生锚吗？ |
| `border_clearance` | `x`、`z` 可一起省略，默认玩家精确位置 | 离世界边界最近还有多远？ |
| `altitude_range` | `height` 1–4,096，默认 1。`base_y` −100,000 至 100,000，默认脚下方块的 Y | 从脚下往上搭 80 格会超过建造高度吗？ |
| `daylight_window` | 无 | 离白天结束还有多久？ |
| `local_climate` | 无 | 我脚下的温湿度和天空光是多少？ |

### 建造前的三项检查

1. **维度。** `dimension_traits` 读取环境类型、床和重生锚规则、睡眠人数百分比、时间是否固定、维度顶面、天空光、坐标缩放、PvP 游戏规则及逻辑高度。世界规则可能被区域插件覆盖。`logical_height` 也不能用来判断建筑顶点是否合法。
2. **水平边界。** `border_clearance` 传入方块坐标时检查中心点 `(x + 0.5, z + 0.5)`。以边界中心为原点，`edge_clearance = 边长 / 2 − max(abs(Δx), abs(Δz))`。正值表示仍在内部，0 表示压线，负值表示越界。`closest_or_exceeded` 在两轴相等时优先报告 X 轴方向。`warning_distance` 是配置的警告距离。`world` 与可选的 `personal_display` 分别表示世界边界与个人显示边界，检查大建筑时应分别核对四角。
3. **垂直范围。** 底层算第 1 层，`top_inclusive = base_y + height − 1`。若起点和顶点都落在 `min_build_y` 到 `max_build_y` 之间，`fits_vertical_bounds` 为真。上限等于 Paper 的 `getMaxHeight() − 1`。`available_above_base_including_base` 包含底层，底层越界时为 0。

### 时间与光照

`daylight_window` 将世界时间对 24,000 取非负余数。工具将 0–11,999 归为白天，12,000–12,999 归为日落，13,000–22,999 归为夜晚，23,000–23,999 归为日出。`ticks_until_day`、`ticks_until_sunset`、`ticks_until_night`、`ticks_until_sunrise` 都指向**下一次**切换。例如恰好在 12,000 刻，距离下一次日落为 24,000 游戏刻，距离入夜为 1,000 游戏刻。时间固定、时间推进关闭或无法确认时，`countdown_available=false`。睡觉、调时和服务器卡顿都会影响现实等待时长。参阅 [Minecraft Wiki 昼夜更替](https://minecraft.wiki/w/Daylight_cycle)。

`local_climate` 分开报告温度、湿度、`sky_light` 与 `block_light`，并区分世界风雨 `world_storm` 和个人天气覆盖 `personal_override`。只读取玩家脚部所在方块，要求 Y 有效，区块已加载且已发送给玩家。刚传送后遇到 `Current block is outside sampled bounds.`，可在有效高度等区块发送完成后重试。单点光照和气候不足以判断整片区域是否会刷怪或下雪。

## 定向与坐标 · `orienteering`

| 工具 | 参数 | 可以这样问 |
| --- | --- | --- |
| `compass_bearing` | 无 | 指南针指向哪里，我该往哪边转？ |
| `chunk_layout` | `x`、`z` 可一起省略，默认玩家所在方块 | 脚下这个区块的四条边在哪里？ |
| `local_offset` | `forward` 和 `right` 均为 −30,000 至 30,000，`right` 默认 0。`up` −4,096 至 4,096，默认 0 | 从这里向前 10 格再往右 4 格是什么坐标？ |
| `travel_waypoints` | 目标 `x`、`z`。段长 `interval` 1–100,000 格。`offset` 0–100,000,000，默认 0 | 去 X800 Z-300，每隔最多 100 格列一个路标。 |

- **转向。** `compass_bearing` 使用 Bukkit 为玩家设置的同世界指南针目标，不读取手持物品、磁石或追溯指针。目标角为 `atan2(−Δx, Δz)` 换算成度。`turn_right_degrees_signed` 正值向右，负值向左。水平距离小于 0.01 格时只返回 `at_target_xz=true`。没有同世界目标时提示 `No same-world compass target.`。
- **负坐标。** `chunk_layout` 对 X、Z 分别向下取整除以 16 求区块坐标，对 16 取非负余数求区块内坐标，向下取整除以 512 求区域坐标。X=−1 属于区块 −1，区块内 X=15，边界为 −16 到 −1。`at_current_y_section` 始终取玩家当前方块 Y 除以 16 后向下取整。
- **相对位置。** `local_offset` 只用水平朝向 α，忽略抬头或低头。设前进、右移、升高分别为 f、r、u，α 换算成弧度后，`x′ = x − f sin α − r cos α`，`z′ = z + f cos α − r sin α`，`y′ = y + u`。`xyz` 保留精确位置，`block_xyz` 按各轴向下取整。朝南时向前 10 格、向右 4 格，X 减 4，Z 加 10。
- **分段。** `travel_waypoints` 从当前精确位置到目标 X/Z 等分直线，`legs = ceil(水平距离 / interval)`。每段终点再用 Java `Math.round` 取整，取整后的间距可能略超设定值。每页最多 16 个点，不含起点，最后一页包含终点。已经到达时返回空列表。`terrain_checked=false`，出发前仍需确认河谷、岩浆及边界。

例如从 (0, 0) 前往 (1,800, 0)，使用 `{"x":1800,"z":0,"interval":100}` 共得 18 段。首批到 X=1,600，`next_offset=16`。保持原地，用相同参数并增加 `"offset":16` 可取到余下两点。遇到 `next_offset=-1` 即结束。移动后起点会重新计算，此时应从 `offset=0` 开始。

玩家位置、边界、世界规则与方块读取接口见 [Paper 26.3 API](https://jd.papermc.io/paper/26.3/)。

## 建筑与农田 · `construction`

| 工具 | 参数 | 可以这样问 |
| --- | --- | --- |
| `circle_plan` | `radius` 1–64。`thickness` 1 至半径加 1，默认 1 | 半径 12 的圆环每排怎么摆？ |
| `dome_layers` | `radius` 1–48。`thickness` 1 至半径加 1，默认 1 | 半径 10 的半球穹顶每层要多少方块？ |
| `gable_roof` | `width` 2–10,000，`length` 1–10,000。`overhang` 0–16，默认 0 | 宽 9 长 15 的双坡屋顶要用多少楼梯？ |
| `stair_layout` | `rise` 1–4,096。`width` 1–4,096，默认 1。`landing_every` 0–4,096，默认 0。`available_run` 可选，1–1,000,000 | 上升 18 格，宽 3 的楼梯每 6 阶加平台要多长？ |
| `irrigation_grid` | `width`、`depth` 各 1–512 | 23 乘 16 的农田水源放在哪里？ |

### 圆环与穹顶

取中心方块为原点，半径 r、厚度 t，直径为 `2r + 1`。圆按 `d² = x² + z²`、上半球按 `d² = x² + y² + z²` 且 `y ≥ 0` 选格。保留 `d² ≤ r²` 的点。若 `t ≤ r`，再挖去 `d² ≤ (r − t)²` 的点。设 `t = r + 1` 得实心图形。

- 半径 12、厚度 1 的圆环直径 25，共 **64 块**。`rows_abs_z_min_abs_x_max_abs_x` 每条记录依次是 Z 绝对值、X 绝对值下限与上限。`[10,5,6]` 表示 Z=±10 的两排都要放 X=−6、−5、5、6。镜像时轴上的格只计一次。
- 半径 10、厚度 1 的穹顶，`layers_bottom_up` 从赤道到顶点依次为 `[64,56,52,68,48,64,52,60,56,60,1]`。总计 **581 块**，不另加封底圆盘。整数格点会使相邻层用量有起伏。

### 屋顶、台阶与灌溉

- **45° 双坡屋顶。** 四边等宽挑檐 e，实际跨度 `W = width + 2e`，沿屋脊长度 `L = length + 2e`。每坡楼梯数为 `floor(W / 2) × L`。奇数跨度另铺一排 L 个完整方块为屋脊，偶数跨度无此排。9 × 15、无挑檐需 **120 个楼梯和 15 个屋脊方块**，不含山墙。
- **直楼梯。** 每阶升 1 格。上升 n 格，每 k 阶加一排平台，平台行数为 `floor((n − 1) / k)`，k=0 时为 0，顶层不再加平台。`run` 等于上升格数加平台行数，提供 `available_run` 时才返回 `fits`。上升 18 格、宽 3 格、每 6 阶加平台，需 **20 排、54 个楼梯和 6 个平台方块**。
- **平地灌溉。** 从田角 (0, 0) 沿 X 和 Z 正向分成每段至多 9 格的区段，每段取 `起点 + floor((段长 − 1) / 2)`。将两轴水源偏移数组**两两组合**。23 × 16 的田，X 取 `[4,13,20]`，Z 取 `[4,12]`，共 **6 个同层水源和 362 个种植位**。这个布局假定正常灌溉，无结冰或蒸发，未扣除走道。参阅 [Minecraft Wiki 耕地](https://minecraft.wiki/w/Farmland)。

## 红石计算 · `circuits`

| 工具 | 参数 | 可以这样问 |
| --- | --- | --- |
| `repeater_delay` | `redstone_ticks` 1–1,000,000 | 红石电路要延迟 17 个红石刻，中继器怎么调？ |
| `signal_reach` | `dust` 1–1,000,000。`first_power` 1–15，默认 15 | 要让 40 格红石粉末端有信号，中间要几个中继器？ |
| `comparator_output` | `rear`、`left`、`right` 各 0–15，左右输入默认 0 | 比较器后面信号 12，侧面 5，比较和减法各输出多少？ |

1. **纯延迟链。** 目标为 t 个红石刻时，至少需要 `ceil(t / 4)` 个中继器，先放 `floor(t / 4)` 个四档中继器，余数非零时再放 1 个调到余数对应的档位。17 红石刻 = 4 + 4 + 4 + 4 + 1，共 **5 个中继器、34 游戏刻**。20 TPS 时约 1.7 秒，其他元件的延迟需另计。参阅 [Minecraft Wiki 中继器](https://minecraft.wiki/w/Repeater)。
2. **直线供电。** d 为红石粉总数，p 为第一格粉的实际强度。无中继器时末端为 `max(0, p − d + 1)`。为保持末端有信号，至少插入 `ceil(max(0, d − p) / 15)` 个中继器。d=40、p=15，可按 15 粉、1 中继器、15 粉、1 中继器、10 粉排列，**共占 42 格**。中继器占额外位置且会引入延迟。参阅 [Minecraft Wiki 红石粉](https://minecraft.wiki/w/Redstone_Dust)。
3. **比较器稳态输出。** 取侧输入 `s = max(left, right)`。比较模式在 `rear ≥ s` 时输出 rear，否则为 0。减法模式输出 `max(0, rear − s)`。后方 12、左侧 5、右侧 0 时，分别为 **12 和 7**。参阅 [Minecraft Wiki 红石比较器](https://minecraft.wiki/w/Redstone_Comparator)。

红石工具按给定输入独立计算。线路分支、锁定、邻接供电、元件更新顺序及短脉冲行为都需要在实际电路中验证。

[工具目录](Agent-and-Tools.md) · [技能与提示词](Skills-and-Prompts.md) · [配置](Configuration.md)
