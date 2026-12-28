package cn.panda.pandagpt.service;

import cn.panda.pandagpt.agent.SkillLibrary;
import cn.panda.pandagpt.agent.ToolExamples;
import cn.panda.pandagpt.i18n.Lang;
import cn.panda.pandagpt.i18n.Messages;
import cn.panda.pandagpt.integration.Integrations;
import java.util.*;
import java.util.regex.Pattern;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;

/** No calls to a model, tools or command dispatcher. Only prefill an editable player message. */
final class ToolMenu {
    private static final Pattern SEARCH =
            Pattern.compile("(?iu)^(?:功能|工具箱|工具搜索|工具搜尋|tools)(?:\\s+([0-9]{1,4}))?(?:\\s+(.{1,96}))?$");
    private static final Set<String> PLUGINS = Set.of("插件", "插件生态", "插件生態", "plugins");
    private static final int SIZE = 6;

    private ToolMenu() {}

    static boolean handles(String text) {
        return ProjectMenu.handles(text)
                || PLUGINS.contains(text.toLowerCase(Locale.ROOT))
                || SEARCH.matcher(text).matches();
    }

    static void show(Player p, String trigger, String input, SkillLibrary skills, Set<String> allowed) {
        if (ProjectMenu.handles(input)) {
            ProjectMenu.show(p, trigger, input, skills, allowed);
            return;
        }
        var match = SEARCH.matcher(input);
        var chips = Component.text();
        if (!match.matches()) {
            int count = 0;
            for (var spec : Integrations.SPECS) {
                var skill = skills.get(spec.id());
                if (skill == null
                        || !skill.requires().contains(spec.id())
                        || Collections.disjoint(skill.tools(), allowed)) continue;
                chips.append(ChatMenu.option(spec.plugin(), trigger + " tools " + spec.id(), false));
                count++;
            }
            p.sendMessage(Component.text(Lang.text(p, "toolbox.plugins", count), NamedTextColor.GOLD));
            if (count != 0) p.sendMessage(chips.build());
            else p.sendMessage(Component.text(Lang.text(p, "toolbox.empty"), NamedTextColor.GRAY));
            return;
        }
        String query = Objects.requireNonNullElse(match.group(2), "").strip();
        var integration = Integrations.SPECS.stream()
                .filter(s -> s.plugin().equalsIgnoreCase(query) || s.id().equalsIgnoreCase(query))
                .findFirst();
        List<ToolExamples.Example> results;
        if (Set.of("新增", "新版", "new").contains(query.toLowerCase(Locale.ROOT))) {
            var scope = new HashSet<String>();
            for (var skill : skills.all())
                if (SkillLibrary.RELEASE_SKILLS.contains(skill.name())) scope.addAll(skill.tools());
            scope.retainAll(allowed);
            results = ToolExamples.find("", scope, skills);
        } else if (integration.isPresent()) {
            String id = integration.get().id();
            var scope = new HashSet<String>();
            for (var skill : skills.all()) if (skill.requires().contains(id)) scope.addAll(skill.tools());
            scope.retainAll(allowed);
            results = ToolExamples.find("", scope, skills);
        } else results = ToolExamples.find(query, allowed, skills);
        if (results.isEmpty()) {
            p.sendMessage(Component.text(Lang.text(p, "toolbox.empty"), NamedTextColor.GRAY));
            return;
        }
        int pages = (results.size() + SIZE - 1) / SIZE;
        int page = match.group(1) == null ? 1 : Math.clamp(Integer.parseInt(match.group(1)), 1, pages);
        p.sendMessage(Component.text(Lang.text(p, "toolbox.header", results.size(), page, pages), NamedTextColor.GOLD));
        boolean zh = Messages.active().language(p).startsWith("zh");
        for (var row : results.subList((page - 1) * SIZE, Math.min(results.size(), page * SIZE))) {
            String prompt = row.prompt(zh);
            p.sendMessage(
                    ChatMenu.option(prompt, trigger + " " + prompt, false).hoverEvent(Component.text(row.name())));
        }
        String tail = query.isEmpty() ? "" : " " + query;
        if (page > 1) chips.append(ChatMenu.option("← " + (page - 1), trigger + " tools " + (page - 1) + tail, false));
        if (page < pages)
            chips.append(ChatMenu.option((page + 1) + " →", trigger + " tools " + (page + 1) + tail, false));
        if (cn.panda.pandagpt.agent.tools.ProjectTools.plans().stream().anyMatch(v -> allowed.contains(v.id())))
            chips.append(ChatMenu.option(zh ? "本地试算" : "Calc", trigger + " calc", false));
        chips.append(ChatMenu.option(zh ? "新增" : "New", trigger + " tools new", false));
        p.sendMessage(chips.append(ChatMenu.option(Lang.text(p, "toolbox.ecosystem"), trigger + " plugins", false))
                .build());
    }
}
