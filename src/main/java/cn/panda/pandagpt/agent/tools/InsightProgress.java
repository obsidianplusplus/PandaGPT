package cn.panda.pandagpt.agent.tools;

import static cn.panda.pandagpt.agent.Schema.*;
import static cn.panda.pandagpt.agent.tools.InsightTools.*;
import static cn.panda.pandagpt.agent.tools.PlayerWorkbenchTools.*;

import com.google.gson.JsonObject;
import java.util.*;
import org.bukkit.NamespacedKey;
import org.bukkit.advancement.Advancement;
import org.bukkit.advancement.AdvancementProgress;
import org.bukkit.entity.Player;

/** Only displayed, non-hidden vanilla advancements. No criterion writes or chat text from data packs. */
final class InsightProgress {
    private InsightProgress() {}

    private static final int MAX_REGISTRY = 3072, MAX_VISIBLE = 256;

    private record Row(Advancement node, AdvancementProgress progress) {}

    private record Scan(List<Row> rows, boolean partial) {}

    static void register(InsightTools c, InsightData d) {
        var key = string("id", "Exact vanilla advancement ID, e.g. minecraft:story/mine_stone", true);
        c.read(
                "advancement_branches",
                "Compare visible advancement completion counts grouped by root tree.",
                (p, a) -> summary(scan(p), true));
        c.read(
                "recent_unlocks",
                "List completed visible advancements by latest criterion date. Approximate order, never expose timestamps.",
                (p, a) -> recent(scan(p), value(a, "limit", 5, 1, 12)),
                integer("limit", "How many recent results, default 5, maximum 12", false));
        c.read(
                "criterion_groups",
                "Inspect AND groups and OR alternatives for a single advancement. Use this instead of counting every criterion as required.",
                (p, a) -> criteria(target(p, a)),
                key);
        c.read(
                "advancement_tree",
                "Trace a visible advancement's parent chain and immediate children, including completion flags. Display hierarchy only.",
                (p, a) -> tree(p, target(p, a).node()),
                key);
        c.read(
                "challenge_totals",
                "Group visible progress by task, goal and challenge frames and show examples of unfinished challenges.",
                (p, a) -> summary(scan(p), false));
        c.world(
                "recipe_unlock",
                "Check whether a specific vanilla recipe exists, is discovered and whether the world limits crafting to discovered recipes.",
                (p, a) -> recipe(p, parse(word(a, "recipe")), d.flag(p, () -> org.bukkit.GameRules.LIMITED_CRAFTING)),
                string("recipe", "Exact vanilla recipe key, not necessarily the output ID", true));
    }

    static NamespacedKey parse(String raw) {
        String id = raw.startsWith("minecraft:") ? raw.substring(10) : raw;
        if (!id.matches("[a-z0-9_./-]{1,70}") || id.contains(".."))
            throw new InvalidInput("Use a lowercase vanilla resource ID.");
        return NamespacedKey.minecraft(id);
    }

    static boolean shown(Advancement node) {
        if (node == null
                || !node.key().namespace().equals("minecraft")
                || node.key().value().length() > 96) return false;
        var display = node.getDisplay();
        return display != null && !display.isHidden();
    }

    private static Row target(Player p, JsonObject a) {
        var node = p.getServer().getAdvancement(parse(word(a, "id")));
        if (!shown(node)) throw new InvalidInput("Choose a displayed non-hidden vanilla advancement.");
        return new Row(node, p.getAdvancementProgress(node));
    }

    private static Scan scan(Player p) {
        var it = p.getServer().advancementIterator();
        int seen = 0;
        var rows = new ArrayList<Row>();
        while (it.hasNext() && seen++ < MAX_REGISTRY && rows.size() < MAX_VISIBLE) {
            var adv = it.next();
            if (shown(adv)) rows.add(new Row(adv, p.getAdvancementProgress(adv)));
        }
        return new Scan(rows, it.hasNext());
    }

    static Object recipe(Player p, NamespacedKey key, boolean limited) {
        boolean exists = p.getServer().hasRecipe(key);
        return Map.of(
                "recipe",
                key.asString(),
                "registered",
                exists,
                "discovered",
                exists && p.hasDiscoveredRecipe(key),
                "limited_crafting",
                limited,
                "scope",
                "Discovery alone does not verify materials or station access.");
    }

