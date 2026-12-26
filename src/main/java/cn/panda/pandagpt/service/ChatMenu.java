package cn.panda.pandagpt.service;

import cn.panda.pandagpt.config.ModelCatalog;
import cn.panda.pandagpt.config.Settings;
import cn.panda.pandagpt.i18n.Lang;
import java.util.*;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;

/** Explicit local controls. Example buttons populate the chat input without sending it. */
final class ChatMenu {
    private ChatMenu() {}

    enum Style {
        AUTO(""),
        SHORT("Answer briefly. Start with the conclusion and the next action. Preserve warnings and any uncertainty."),
        DETAILED(
                "Explain the important evidence, trade-offs and steps in order. Distinguish checked inventory from estimates."),
        COACH(
                "Coach a learner. Give one manageable next step and how to check it, then offer a hint. Adapt to their experience.");
        private final String prompt;

        Style(String prompt) {
            this.prompt = prompt;
        }

        String prompt() {
            return prompt.isEmpty()
                    ? ""
                    : "\nPlayer's preferred answer style (subject to all evidence and permission rules): " + prompt;
        }

        String id() {
            return name().toLowerCase(Locale.ROOT);
        }

        static Style parse(String text) {
            return switch (text) {
                case "auto", "默认", "默認", "自动", "自動" -> AUTO;
                case "short", "简洁", "簡潔", "精简", "精簡" -> SHORT;
                case "detailed", "详细", "詳細" -> DETAILED;
                case "coach", "教练", "教練", "引导", "引導" -> COACH;
                default -> null;
            };
        }
    }

    static Component option(String title, String input, boolean active) {
        return Component.text("[" + title + "] ", active ? NamedTextColor.GREEN : NamedTextColor.AQUA)
                .clickEvent(ClickEvent.suggestCommand(input));
    }

    static void styles(Player p, String trigger, Style style) {
        var line = Component.text(Lang.text(p, "menu.styles") + " ", NamedTextColor.GOLD);
        for (Style s : Style.values())
            line = line.append(option(Lang.text(p, "menu." + s.id()), trigger + " style " + s.id(), s == style));
        p.sendMessage(line);
    }

    static void models(Player p, Settings primary, ModelCatalog catalog, String active) {
        boolean permitted = p.hasPermission("pandagpt.models");
        String selected = active.equals(ModelCatalog.DEFAULT) ? catalog.active() : active;
        p.sendMessage(Component.text(Lang.text(p, "menu.current", selected), NamedTextColor.GOLD));
        if (!permitted || catalog.choices().isEmpty()) return;
        var choices = new LinkedHashMap<String, Settings>();
        choices.put(ModelCatalog.DEFAULT, primary);
        choices.putAll(catalog.choices());
        for (var entry : choices.entrySet()) {
            var model = entry.getValue();
            String name = entry.getKey();
            p.sendMessage(option(name, primary.trigger() + " model " + name, active.equals(name))
                    .append(Component.text(
                            model.provider().id() + " / " + model.model()
                                    + (model.visionInput() ? " · " + Lang.text(p, "menu.image") : ""),
                            NamedTextColor.GRAY)));
        }
        p.sendMessage(Component.text(Lang.text(p, "menu.notice"), NamedTextColor.YELLOW));
    }

    private static final List<String> EXAMPLES = List.of(
            "expedition_check",
            "building_materials",
            "storage_capacity",
            "portal_coordinates",
            "gear_durability",
            "find_recipes",
            "inspect_target",
            "list_places",
            "set_reminder");

    static void help(Player p, String trigger, Set<String> available) {
        p.sendMessage(Component.text(Lang.text(p, "menu.examples"), NamedTextColor.GOLD));
        for (String tool : EXAMPLES) {
            if (!available.contains(tool)) continue;
            String example = Lang.text(p, "menu." + tool);
            p.sendMessage(option(example, trigger + " " + example, false));
        }
        p.sendMessage(option(Lang.text(p, "toolbox.title"), trigger + " tools", false)
                .append(option(Lang.text(p, "toolbox.ecosystem"), trigger + " plugins", false)));
        if (available.contains("look")) p.sendMessage(option(Lang.text(p, "sweep.menu"), trigger + " vision", false));
        p.sendMessage(option(Lang.text(p, "menu.models"), trigger + " models", false)
                .append(option(Lang.text(p, "menu.styles"), trigger + " style", false)));
    }
}
