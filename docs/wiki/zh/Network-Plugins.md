<!-- nav:top -->
<div align="right">

🌐 **简体中文** · [English](../en/Network-Plugins.md) · 📖 [README](../../../README.md) · 🏠 [Wiki 首页](Home.md)

</div>
<!-- /nav:top -->

# 跨版本互通、界面与语音

这 6 个可选适配器提供 10 个只读工具。典型场景包括为手机玩家调整操作说明、核对版本兼容范围，以及区分服务器权限与客户端设置。服务端不需要同时安装所有插件。

## 部署与授权

1. 在运行 PandaGPT 的同一台 Paper 后端安装相应插件并重启。只装在 Velocity 或 BungeeCord 代理层的插件，后端不能直接调用其 API。
2. 为需要此功能的玩家授予 `pandagpt.use` 和 `pandagpt.clientinfo`。后者默认限 OP。检查 `/pandaadmin integrations 玩家名` 中的可用项，再发起一次表中的提问。
3. 只想关闭部分适配时，将对应 ID 合并进现有的 `panda.integrations.disabled` 列表。下例关闭账号关联和 TAB 查询。只关闭技能时，在 `panda.agent.disabled_skills` 中使用同一 ID。改完执行 `/pandaadmin reload`。

```yaml
panda:
  integrations:
    disabled: [floodgate, tab]
```

工具仅用于玩家主动对话，不能指定其他玩家。每次调用都会核对玩家在线状态、本人身份、权限和插件实例。结果可能作为本轮工具证据发送给服主选择的模型。适配器不返回 IP、UUID、XUID、账号名、表单内容或音频。语音、账号和显示设置均不会被修改。

## 版本与桥接

| 插件名 / ID | 工具 | 玩家提问 | 结果与判读 |
|---|---|---|---|
| ViaVersion / `viaversion` | `via_client` | 我现在的协议版本和服务器一样吗？ | 本人连接的 Java 协议名与编号、服务端协议上下限。代理可能改写协议。一个协议可对应多个游戏补丁。 |
| ViaVersion / `viaversion` | `via_versions` | 这台服允许哪些 Java 版客户端跨版本进入？ | ViaVersion 报告的支持列表，已排除该插件屏蔽的协议。仍需满足白名单、登录和其他插件限制。 |
| Geyser-Spigot / `geyser` | `geyser_session` | 基岩版延迟多高？我是不是还有表单没关？ | 本地桥接会话、可用的毫秒延迟、基岩版协议号及表单开启状态。延迟是单次样本。 |
| Geyser-Spigot / `geyser` | `geyser_versions` | 手机端能用哪些版本？桥接到哪个 Java 版本？ | `bedrock` 为基岩版清单，`java_target` 为桥接目标版本。两者编号体系不同。 |
| ProtocolLib / `protocollib` | `protocol_diagnostics` | 服务端实际是什么版本？我的协议读数正常吗？ | 当前服务器的 Minecraft 版本与此连接的协议号。若 `protocol_known=false`，不要推断版本。不会采集网络包。 |

除两份版本清单外，工具参数均为空对象 `{}`。清单接受可选参数 `protocol`，范围为 1 至 1,000,000 的整数。例如查询 Java 协议号 767 时用 `via_versions({"protocol":767})`。该参数不是游戏版本字符串。两份清单分别最多检查 256 项，先按给定协议号精确过滤，再按编号降序返回最多 32 项。`partial=true` 表示还有未检查或未列出的项，此时空结果不能证明该协议被禁用。

## 操作习惯、显示与语音

| 插件名 / ID | 工具 | 玩家提问 | 结果与判读 |
|---|---|---|---|
| floodgate / `floodgate` | `floodgate_controls` | 我在用触屏还是手柄？按我的操作方式教我。 | `input_mode` 和 `ui_profile` 是玩家上报的输入方式及界面布局。不能据此推断自定义按键。 |
| floodgate / `floodgate` | `floodgate_link` | 我这个账号关联成功了吗？ | 本次会话的 `linked` 和 `from_proxy` 标记。没有账号标识，不会执行绑定。 |
| TAB / `tab` | `tab_visibility` | 计分板怎么不见了？Boss 栏开着吗？ | 先看管理器是否存在，再查个人开关与活动侧栏。没有管理器时，省略对应个人状态。 |
| TAB / `tab` | `tab_group` | TAB 把我放在哪个显示组？是不是临时的？ | 显示组及临时覆盖标记。显示组不代表权限组。 |
| voicechat / `voicechat` | `voicechat_access` | 为什么我能听见语音却不能发言或入组？ | 核对 Simple Voice Chat 的 Bukkit 服务，以及 `voicechat.listen`、`voicechat.speak`、`voicechat.groups` 三项权限。不会注册音频监听或测试语音连接。 |