    private static Object summary(Scan scan, boolean roots) {
        var groups = new TreeMap<String, int[]>();
        var challenges = new ArrayList<String>();
        for (Row row : scan.rows()) {
            String frame = row.node().getDisplay().frame().name();
            var root = row.node().getRoot();
            String group = roots ? (shown(root) ? root.key().value() : "other") : frame;
            int[] totals = groups.computeIfAbsent(group, x -> new int[2]);
            if (row.progress().isDone()) totals[0]++;
            else if (!roots && frame.equals("CHALLENGE") && challenges.size() < 6)
                challenges.add(row.node().key().value());
            totals[1]++;
        }
        var out = new LinkedHashMap<String, Object>();
        out.put("partial", scan.partial());
        out.put(
                "completed_and_visible_counts",
                list(
                        groups.entrySet().stream()
                                .map(e -> e.getKey() + " " + e.getValue()[0] + "/" + e.getValue()[1])
                                .toList(),
                        16));
        if (!roots) out.put("unfinished_challenges", challenges);
        return out;
    }

    private static Object recent(Scan scan, int limit) {
        record Dated(String id, long time) {}
        var entries = new ArrayList<Dated>();
        int unknown = 0;
        for (var row : scan.rows()) {
            var progress = row.progress();
            if (!progress.isDone()) continue;
            var achieved = progress.getAwardedCriteria();
            if (achieved.size() > 128) {
                unknown++;
                continue;
            }
            var when = achieved.stream()
                    .map(progress::getDateAwarded)
                    .filter(Objects::nonNull)
                    .mapToLong(Date::getTime)
                    .max();
            if (when.isEmpty()) unknown++;
            else entries.add(new Dated(row.node().key().value(), when.getAsLong()));
        }
        return Map.of(
                "partial",
                scan.partial(),
                "dates_unavailable",
                unknown,
                "by_last_criterion",
                entries.stream()
                        .sorted(Comparator.comparingLong(Dated::time).reversed().thenComparing(Dated::id))
                        .limit(limit)
                        .map(Dated::id)
                        .toList(),
                "scope",
                "Latest awarded criterion can postdate first completion.");
    }

    private static Object criteria(Row row) {
        var progress = row.progress();
        var groups = row.node().getRequirements().getRequirements();
        if (groups.size() > 256 || progress.getAwardedCriteria().size() > 256)
            throw new InvalidInput("Too many criteria to inspect.");
        var done = new HashSet<>(progress.getAwardedCriteria());
        int pending = 0, seen = 0;
        List<List<String>> examples = new ArrayList<>();
        for (var group : groups) {
            var options = group.getRequiredCriteria();
            seen += options.size();
            if (seen > 512) throw new InvalidInput("Too many alternatives to inspect.");
            if (options.stream().anyMatch(done::contains)) continue;
            pending++;
            if (examples.size() < 6)
                examples.add(options.stream()
                        .filter(s -> s.matches("[a-zA-Z0-9_./:-]{1,72}"))
                        .limit(5)
                        .toList());
        }
        return Map.of(
                "done",
                progress.isDone(),
                "groups",
                groups.size(),
                "pending_groups",
                pending,
                "pending_samples_one_needed_per_group",
                examples,
                "scope",
                "Up to six groups with five safe ID examples per group.");
    }

    static Object tree(Player p, Advancement node) {
        List<String> chain = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        var here = node;
        while (shown(here) && chain.size() < 12 && seen.add(here.key().asString())) {
            chain.add(here.key().value() + " done="
                    + p.getAdvancementProgress(here).isDone());
            here = here.getParent();
        }
        var children = node.getChildren();
        var visible = children.stream()
                .limit(48)
                .filter(InsightProgress::shown)
                .limit(12)
                .map(v ->
                        v.key().value() + " done=" + p.getAdvancementProgress(v).isDone())
                .toList();
        return Map.of(
                "selected_to_ancestors",
                chain,
                "first_children",
                visible,
                "scope",
                "Display links only, up to 12 levels and 12 visible children from 48 examined. Not hard prerequisites.");
    }
}
