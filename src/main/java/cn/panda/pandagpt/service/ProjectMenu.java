package cn.panda.pandagpt.service;

import cn.panda.pandagpt.agent.SkillLibrary;
import cn.panda.pandagpt.agent.ToolExamples;
import cn.panda.pandagpt.agent.tools.ProjectTools;
import cn.panda.pandagpt.agent.tools.ProjectTools.Plan;
import cn.panda.pandagpt.i18n.Lang;
import cn.panda.pandagpt.i18n.Messages;
import java.text.Normalizer;
import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;

/** Explicit, local-only calculator entry. Only pure ProjectTools can run here. */
final class ProjectMenu {
    private ProjectMenu() {}

    private static final Pattern PREFIX = Pattern.compile("(?iu)^(?:试算|試算|calc)(?:\\s+(.*))?$");
    private static final int PAGE = 6;

    static boolean handles(String input) {
        return PREFIX.matcher(input).matches();
    }

    static void show(Player player, String trigger, String input, SkillLibrary skills, Set<String> allowed) {
        var match = PREFIX.matcher(input);
        if (!match.matches()) return;
        boolean zh = Messages.active().language(player).startsWith("zh");
        String prefix = trigger + (zh ? " 试算 " : " calc ");
        String query = Normalizer.normalize(Objects.requireNonNullElse(match.group(1), ""), Normalizer.Form.NFKC)
                .strip();
        String[] pageAndQuery = query.split("\\s+", 2);
        boolean paging = pageAndQuery[0].matches("[0-9]{1,4}");
        int requested = paging ? Integer.parseInt(pageAndQuery[0]) : 1;
        if (paging) query = pageAndQuery.length == 1 ? "" : pageAndQuery[1];
        // Pasting Chinese examples can leave leading separators or a punctuation-only query.
        query = query.replace('、', ' ').replace(',', ' ').strip();
        var args = query.split("\\s+");
        Map<String, Plan> plans = new LinkedHashMap<>();
        for (var plan : ProjectTools.plans()) {
            if (!allowed.contains(plan.id())) continue;
            plans.put(plan.id(), plan);
            if (plan.id().equalsIgnoreCase(args[0]) || plan.title().equals(args[0])) {
                if (args.length > 1) {
                    try {
                        var result = plan.evaluate(Arrays.asList(args).subList(1, args.length));
                        player.sendMessage(Component.text(
                                plan.name(zh) + (zh ? " · 本地估算" : " · local estimate"), NamedTextColor.GOLD));
                        for (String line : result.lines(zh))
                            player.sendMessage(Component.text(line, NamedTextColor.AQUA));
                    } catch (IllegalArgumentException | ArithmeticException invalid) {
                        player.sendMessage(Component.text(
                                (zh ? "请核对参数范围和组合　" : "Check inputs and limits  ") + invalid.getMessage(),
                                NamedTextColor.RED));
                    }
                }
                player.sendMessage(option(plan, prefix, zh, true));
                return;
            }
        }

        List<Plan> results = new ArrayList<>();
        if (query.isEmpty()) results.addAll(plans.values());
        else {
            for (var p : plans.values()) if (p.title().contains(query)) results.add(p);
            for (var row : ToolExamples.find(query, plans.keySet(), skills)) {
                var plan = plans.get(row.name());
                if (!results.contains(plan)) results.add(plan);
            }
        }
        if (results.isEmpty()) {
            player.sendMessage(Component.text(Lang.text(player, "toolbox.empty"), NamedTextColor.GRAY));
            return;
        }
        int pages = (results.size() + PAGE - 1) / PAGE;
        int page = Math.clamp(requested, 1, pages);
        player.sendMessage(
                Component.text(Lang.text(player, "toolbox.header", results.size(), page, pages), NamedTextColor.GOLD));
        for (var plan : results.subList((page - 1) * PAGE, Math.min(results.size(), page * PAGE)))
            player.sendMessage(option(plan, prefix, zh, false));
        var buttons = Component.text();
        String tail = query.isEmpty() ? "" : " " + query;
        {
            if (page > 1) buttons.append(ChatMenu.option("← " + (page - 1), prefix + (page - 1) + tail, false));
            if (page < pages) buttons.append(ChatMenu.option((page + 1) + " →", prefix + (page + 1) + tail, false));
        }
        if (!query.isEmpty()) buttons.append(ChatMenu.option(zh ? "全部试算" : "All calculators", prefix.strip(), false));
        player.sendMessage(buttons.build());
    }

    private static Component option(Plan plan, String prefix, boolean zh, boolean detail) {
        String hint = plan.inputs().stream()
                .map(i -> i.label(zh) + " " + i.min() + "…" + i.max())
                .collect(Collectors.joining(" · "));
        String fields =
                plan.inputs().stream().map(i -> i.label(zh) + "=" + i.example()).collect(Collectors.joining(" "));
        String values =
                plan.inputs().stream().map(i -> String.valueOf(i.example())).collect(Collectors.joining(" "));
        var prompt = ChatMenu.option(plan.name(zh) + " · " + fields, prefix + plan.name(zh) + " " + values, false)
                .hoverEvent(Component.text(hint));
        return detail ? prompt.append(Component.newline()).append(Component.text(hint, NamedTextColor.GRAY)) : prompt;
    }
}
