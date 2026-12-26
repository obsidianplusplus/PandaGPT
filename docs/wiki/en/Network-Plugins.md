<!-- nav:top -->
<div align="right">

🌐 [简体中文](../zh/Network-Plugins.md) · **English** · 📖 [README](../../../README.en.md) · 🏠 [Wiki home](Home.md)

</div>
<!-- /nav:top -->

# Cross-play, UI and voice

Six optional adapters provide ten read-only tools. They help tailor controls to a Bedrock player, check version support or distinguish a server permission problem from a client setting. Install only the plugins you need.

## Deployment and access

1. Install each desired plugin on the same Paper backend as PandaGPT and restart. A plugin installed only on Velocity or BungeeCord cannot expose its API directly to a Paper backend.
2. Grant `pandagpt.use` and `pandagpt.clientinfo` to intended users. The latter defaults to operators. Check availability with `/pandaadmin integrations <player>` and try a question below.
3. To disable individual integrations, merge their IDs into `panda.integrations.disabled`. The example disables Floodgate and TAB queries. To disable just a skill, put the same ID in `panda.agent.disabled_skills`. Run `/pandaadmin reload` after changes.

```yaml
panda:
  integrations:
    disabled: [floodgate, tab]
```

These tools run only in player-initiated conversations. Each call checks the caller, online status, permissions and plugin instance. No argument selects another player. Results can be included in tool messages sent to the selected model provider. The adapters omit addresses, UUIDs, XUIDs, account names, form contents and audio. They leave voice, account and display settings unchanged.

## Versions and cross-play

| Plugin / ID | Tool | Example question | Interpretation |
|---|---|---|---|
| ViaVersion / `viaversion` | `via_client` | Does my protocol match the server? | Java protocol name and number plus the server's lowest and highest protocol. Proxies may translate IDs. One protocol can cover several patches. |
| ViaVersion / `viaversion` | `via_versions` | Which Java versions are supported here? | ViaVersion removes blocked protocols from this list. Admission still depends on whitelists, login and other plugins. |
| Geyser-Spigot / `geyser` | `geyser_session` | How high is my Bedrock ping? Do I still have a form open? | Local session, ping in milliseconds when available, Bedrock protocol and form state. Ping represents one sample. |
| Geyser-Spigot / `geyser` | `geyser_versions` | Which phone versions work here? Which Java version does the bridge target? | `bedrock` lists Bedrock protocols. `java_target` describes the Java endpoint. These use different numbering systems. |
| ProtocolLib / `protocollib` | `protocol_diagnostics` | What version does the server run? Can it see my protocol? | Server Minecraft version and connection protocol. If `protocol_known=false`, leave the client version unknown. No packet capture. |

All tools take `{}` except the two version catalogs, which accept an optional `protocol` integer from 1 through 1,000,000. For example, `via_versions({"protocol":767})` checks Java protocol 767. Use a numeric protocol ID instead of a dotted game version. Each catalog scans up to 256 entries, filters by exact ID when supplied, then returns at most 32 entries ordered by descending ID. When `partial=true`, a missing entry cannot establish that a protocol is blocked.

## Controls, display and voice

| Plugin / ID | Tool | Example question | Interpretation |
|---|---|---|---|
| floodgate / `floodgate` | `floodgate_controls` | Can you tailor these instructions to my controller or touch screen? | `input_mode` and `ui_profile` are client-reported input and layout. Custom bindings remain unknown. |
| floodgate / `floodgate` | `floodgate_link` | Did my account link succeed? | Current session's `linked` and `from_proxy` flags only. No identity lookup or linking action. |
| TAB / `tab` | `tab_visibility` | Where did my scoreboard go? Is my boss bar enabled? | Manager presence, personal visibility toggles and active scoreboard status. Missing managers leave their corresponding toggles unknown. |
| TAB / `tab` | `tab_group` | Which TAB display group am I in? Is it temporary? | Display group and temporary override. The group alone grants no permissions. |
| voicechat / `voicechat` | `voicechat_access` | Why can I hear others but cannot speak or join a group? | Checks the Simple Voice Chat Bukkit service and `voicechat.listen`, `voicechat.speak`, `voicechat.groups`. No listener registration or voice connection testing. |

## Troubleshooting

- **No local session.** `local_geyser_session=false` or `local_floodgate_session=false` only means the local API found no current session. Check bridge placement and login completion before drawing conclusions about edition or link status.
- **Permissions are visible but voice connectivity is unknown.** The Bukkit service exposes a registration entry point only. The adapter checks service ownership and [official permission nodes](https://dev.modrepo.de/minecraft/voicechat/wiki/permissions). If permissions are granted, check the client mod, connection indicator and volume.
- **TAB reports `loaded=false`.** Wait for the player profile to load. A registered scoreboard manager without an active sidebar warrants a check of world settings and display conditions.
- **Installed plugin, missing tool.** Check plugin name, enabled status, integration ID, permissions and reload logs. A replaced plugin instance, mismatched method signature or unregistered service prevents the query. Restart after adding or replacing plugins.

## Compatibility evidence

These links pin the upstream source revisions inspected during development. The adapters check public method signatures and return types at load time. Offline tests use local interface fixtures for access controls, reads and failures. A live server with all six plugins has not been tested.

| Upstream API | Verified contract |
|---|---|
| [ViaVersion 5 · 8698116](https://github.com/ViaVersion/ViaVersion/blob/8698116e2391d09f25da7dcfaf2cf4d37d5c6aaf/api/src/main/java/com/viaversion/viaversion/api/ViaAPI.java) | [Player protocol](https://github.com/ViaVersion/ViaVersion/wiki/Basic-API-usage) and filtered protocol list |
| [Geyser API · a941596](https://github.com/GeyserMC/Geyser/blob/a941596eb55ef2de5dba6ad9eacebc8e9d8a1ec8/api/src/main/java/org/geysermc/geyser/api/GeyserApi.java) | [Local connection lookup](https://geysermc.org/wiki/geyser/getting-started-with-the-api/) and version catalog. Requires `hasFormOpen()`, introduced in 2.8.0 |
| [Floodgate API · 822957f](https://github.com/GeyserMC/Floodgate/blob/822957f856c8321a8dd53c6a2902db9b17286a31/api/src/main/java/org/geysermc/floodgate/api/player/FloodgatePlayer.java) | Player input, UI and linking data |
| [TAB API · 399eb4f](https://github.com/NEZNAMY/TAB/blob/399eb4f4178d1fcd52ae08457fe03222c38f52a8/api/src/main/java/me/neznamy/tab/api/TabAPI.java) | Loaded player, scoreboard and boss bar managers |
| [ProtocolLib · 239f6b4](https://github.com/dmulloy2/ProtocolLib/blob/239f6b4ce3d1bfb4092c3cc2dce01bf095109ed7/src/main/java/com/comphenix/protocol/ProtocolManager.java) | Protocol and server Minecraft version |
| [Simple Voice Chat · 91050dd](https://github.com/henkelmax/simple-voice-chat/blob/91050dd4bbed457e969f67cfb4535967a75067cc/api/src/main/java/de/maxhenkel/voicechat/api/BukkitVoicechatService.java) | Bukkit service signature and [permission definitions](https://github.com/henkelmax/simple-voice-chat/blob/91050dd4bbed457e969f67cfb4535967a75067cc/bukkit/src/main/resources/plugin.yml) |

[Plugin integrations](Plugin-Integrations.md) · [Permissions and admin](Permissions-and-Admin.md)
