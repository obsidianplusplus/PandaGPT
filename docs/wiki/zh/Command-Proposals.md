<!-- nav:top -->
<div align="right">

🌐 **简体中文** · [English](../en/Command-Proposals.md) · 📖 [README](../../../README.md) · 🏠 [Wiki 首页](Home.md)

</div>
<!-- /nav:top -->

# ⚡ 命令提案

**Panda 不会执行回复中出现的 `/命令`。** 当玩家明确要求执行命令时，智能体可以调用 `propose_command` 发起提案。玩家确认后，服务器才会以该玩家的身份派发命令。

例如，服主已允许 `spawn` 且玩家有权使用该命令时，聊天中可能出现以下对话。

```text
<Steve> panda 帮我传送回出生点
[Panda] 以下为待确认动作，尚未执行
        /spawn
        [点击确认执行] [取消] 60 秒内可回复“panda 执行吧”或“panda 算了”。
<Steve> panda 会扣钱吗？
```

玩家可以先追问费用或目的地。普通追问不会取消提案，也不会重置倒计时。只有通过校验的新提案才会替换旧提案。旧按钮和旧提案的确认回复不能批准新提案。

## 确认或取消

- 点击按钮可直接确认或取消。聊天回复请使用按钮旁显示的触发词，例如 `panda 执行吧`、`panda 算了`。在主动开启的连续对话窗口内可以省略触发词。
- 智能体通过 `respond_to_pending_action` 处理明确答复。服务器会核对玩家本人、提案版本和本轮完整原话，每回合最多处理一次。问句、带条件的同意和含糊回复都不能授权。例如“如果免费就执行吧”不会派发命令。
- 确认和取消都要在有效期内完成。时间紧或聊天回复未识别时，请使用按钮。超时后需要重新提案。

```mermaid
flowchart LR
    A["玩家要求执行命令"] --> B["propose_command"]
    B --> C{"开关、命令根、语法和权限检查"}
    C -->|拒绝| X["不创建新提案"]
    C -->|通过| D["显示待确认命令和按钮"]
    D -->|追问| D
    D -->|点击确认| E["逐条检查权限并派发"]
    D -->|聊天确认| F["核对原话和提案版本"]
    F -->|通过| E
    D -->|超时或取消| Y["作废"]
```

## 启用条件

默认关闭命令执行，允许列表中只有 `help`。只需介绍命令用法时，保持 `allow_execution: false`，并开启命令感知以供 `list_server_commands` 查询。若要启用示例中的传送提案，请先确认服务器已安装并正确配置对应命令。

```yaml
panda:
  command_awareness:
    enabled: true
    allow_execution: true
    executor: 'player'
    max_executions: 3
    confirmation_ttl_seconds: 60
    allowed_commands: [help, spawn]
    blocked_commands: [op, deop, stop, restart, reload, execute, sudo, panda, pandaadmin]
```

| 检查项 | 行为 |
|---|---|
| 玩家权限 | 需要 `pandagpt.use`、`pandagpt.actions` 和命令本身的权限。派发每条命令前都会重新检查，始终使用玩家现有权限。 |
| 命令范围 | 只允许 `allowed_commands` 中的命令根。拒绝列表优先，示例中九个管理或包装命令根始终禁止。服主应审核允许根下的全部子命令和参数，避免加入可代执行其他命令的包装命令。 |
| 语法 | 拒绝命名空间形式（如 `minecraft:help`）、内嵌换行、分号及竖线等。 |
| 一次性确认 | 服务端按钮和提案绑定玩家 UUID。派发前先消耗提案，失败后不能重放。 |
| 批次 | 每批最多 `max_executions` 条。按顺序派发，遇到拒绝、异常或权限变化即停止，后续命令标为跳过。 |

## 如何理解回执

Bukkit 接受命令仅表示已派发。传送是否完成、奖励是否到账，以对应插件的反馈为准。假如三条命令中第一条被接受、第二条被拒绝，第三条会被跳过。第一条不会回滚，也不会自动重试整批。

<!-- nav:bottom -->
---

<div align="center">

⬅️ [🔌 插件集成](Plugin-Integrations.md) &nbsp;·&nbsp; [📚 目录](Home.md) &nbsp;·&nbsp; [⚙️ 配置参考](Configuration.md) ➡️

</div>
<!-- /nav:bottom -->
