<!-- nav:top -->
<div align="right">

🌐 [简体中文](../zh/Command-Proposals.md) · **English** · 📖 [README](../../../README.en.md) · 🏠 [Wiki home](Home.md)

</div>
<!-- /nav:top -->

# ⚡ Command proposals

**Panda never executes a `/command` just because it appears in an answer.** When a player asks Panda to run a command, the agent can use `propose_command` to prepare it. The server waits for confirmation before dispatching it as that player.

For example, if the server allows `spawn` and Steve has permission to use it, he might see the following exchange.

```text
<Steve> panda teleport me to spawn
[Panda] The following actions await confirmation and have NOT been run
        /spawn
        [Click to confirm] [Cancel] Reply with “panda yes” or “panda cancel” within 60 seconds.
<Steve> panda does this cost anything?
```

Players can ask about the cost or destination. A follow-up question leaves the proposal pending with its original deadline. Only a validated new proposal can replace it. An old button or a queued reply to the old proposal cannot approve the replacement.

## Confirming or cancelling

- Click a button to confirm or cancel directly. In chat, use the trigger shown beside the buttons, such as `panda yes` or `panda cancel`. You can omit the trigger during a chat session you started with `panda chat mode`.
- The agent uses `respond_to_pending_action` for clear replies. The server checks the player's identity, proposal version and complete current message. It accepts at most one decision per turn. Questions, conditional approvals such as “only if it's free”, and ambiguous replies cannot authorize a command.
- The server must receive and process the decision before the deadline. Use a button if time is short or the chat reply was unclear. Once the proposal expires, ask for a new one.

```mermaid
flowchart LR
    A["Player requests a command"] --> B["propose_command"]
    B --> C{"Settings, root, syntax and permissions"}
    C -->|Rejected| X["No new proposal"]
    C -->|Allowed| D["Show commands and buttons"]
    D -->|Question| D
    D -->|Confirm button| E["Recheck and dispatch each command"]
    D -->|Chat confirmation| F["Check reply and proposal version"]
    F -->|Valid| E
    D -->|Expired or cancelled| Y["Discard"]
```

## Configuration

Execution is off by default and the default allow list contains only `help`. For command advice alone, leave `allow_execution: false` and enable command awareness so that `list_server_commands` can check available commands. Before enabling the example below, verify that the server provides and configures `spawn`.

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

| Check | Behavior |
|---|---|
| Player permissions | Requires `pandagpt.use`, `pandagpt.actions` and the command's own permissions. The server rechecks access before each dispatch and uses the player's current privileges. |
| Command scope | Only roots in `allowed_commands` qualify. The block list takes precedence. The nine admin or wrapper roots shown above are always blocked. Review all subcommands and arguments for each allowed root. Avoid wrappers that can run other commands. |
| Syntax | Namespaced commands such as `minecraft:help`, embedded newlines, semicolons and pipes are rejected. |
| One-time confirmation | Server-side buttons and proposals are bound to the player's UUID. The proposal is consumed before dispatch, even if dispatch fails. |
| Batches | Each batch contains at most `max_executions` commands. Dispatch stops on a refusal, exception or permission loss. The remaining commands are marked as skipped. |

## Reading a receipt

Bukkit acceptance confirms dispatch only. Check the command plugin's own feedback to see whether the teleport completed or the reward arrived. If the first command in a batch of three is accepted and the second is rejected, the third is skipped. Panda neither rolls back the first command nor retries the batch automatically.

<!-- nav:bottom -->
---

<div align="center">

⬅️ [🔌 Plugin Integrations](Plugin-Integrations.md) &nbsp;·&nbsp; [📚 Contents](Home.md) &nbsp;·&nbsp; [⚙️ Configuration](Configuration.md) ➡️

</div>
<!-- /nav:bottom -->
