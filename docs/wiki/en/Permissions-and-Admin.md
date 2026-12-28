<!-- nav:top -->
<div align="right">

🌐 [简体中文](../zh/Permissions-and-Admin.md) · **English** · 📖 [README](../../../README.en.md) · 🏠 [Wiki home](Home.md)

</div>
<!-- /nav:top -->

# 🔑 Permissions & Admin

## Admin command `/pandaadmin`

PandaGPT 3.7.0 registers a single admin command requiring `pandagpt.admin`. Players use chat messages such as `panda tools` and `panda plugins`. The distribution contains 135 built-in skills and 426 tools. Runtime counts depend on settings, enabled plugins and player permissions.

| Command | Effect |
|---|---|
| `/pandaadmin reload` | Validates and reloads config, languages, skills, prompts, server docs, the recipe index and plugin integrations; keeps the old service on failure. Also starts downloading official textures if they are missing |
| `/pandaadmin integrations [player]` | Report detection for 73 integrations (51 direct and 22 using specific PlaceholderAPI expansions). Supply an online player for eligible tools. See [diagnostics](Plugin-Integrations.md) |
| `/pandaadmin status <online player>` | Inspect eligible and filtered registered tools, reasons, busy state and pending proposal status |
| `/pandaadmin status` | Provider and model, whether a key is set, skill and tool counts, queues, vision and perception state, per-tick p95 and max, dropped log lines |
| `/pandaadmin models` | Show the active model, configured alternatives, player choices and available IDs |
| `/pandaadmin model <id>` | Validate local settings and key presence, save the default and reload. A failure keeps the previous service. No test request is sent |
| `/pandaadmin clearchat` | Clears every session, in-flight turn and pending command |

## Permissions

| Permission | Default | Purpose |
|---|---|---|
| `pandagpt.use` | everyone | Talk to Panda |
| `pandagpt.maps` | OP | Own marker or current world on BlueMap, dynmap and squaremap |
| `pandagpt.clientinfo` | OP | ViaVersion, Geyser, Floodgate, TAB, ProtocolLib and voice in player conversations |
| `pandagpt.mythicmobs` | OP | Visible custom mobs and levels |
| `pandagpt.mmoitems` | OP | Identify custom items in own equipment slots |
| `pandagpt.community` | OP | 31 read-only tools across [13 community plugins](Community-Plugins.md), including claims, homes, social features, items and locks. Some also require native permissions |
| `pandagpt.pluginstats` | OP | 53 dedicated read-only tools using [22 specific PlaceholderAPI expansions](Expansion-Plugins.md) for player progress and server statistics |
| `pandagpt.models` | OP | Select an admin-enabled model for the current session |
| `pandagpt.actions` | OP | Receive and confirm [command proposals](Command-Proposals.md) |
| `pandagpt.vision` | OP | Scene capture, measurements, comparison, background observation and [65 crosshair checks](Sight-Checks.md) |
| `pandagpt.vision.debug` | OP | Particles showing ray hits and object outlines |
| `pandagpt.blockhistory` | OP | Let the agent query CoreProtect block history |
| `pandagpt.admin` | OP | `/pandaadmin` |

### Staged access and diagnostics

1. Keep `pandagpt.use` on a test account. Grant only the permissions needed. OP denotes the default grant to operators. Permission plugins can grant individual nodes to regular players. The `pandagpt.admin` node does not include other query permissions.
2. `pandagpt.community` and `pandagpt.pluginstats` each cover a group of enabled tools. Both require the online caller’s own conversation and exclude automatic suggestions. To limit the scope, disable unwanted IDs in [integration settings](Configuration.md#integrations). Results may reach the selected model provider.
3. Compare global detection with `/pandaadmin integrations Alex`. Missing `pandagpt.use` produces `Blocked`. For one empty group, check its permission, upstream plugins, denied token fragments and disabled skills. Use `/pandaadmin status Alex` for filtering reasons on registered tools.
4. Generic `resolve_placeholders` rejects the 22 managed expansion prefixes. Other expansions depend on the `placeholders` integration, enabled skills and denylist. Revoking `pandagpt.pluginstats` alone leaves those other expansions available.

This LuckPerms example grants community queries to the online test account Alex and checks access before and after manual removal. First verify that Alex has no inherited grant.

```text
/lp user Alex permission set pandagpt.community true
/pandaadmin integrations Alex
/lp user Alex permission unset pandagpt.community
/pandaadmin integrations Alex
```

### Suggested group setup (LuckPerms)

```text
# Regular players: talk, see, confirm allow-listed commands
/lp group default permission set pandagpt.vision true
/lp group default permission set pandagpt.actions true

# Staff: block history and debug particles too
/lp group admin permission set pandagpt.blockhistory true
/lp group admin permission set pandagpt.vision.debug true
```

> 💡 Vision is OP-only by default so that upgrading the plugin doesn't silently enrol regular players in background observation. Open it up once you're confident in your server's headroom.

<!-- nav:bottom -->
---

<div align="center">

⬅️ [🌍 Languages](Languages.md) &nbsp;·&nbsp; [📚 Contents](Home.md) &nbsp;·&nbsp; [🚀 Performance](Performance.md) ➡️

</div>
<!-- /nav:bottom -->
