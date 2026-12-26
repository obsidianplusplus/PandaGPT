package cn.panda.pandagpt.listeners;

import cn.panda.pandagpt.ChatGPTIntegration;
import cn.panda.pandagpt.i18n.Lang;
import io.papermc.paper.event.player.AsyncChatEvent;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.IllegalPluginAccessException;

/** 聊天触发与玩家进出服务器。聊天事件在异步线程触发，所有游戏状态访问都转回主线程。 */
public final class ChatListener implements Listener {
    private final ChatGPTIntegration plugin;

    public ChatListener(ChatGPTIntegration plugin) {
        this.plugin = plugin;
    }

    private record Window(long until, Pattern generation) {}

    private final Map<UUID, Window> windows = new ConcurrentHashMap<>();
    private static final Pattern FORGET = Pattern.compile("确认遗忘 [a-fA-F0-9]{8}-(?:[a-fA-F0-9]{4}-){3}[a-fA-F0-9]{12}");

    public static Pattern trigger(String primary, List<String> aliases) {
        String names = Stream.concat(Stream.of(primary), aliases.stream())
                .distinct()
                .sorted(Comparator.comparingInt(String::length).reversed())
                .map(Pattern::quote)
                .collect(Collectors.joining("|"));
        return Pattern.compile(
                "^\\s*@?(?:" + names
                        + ")(?:[\\s,:：，。!！?？、；;]+|(?=[\\p{IsHan}\\p{IsHiragana}\\p{IsKatakana}\\p{IsHangul}])|$)(.*)$",
                Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CHARACTER_CLASS | Pattern.DOTALL);
    }

    @EventHandler(ignoreCancelled = true)
    public void onChat(AsyncChatEvent event) {
        String text = PlainTextComponentSerializer.plainText()
                .serialize(event.message())
                .strip();
        var pattern = plugin.triggerPattern();
        var matcher = pattern.matcher(text);
        var player = event.getPlayer();
        UUID id = player.getUniqueId();
        boolean addressed = matcher.matches();
        Window window = windows.get(id);
        boolean privateChat = window != null && window.generation() == pattern && System.nanoTime() < window.until();
        if (window != null && !privateChat) windows.remove(id, window);
        boolean token = FORGET.matcher(text).matches();
        if (!addressed && !privateChat && !token) return;
        String question = addressed ? matcher.group(1).strip() : text;
        boolean begin = addressed && (question.equals("连续对话") || question.equalsIgnoreCase("chat mode"));
        boolean end = (question.equals("退出对话") || question.equalsIgnoreCase("exit chat"));
        if (begin
                || end
                || privateChat
                || token
                || FORGET.matcher(question).matches()
                || plugin.settings().cancelChat()) event.setCancelled(true);
        if (end) windows.remove(id);
        try {
            plugin.getServer().getScheduler().runTask(plugin, () -> {
                if (!plugin.isEnabled()
                        || plugin.service() == null
                        || !player.isOnline()
                        || plugin.triggerPattern() != pattern) return;
                if (begin || end) {
                    if (!player.hasPermission("pandagpt.use")) return;
                    if (begin) {
                        Window started = new Window(System.nanoTime() + 60_000_000_000L, pattern);
                        windows.put(id, started);
                        plugin.getServer()
                                .getScheduler()
                                .runTaskLater(
                                        plugin,
                                        () -> {
                                            if (windows.remove(id, started)
                                                    && player.isOnline()
                                                    && plugin.triggerPattern() == pattern)
                                                Lang.send(
                                                        player,
                                                        Lang.Prefix.PANDA,
                                                        NamedTextColor.AQUA,
                                                        "access.chat_off");
                                        },
                                        1200L);
                    }
                    Lang.send(
                            player,
                            Lang.Prefix.PANDA,
                            NamedTextColor.AQUA,
                            begin ? "access.chat_on" : "access.chat_off");
                    return;
                }
                plugin.ask(player, question);
            });
        } catch (IllegalPluginAccessException ignored) {
            // Plugin disabled during event dispatch.
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        if (plugin.perception() != null) {
            plugin.perception().joined(event.getPlayer());
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        var id = event.getPlayer().getUniqueId();
        windows.remove(id);
        if (plugin.vision() != null) {
            plugin.vision().cancel(id);
        }
        if (plugin.service() != null) {
            plugin.service().clear(id);
        }
        if (plugin.perception() != null) {
            plugin.perception().remove(event.getPlayer());
        }
    }
}