## 故障定位

- **没有本地会话。** `local_geyser_session=false` 或 `local_floodgate_session=false` 只说明该插件在本机没有找到本人会话。先确认桥接部署位置，再确认玩家已完成登录。不能直接解释为 Java 版、账号未绑定或权限不足。
- **只能看到权限，看不到语音连接。** 当前 Bukkit 服务只提供注册入口，适配器检查其归属与玩家的[官方权限节点](https://dev.modrepo.de/minecraft/voicechat/wiki/permissions)。权限已开启时，下一步应查看客户端模组、连接图标和音量设置。
- **TAB 返回 `loaded=false`。** 玩家档案尚未就绪，过一会儿再查。若有管理器但无活动侧栏，则还应核对本服的世界规则与显示条件。
- **插件已安装但工具不可用。** 核对插件名、启用状态、适配 ID、权限与当次重载日志。插件实例被替换、方法签名不符或服务未注册时，适配器拒绝读取。安装或更换插件后需要重启并重新检测。

## 兼容性依据

下表锁定开发核验时的上游源码。加载时逐项验证公开方法与返回类型。单元测试以本地接口替身覆盖授权、读取和失败分支。尚未在安装所有插件的真实服务器上联调。

| 上游接口 | 核对内容 |
|---|---|
| [ViaVersion 5 · 8698116](https://github.com/ViaVersion/ViaVersion/blob/8698116e2391d09f25da7dcfaf2cf4d37d5c6aaf/api/src/main/java/com/viaversion/viaversion/api/ViaAPI.java) | [当前玩家协议](https://github.com/ViaVersion/ViaVersion/wiki/Basic-API-usage) 与经过屏蔽过滤的协议清单 |
| [Geyser API · a941596](https://github.com/GeyserMC/Geyser/blob/a941596eb55ef2de5dba6ad9eacebc8e9d8a1ec8/api/src/main/java/org/geysermc/geyser/api/GeyserApi.java) | [本地会话查询](https://geysermc.org/wiki/geyser/getting-started-with-the-api/) 和版本清单，要求含 `hasFormOpen()` 的接口（自 2.8.0 引入） |
| [Floodgate API · 822957f](https://github.com/GeyserMC/Floodgate/blob/822957f856c8321a8dd53c6a2902db9b17286a31/api/src/main/java/org/geysermc/floodgate/api/player/FloodgatePlayer.java) | 公开的玩家输入、界面和关联状态 |
| [TAB API · 399eb4f](https://github.com/NEZNAMY/TAB/blob/399eb4f4178d1fcd52ae08457fe03222c38f52a8/api/src/main/java/me/neznamy/tab/api/TabAPI.java) | 已加载的玩家、计分板和 Boss 栏管理器 |
| [ProtocolLib · 239f6b4](https://github.com/dmulloy2/ProtocolLib/blob/239f6b4ce3d1bfb4092c3cc2dce01bf095109ed7/src/main/java/com/comphenix/protocol/ProtocolManager.java) | 当前协议及服务器 Minecraft 版本读取 |
| [Simple Voice Chat · 91050dd](https://github.com/henkelmax/simple-voice-chat/blob/91050dd4bbed457e969f67cfb4535967a75067cc/api/src/main/java/de/maxhenkel/voicechat/api/BukkitVoicechatService.java) | Bukkit 服务注册签名与[权限定义](https://github.com/henkelmax/simple-voice-chat/blob/91050dd4bbed457e969f67cfb4535967a75067cc/bukkit/src/main/resources/plugin.yml) |

[返回插件集成](Plugin-Integrations.md) · [权限与管理](Permissions-and-Admin.md)
