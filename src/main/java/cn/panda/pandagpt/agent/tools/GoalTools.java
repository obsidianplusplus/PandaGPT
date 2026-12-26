package cn.panda.pandagpt.agent.tools;

import static cn.panda.pandagpt.agent.Schema.integer;
import static cn.panda.pandagpt.agent.Schema.object;
import static cn.panda.pandagpt.agent.Schema.string;

import cn.panda.pandagpt.ChatGPTIntegration;
import cn.panda.pandagpt.agent.AgentTool;
import cn.panda.pandagpt.agent.Schema;
import cn.panda.pandagpt.agent.ToolResult;
import cn.panda.pandagpt.awareness.RecipeKnowledge;
import cn.panda.pandagpt.perception.GoalProgress;
import java.util.List;

/** “goals” 与 “crafting” 技能的工具：目标跟踪与真实配方查询。 */
public final class GoalTools {

    public static List<AgentTool> create(ChatGPTIntegration plugin) {
        return List.of(
                AgentTool.of(
                        "set_goal",
                        "Track something the player said they want to obtain (e.g. 'I want an iron pickaxe') or 'mine' "
                                + "for mining preparation. Shows a progress bar and enables timely tips. Never set a "
                                + "goal from a mere question.",
                        object(
                                string("item", "Minecraft item ID, common Chinese/English name, or 'mine'", true),
                                integer("quantity", "Target amount, 1 to 64 (default 1)", false)),
                        p -> ToolSupport.perception(plugin),
                        null,
                        (context, args) -> {
                            if (!AssistantTools.playerRequest(context))
                                return ToolResult.error("A player request is required.");
                            String item = Schema.text(args, "item");
                            int quantity = Schema.number(args, "quantity", 1);
                            if (quantity < 1 || quantity > 64)
                                return ToolResult.error("Target quantity must be a whole number from 1 to 64.");
                            return ToolSupport.result(
                                    plugin.perception().setGoal(context.player(), item, quantity),
                                    GoalProgress.normalize(item) + " x" + quantity);
                        }),
                AgentTool.of(
                        "clear_goal",
                        "Stop tracking the current goal when the player drops it.",
                        object(),
                        p -> ToolSupport.perception(plugin),
                        null,
                        (context, args) -> AssistantTools.playerRequest(context)
                                ? ToolSupport.result(plugin.perception().clearGoal(context.player()))
                                : ToolResult.error("A player request is required.")),
                AgentTool.readOnlyOf(
                        "goal_status",
                        "The tracked goal and its verified progress.",
                        object(),
                        p -> ToolSupport.perception(plugin),
                        null,
                        (context, args) -> ToolResult.ok(plugin.perception().goalStatus(context.player()))),
                AgentTool.readOnlyOf(
                        "find_recipes",
                        "Real crafting recipes registered on this server for an item, and whether the player's "
                                + "inventory already matches each one.",
                        object(string("item", "Minecraft item ID or common name", true)),
                        p -> plugin.recipes() != null && plugin.settings().maxRecipes() > 0,
                        ToolSupport.activity("recipes"),
                        (context, args) -> {
                            String item = GoalProgress.normalize(Schema.text(args, "item"));
                            if (item.equals(GoalProgress.MINE) || !GoalProgress.valid(item))
                                return ToolResult.error(
                                        "Unrecognized item. Retry with the canonical Minecraft material ID; "
                                                + "this lookup says nothing about whether it is craftable.");
                            return ToolResult.ok(findRecipes(
                                    plugin.recipes(),
                                    item,
                                    context.player().getInventory().getStorageContents(),
                                    plugin.settings().maxRecipes()));
                        }),
                AgentTool.readOnlyOf(
                        "craftable_now",
                        "Check storage against indexed recipes. If partial, continue with the next offset; "
                                + "prefer find_recipes for a specific item.",
                        object(integer("offset", "Cursor returned by a previous page. Omit on first call.", false)),
                        p -> plugin.recipes() != null && plugin.settings().maxRecipes() > 0,
                        ToolSupport.activity("recipes"),
                        (context, args) -> {
                            int offset = Schema.number(args, "offset", 0);
                            RecipeKnowledge.Page page;
                            try {
                                page = plugin.recipes()
                                        .page(
                                                context.player().getInventory().getStorageContents(),
                                                plugin.settings().maxRecipes(),
                                                offset);
                            } catch (IllegalArgumentException e) {
                                return ToolResult.error("Invalid offset. Start at 0 or use the previous next_offset.");
                            }
                            String status = "Page offset=" + offset + ", checked=" + page.checked()
                                    + ", unresolved=" + page.unresolved()
                                    + (page.nextOffset() >= 0 ? ", next_offset=" + page.nextOffset() : ", last page");
                            if (page.nextOffset() >= 0 || page.unresolved() > 0 || offset > 0)
                                status += ". Partial evidence only. Do not infer that nothing is craftable.";
                            else if (page.matches().isEmpty())
                                status += ". No indexed crafting recipe matched the current storage inventory.";
                            return ToolResult.ok(status + "\n" + String.join("\n", page.matches())
                                    + "\nUnlocks, workstation access and plugin vetoes are not verified.");
                        }));
    }

    static String findRecipes(
            RecipeKnowledge recipes, String target, org.bukkit.inventory.ItemStack[] storage, int limit) {
        var entries = recipes.forTarget(target);
        if (entries.isEmpty()) {
            return "No indexed crafting-table recipe for " + target
                    + ". Other recipe types and unsupported plugin recipes were not checked.";
        }
        StringBuilder out = new StringBuilder();
        if (entries.size() > limit)
            out.append("Showing only the first ")
                    .append(limit)
                    .append(" of ")
                    .append(entries.size())
                    .append(" recipes.\n");
        long deadline = System.nanoTime() + 1_000_000;
        for (var entry : entries.stream().limit(limit).toList()) {
            var match = RecipeKnowledge.match(entry.ingredients(), storage, () -> System.nanoTime() < deadline);
            out.append(entry.id())
                    .append(" -> ")
                    .append(entry.result().getType().name())
                    .append(" x")
                    .append(entry.result().getAmount())
                    .append(entry.needsTable() ? " (crafting table)" : " (2x2 grid)")
                    .append(
                            switch (match) {
                                case READY -> " READY from inventory";
                                case MISSING -> " missing ingredients";
                                case UNKNOWN -> " inventory match unknown (budget exhausted)";
                            })
                    .append("; ingredients=")
                    .append(entry.ingredients())
                    .append('\n');
        }
        return out.toString();
    }

    private GoalTools() {}
}
