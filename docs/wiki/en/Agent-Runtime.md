<!-- nav:top -->
<div align="right">

🌐 [简体中文](../zh/Agent-Runtime.md) · **English** · 📖 [README](../../../README.en.md) · 🏠 [Wiki home](Home.md)

</div>
<!-- /nav:top -->

# 🧭 Agent Runtime

The runtime lets Panda maintain a plan for an actual multi-step player request, revise it using new evidence and decide whether to recheck, speak or stay quiet. The model chooses the objective, steps, relevant tools and next check; the plugin enforces execution boundaries, budgets, permissions and cancellation.

Simple questions can still receive direct answers without a plan. The runtime does not execute game commands on its own, and a completed step cannot replace evidence from tools or the game world.

## What players can say

```text
<Steve> panda help me prepare for the Nether; check my equipment and supplies and follow up if useful
[Panda] I'll check your equipment, food and fire protection, then explain any gaps.

...an explicitly scheduled check becomes due and its conditions are met...
[Panda] Your food supplies are ready; next check fire protection and your return route.

<Steve> panda leave the Nether plan for now and look at this block
[Panda] I'll look at the block in front of you first.

<Steve> panda don't disturb me
[Panda] Quiet mode is on.
```

These examples illustrate possible replies. The model should check real data and may stay silent when evidence or useful progress is missing. A new question interrupts a running background turn. Ordinary follow-ups preserve pending checks. To change the follow-up, tell Panda explicitly.

| Player request | Effect on the working plan |
|---|---|
| `panda what materials are missing?` | Clarify or update progress while keeping a check for the same objective |
| `panda stop checking in` | `stop_plan(mode=check_only)` cancels a pending check and keeps the plan and progress |
| `panda end this temporary plan` | `stop_plan(mode=all)` ends the plan and cancels the check |

Both stop options require a player request. They leave separate reminders, tracked goals, notes and game memory intact.

## From request to reevaluation

```mermaid
flowchart TD
    P["Player requests a multi-step task"] --> A["AI verifies the request and current state"]
    A --> T["Maintain a plan and query relevant tools"]
    T --> D{"AI chooses the next step"}
    D -->|enough evidence| R["Answer or update progress"]
    D -->|useful future check| W["Schedule one timer or state_change"]
    W --> G{"Delay and condition met<br/>online, not quiet, budget available"}
    G -->|evaluate| A
    G -->|wait or expire| Q["No model call yet"]
    D -->|nothing useful to say proactively| S["stay_silent ends this turn"]
```

A working plan contains the complete request supplied by the server, one objective, 1–8 steps, progress, an activity interpretation and a remaining allowance. At most one step can be `in_progress`. `update_plan` takes `objective`, `activity` and `steps`. Omit the legacy `request_evidence` field.

| Task phase | Meaning |
|---|---|
| `idle` | No task has been created |
| `active` | A plan exists without a scheduled check |
| `waiting` | One check is pending |
| `blocked` | A step is blocked and no step is currently in progress |
| `completed` | All steps are marked complete; a check cannot be scheduled directly |

Activity and progress are revisable model interpretations, not new persistent-memory evidence. A phase transition does not create items, teleport players or otherwise change gameplay state.

## Two check conditions

| Condition | Trigger | Example use |
|---|---|---|
| `timer` | After the minimum delay, wait for an available opportunity to evaluate once | Recheck preparation progress later |
| `state_change` | After the delay, the current fact snapshot differs from the scheduling snapshot | Wait for movement, supplies or existing goal progress to change |

Detection compares a compact snapshot, 16-block sectors, world, an inventory summary based on storage item types and counts, and existing goal and activity data. Turning alone cannot trigger a check. Details such as enchantments and external plugin data still require tools.

Only one check can be pending. Rescheduling replaces its time and condition. Changing the objective or completing the plan clears the old check. Routine progress updates on the same objective preserve it. `stay_silent` ends the current turn and can leave a valid check pending.

