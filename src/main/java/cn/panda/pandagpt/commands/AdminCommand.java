package cn.panda.pandagpt.commands;

import cn.panda.pandagpt.ChatGPTIntegration;
import cn.panda.pandagpt.i18n.Lang;
import cn.panda.pandagpt.i18n.Lang.Prefix;
import java.util.List;
import java.util.Locale;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;

/**
 * 插件唯一的命令 /pandaadmin，供服主重载、查看状态与清理会话。
 *
 * <p>玩家没有任何命令，一切都通过在聊天中和 Panda 说话完成。线程：服务器主线程。
 */
public final class AdminCommand implements CommandExecutor, TabCompleter {
    private static final List<String> ACTIONS =
            List.of("reload", "status", "clearchat", "models", "model", "integrations");

    private final ChatGPTIntegration plugin;

    public AdminCommand(ChatGPTIntegration plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("pandagpt.admin")) {
            return true;
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("model")) {
            try {
                String id = args[1].toLowerCase(Locale.ROOT);
                plugin.selectDefaultModel(id);
                Lang.send(sender, Prefix.PANDA, NamedTextColor.GREEN, "menu.current", id);
            } catch (Exception failure) {
                Lang.send(
                        sender,
                        Prefix.PANDA,
                        NamedTextColor.RED,
                        "admin.reload_failed",
                        ChatGPTIntegration.describe(sender, failure));
            }
            return true;
        }
        if ((args.length == 1 || args.length == 2) && args[0].equalsIgnoreCase("integrations")) {
            var player = args.length == 2 ? plugin.getServer().getPlayerExact(args[1]) : null;
            sender.sendMessage(Component.text(
                    args.length == 2 && player == null
                            ? "Player offline"
                            : plugin.service().integrationStatus(player)));
            return true;
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("status")) {
            var target = plugin.getServer().getPlayerExact(args[1]);
            sender.sendMessage(Component.text(
                    target == null ? "Player offline" : plugin.service().diagnose(target)));
            return true;
        }
        String action = args.length == 1 ? args[0].toLowerCase(Locale.ROOT) : "";
        switch (action) {
            case "models", "model" -> {
                var catalog = plugin.service().models();
                Lang.send(sender, Prefix.PANDA, NamedTextColor.GOLD, "menu.current", catalog.active());
                sender.sendMessage(Component.text(
                        "provider=" + plugin.settings().provider().id() + " model="
                                + plugin.settings().model()
                                + " vision=" + plugin.settings().visionInput() + "\nconfigured=["
                                + String.join(", ", catalog.configured())
                                + "]\nplayer_choices=["
                                + String.join(", ", catalog.choices().keySet()) + "]\n"
                                + String.join(", ", catalog.names()),
                        NamedTextColor.AQUA));
            }
            case "status" ->
                sender.sendMessage(Component.text(plugin.service().status() + "; "
                        + plugin.vision().status() + "; " + plugin.perception().status()));
            case "clearchat" -> {
                plugin.perception().clearTransient();
                plugin.vision().clearAll();
                plugin.service().clearAll();
                Lang.send(sender, Prefix.PANDA, NamedTextColor.WHITE, "admin.cleared");
            }
            case "reload" -> {
                try {
                    plugin.loadService();
                    plugin.downloadMissingAssets();
                    Lang.send(sender, Prefix.PANDA, NamedTextColor.GREEN, "admin.reloaded");
                } catch (Exception e) {
                    Lang.send(
                            sender,
                            Prefix.PANDA,
                            NamedTextColor.RED,
                            "admin.reload_failed",
                            ChatGPTIntegration.describe(sender, e));
                }
            }
            default -> Lang.send(sender, Prefix.NONE, NamedTextColor.WHITE, "admin.usage");
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!sender.hasPermission("pandagpt.admin")) return List.of();
        if (args.length == 2 && args[0].equalsIgnoreCase("model")) {
            String typed = args[1].toLowerCase(Locale.ROOT);
            return plugin.service().models().configured().stream()
                    .filter(id -> id.startsWith(typed))
                    .toList();
        }
        if (args.length != 1) {
            return List.of();
        }
        String prefix = args[0].toLowerCase(Locale.ROOT);
        return ACTIONS.stream().filter(s -> s.startsWith(prefix)).toList();
    }
}
