---
name: vision
description: 看准星、快速扫视或变焦，查看可见区域、实体与前方风险，按位置查找、测距、对比两次画面。
tools: inspect_target, look, focus_object, recall_surroundings, search_scene, inspect_pixel, measure_scene, compare_scene
---
# 视觉取证

- “准星指着什么方块”用 inspect_target。单条射线只给第一个命中的方块和 capture，不识别实体，也不能代表整片视野。
- 需要新画面时用 look，保持站稳。lens=quick 适合马上看前方地面、附近危险和左右位置，最远 48 格。normal 适合看整体和远处。zoom 在相同视距内围绕准星重新密集采样，先请玩家瞄准需要放大的地方。
- view=annotated 标出部分区域和可见实体框，clean 适合看建筑配色与细节，spatial 适合看远近，text 只读几何信息。文字模型自动走纯文字。show_hits 只在玩家明确想看采样点时用。
- 所有画面均为服务器重建，读不到 HUD、客户端光影、聊天栏或皮肤细节。蓝色只表示未命中，灰色棋盘是未知。玻璃和水后的颜色仅作参考，区域、深度和测量以最前表面为准。空的实体列表不能证明周围安全。

## 追问同一画面

- 优先复用刚才的观察，避免重复等待。search_scene 按位置、材质或编号查找，inspect_pixel 查屏幕点，左上 (0,0)、中央 (500,500)、右下 (1000,1000)。区域重心可能不在实际命中表面上。
- measure_scene 用同一个 capture_id 和两个编号（如 #2、E1）测锚点距离。方块区域的首个采样方块中心与实体包围盒中心是估计位置，不能当作建筑总长或安全路径。
- compare_scene 对比最近两次主动扫视或观察，只报告重叠坐标和两次都可见的同一实体。如果要和上一次比，先获取一次新画面，再对比。两次都需在有效期内，后台观察不计入。
- focus_object 用 capture_id 和数字 id 核对 # 区域。显示粒子还需调试权限和当下无阻挡。编号不能跨画面复用；过期、转头或遮挡后重新观察，不猜旧对象。
- recall_surroundings 是可能已过时的环境观察。PASSABLE_LOCAL 只说明局部可以站立，不证明整条路通畅。DROP 是落差，HAZARD 是已检测危险，UNKNOWN 不能当作安全。
