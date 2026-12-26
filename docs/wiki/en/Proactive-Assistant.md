<!-- nav:top -->
<div align="right">

🌐 [简体中文](../zh/Proactive-Assistant.md) · **English** · 📖 [README](../../../README.en.md) · 🏠 [Wiki home](Home.md)

</div>
<!-- /nav:top -->

# 🔔 Proactive Assistant

> The model checks routine suggestions before deciding whether to interrupt. Urgent local risks appear directly in the action bar.

## How it works

```mermaid
flowchart TD
    G["🎮 Game signal<br/>goal progress · local risk · health/hunger · nightfall · death"] --> Q{"QuietPolicy<br/>rate limits · dedupe · timing"}
    Q -->|urgent local risk| AB["⚠️ Action bar immediately<br/>no model involved"]
    Q -->|routine candidate| A["🧠 Proactive turn<br/>verify, update working plan or stay silent"]
    W["🧭 Model-scheduled task check<br/>delay, condition and separate allowance"] --> A
    A -->|worth saying after checking| S["💬 One short, specific sentence"]
    A -->|not worth it| N["🤫 stay_silent, nothing is sent"]
    A -->|model unavailable| N
```

## Signals that may prompt a suggestion

| Signal | When | Panda might say |
|---|---|---|
| ✅ Goal materials ready | Everything for your goal item is in your inventory | "You have everything for the iron pickaxe, and there's a crafting table right here." |
| 🛠️ Craft on the way | Materials ready and a crafting table observed nearby | Same, pointing at the table |
| ⛏️ Departure check | Leaving home (8 blocks) with a mining goal | "Only 3 torches left; top up first?" |
| ❤️ Low health / hunger | Health or food level ≤ 6 | “Hunger is low. There’s bread in your inventory.” |
| 🌙 Nightfall far from home | Overworld time 12500–13500, more than 96 blocks horizontally from home | “It’s dark. Home is 230 blocks northeast.” |
| 💀 Just died | After a death | "You died near the mine entrance; your items vanish in about 5 minutes. Want me to guide you?" |
| ⚠️ Local risk | Drops or lava ahead | Shown in the action bar directly, no model |

## Constraints on proactive turns

- **Game data stays read-only**, e.g. `goal_status`, `locate_place`, `nearby_entities`, `last_death`, `economy_balance`, `regions_here`, plus temporary planning, bounded checks and `stay_silent`.
- **Cannot** propose commands, change gameplay goals, set game reminders or change gameplay state; working-plan updates only affect the assistant's temporary state.
- Explain the change and a useful next step briefly in the player’s client language. If there is no reliable update, the model can choose `stay_silent`.
- The model makes the final routine-message decision. Unavailable models or disabled proactive turns stay silent; candidate text is never sent as a fallback.

## Model-scheduled task checks

Beyond game events, the model may maintain a plan for an actual multi-step player request and choose rechecks by time or changed observations. A check includes recent conversation, the original request, task state and fresh observations. The model verifies progress and decides whether to wait, adapt the plan, speak or stay silent. Simple questions should not create ongoing tasks.

The default minimum delay is 60 seconds with up to 3 checks per plan, separate from routine event limits. Each trigger starts a single evaluation. Further checks require explicit scheduling and remaining allowance. Each turn may still make multiple model calls. Checks expire 30 minutes after the due time.

New questions can interrupt running background work. Ordinary questions preserve pending checks. Say `panda stop checking in` to cancel a check or `panda end this temporary plan` to end both. Quiet mode, logout, clearing the session and reloads also cancel checks.

Working plans do not survive restart and authorize neither command execution nor persistent-memory mutations. See the [agent runtime](Agent-Runtime.md). Geometry observation still uses no model; event evaluations and scheduled checks add model requests and cost.

## Frequency and interruptions

| Rule | Default |
|---|---|
| Gap after routine delivery or model silence | 15 minutes (`perception.suggestion_seconds: 900`) |
| Routine evaluations per rolling half hour | 2 (`perception.routine_per_half_hour: 2`, 0 disables this source). Accepted evaluations count even if no message is sent |
| Same fact | Deduplicated after delivery for about half an hour, with up to 64 keys |
| Waiting candidates | One high-priority suggestion with a 20-second lifetime |
| After combat, placing/breaking or interacting | Routine tips wait 5 seconds |
| Conditions no longer true | Missing materials again, goal cancelled, moved away, logged out, etc. withdraw the tip |

A model or queue failure does not mark a suggestion as delivered. Valid candidates may retry after about 3 seconds, subject to the evaluation budget. Urgent local risks are handled separately. Admins can check `evaluated`, `deferred`, `silent`, `expired` and `sent` separately in `/pandaadmin status`.

## Switches

| Goal | How |
|---|---|
| Player opts out | Tell Panda "don't disturb me"; "you can remind me again" to resume |
| Disable AI proactive messages and task checks | `panda.agent.proactive: false` |
| Disable proactive tips entirely | `panda.perception.proactive: false` |
| Disable perception and goal tracking | `panda.perception.enabled: false`. Game memory has a separate `panda.memory.enabled` switch |

Quiet mode also hides the goal bar, but players can still ask anything at any time.

## Background observation

In assist mode the plugin schedules at most one low-resolution **32×18** geometry observation within 24 blocks every 30 seconds, for later `recall_surroundings`. Background observation:

- reads no textures and writes no PNGs;
- **never calls the model and costs nothing**;
- requires `pandagpt.vision` (OP only by default), so regular players are not observed just because the plugin was upgraded;
- pauses automatically under load; see [Performance](Performance.md).

<!-- nav:bottom -->
---

<div align="center">

⬅️ [📜 Skills & Prompts](Skills-and-Prompts.md) &nbsp;·&nbsp; [📚 Contents](Home.md) &nbsp;·&nbsp; [👁️ Vision & Perception](Vision-and-Perception.md) ➡️

</div>
<!-- /nav:bottom -->