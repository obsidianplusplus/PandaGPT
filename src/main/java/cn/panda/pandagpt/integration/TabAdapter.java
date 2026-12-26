package cn.panda.pandagpt.integration;

import static cn.panda.pandagpt.integration.VerifiedPublicApi.method;

import cn.panda.pandagpt.ChatGPTIntegration;
import cn.panda.pandagpt.agent.AgentTool;
import java.lang.reflect.Method;
import java.util.*;
import org.bukkit.plugin.Plugin;

public final class TabAdapter extends ClientInfoAdapter<TabAdapter.Api> {
    public TabAdapter() {
        super("TAB");
    }

    public String id() {
        return "tab";
    }

    record Api(
            Method instance,
            Method player,
            Method loaded,
            Method group,
            Method temporary,
            Method scoreboard,
            Method showBoard,
            Method activeBoard,
            Method bars,
            Method showBars) {
        Map<String, ?> inspect(UUID id, boolean visibility) throws ReflectiveOperationException {
            Object api = instance.invoke(null);
            Object self = player.invoke(api, id);
            if (self == null || !Boolean.TRUE.equals(loaded.invoke(self))) return Map.of("loaded", false);
            if (!visibility)
                return Map.of(
                        "loaded",
                        true,
                        "display_group",
                        label(group.invoke(self)),
                        "temporary",
                        temporary.invoke(self));
            Object board = scoreboard.invoke(api);
            Object boss = bars.invoke(api);
            Map<String, Object> fields = new LinkedHashMap<>();
            fields.put("loaded", true);
            fields.put("scoreboard_manager", board != null);
            fields.put("bossbar_manager", boss != null);
            if (board != null) {
                fields.put("scoreboard_visible", showBoard.invoke(board, self));
                fields.put("has_active_scoreboard", activeBoard.invoke(board, self) != null);
            }
            if (boss != null) fields.put("bossbar_visible", showBars.invoke(boss, self));
            return fields;
        }
    }

    @Override
    Api bind(Plugin installed) throws ReflectiveOperationException {
        var api = type(installed, "me.neznamy.tab.api.TabAPI");
        var player = type(installed, "me.neznamy.tab.api.TabPlayer");
        var board = type(installed, "me.neznamy.tab.api.scoreboard.ScoreboardManager");
        var bars = type(installed, "me.neznamy.tab.api.bossbar.BossBarManager");
        return new Api(
                method(api, "getInstance", api, true),
                method(api, "getPlayer", player, false, UUID.class),
                method(player, "isLoaded", boolean.class, false),
                method(player, "getGroup", String.class, false),
                method(player, "hasTemporaryGroup", boolean.class, false),
                method(api, "getScoreboardManager", board, false),
                method(board, "hasScoreboardVisible", boolean.class, false, player),
                method(
                        board,
                        "getActiveScoreboard",
                        type(installed, "me.neznamy.tab.api.scoreboard.Scoreboard"),
                        false,
                        player),
                method(api, "getBossBarManager", bars, false),
                method(bars, "hasBossBarVisible", boolean.class, false, player));
    }

    @Override
    public List<AgentTool> tools(ChatGPTIntegration plugin) {
        return List.of(
                query(
                        "tab_visibility",
                        "Troubleshoot this player's missing TAB sidebar or boss bar. Check manager presence, personal visibility switches and whether a scoreboard is active. No content or changes.",
                        (a, p, ignored) -> a.inspect(p.getUniqueId(), true)),
                query(
                        "tab_group",
                        "This player's loaded TAB display group and temporary override status. Display groups do not grant permissions.",
                        (a, p, ignored) -> a.inspect(p.getUniqueId(), false)));
    }
}