Checks are not punctual reminders: server load, player rotation, combat or building, pending command confirmations, foreground questions and queue capacity can delay them. A check expires 30 minutes after its due time, while session expiry or capacity eviction can cancel it earlier. Use [reminders](Creative-Features.md#-reminders) for requests such as "remind me in ten minutes."

## Configuration and cost

```yaml
panda:
  agent:
    proactive: true
    runtime:
      enabled: true
      follow_up_min_seconds: 60
      max_follow_ups: 3
```

| Setting | Default | Meaning |
|---|---|---|
| `panda.agent.runtime.enabled` | `true` | Enable working plans, the runtime prompt and its four tools. Requires the core `panda` skill |
| `panda.agent.runtime.follow_up_min_seconds` | 60 | Minimum delay the model may choose, from 30–1800 seconds; any single delay is at most 1800 seconds |
| `panda.agent.runtime.max_follow_ups` | 3 | Automatic follow-up turns for the current player request, from 0–6; proactive turns cannot refill it |
| `panda.agent.proactive` | `true` | Allow routine AI proactive turns; disabling it does not send canned text instead |

See the [configuration reference](Configuration.md#agent) for all settings.

**Three checks mean three turns, not a maximum of three model requests.** Each turn still follows `panda.agent.max_steps`, defaulting to eight generation steps. Network retries and semantic memory distillation have separate rules. Routine game-event evaluations also follow `panda.perception.suggestion_seconds` and `routine_per_half_hour`. Setting the latter to zero does not independently disable model-scheduled task checks.

Local checks do not call the model when no check is scheduled or a `state_change` condition is unmet. A triggered evaluation sends its context and tool results to the configured provider and adds model requests and cost.

| Desired behavior | Setting |
|---|---|
| Keep conversational plans, disable automatic task checks | `panda.agent.runtime.max_follow_ups: 0` |
| Disable the runtime, keep routine game-event AI suggestions | `panda.agent.runtime.enabled: false`, with `panda.agent.proactive: true` |
| Keep conversational plans, disable routine AI messages and task checks | `panda.agent.proactive: false` |
| Disable all perception proactive alerts, including immediate local risk alerts | `panda.perception.proactive: false` |

Players can say "don't disturb me" for quiet mode and still ask questions. Immediate fall/lava risk alerts use the local action bar without waiting for AI; `panda.agent.proactive` alone does not control them.

## Working plans, memory and authorization

Plans are isolated by player UUID and released on session clearing, expiry, capacity eviction or restart. Reloads do not restore plans. The default idle session lifetime is 1800 seconds (`panda.session_ttl_seconds`). Runtime plans are not written to `memory/<UUID>.json`; use [game memory](Game-Memory.md) for durable experiences, preferences, plans and lessons.

Proactive turns may use independent reads from enabled skills, update a plan for the existing objective, schedule bounded checks or stay silent. They cannot create a new player objective, execute commands, set game reminders or write/delete persistent memory. Command execution and forgetting retain their player-confirmation requirements.

Runtime data, recent conversation and relevant memories may enter the model context. `prompts/runtime.md` is appended to conversation and proactive turns while existing custom `system.md` and `proactive.md` files remain intact. Reload the service after edits. See [Skills & Prompts](Skills-and-Prompts.md) and [Privacy & Security](Privacy-and-Security.md).

## Troubleshooting missing follow-ups

1. Run `/pandaadmin status` and inspect `configured`, `runtime`, `follow_ups`, `proactive_active` and the queue. Use `/pandaadmin status <online-player>` to inspect tool availability for one player.
2. Check whether the model actually called `schedule_follow_up`. Creating a plan does not schedule a check, and `follow_ups: 0` can also mean a check has started or finished.
3. Check the core `panda` skill, runtime/proactive switches, permission and quiet mode. Proactive checks do not start before assistance state has loaded.
4. For `state_change`, check that the delay has elapsed and the snapshot still differs. Changing only enchantments may have no effect.
5. Check the remaining allowance, plan completion or replacement, explicit cancellation and any session clearing, reload, expiry or eviction.
6. The model may choose silence. Model failures, invalid conditions or changed snapshots before delivery also discard results; no message does not necessarily indicate a fault.

<!-- nav:bottom -->
---

<div align="center">

⬅️ [🧠 Agent & Tools](Agent-and-Tools.md) &nbsp;·&nbsp; [📚 Contents](Home.md) &nbsp;·&nbsp; [🧠 Game Memory](Game-Memory.md) ➡️

</div>
<!-- /nav:bottom -->