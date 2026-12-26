package cn.panda.pandagpt.agent.tools;

import static cn.panda.pandagpt.agent.Schema.*;
import static cn.panda.pandagpt.agent.tools.PlayerWorkbenchTools.*;

import cn.panda.pandagpt.agent.AgentTool;
import com.google.gson.JsonObject;
import java.util.*;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

final class WorkbenchGear {
    private WorkbenchGear() {}

    static List<AgentTool> tools(WorkbenchData data) {
        return List.of(
                read(
                        "compare_gear",
                        "Compare two carried items: effective durability and enchantment differences. Does not equip.",
                        object(
                                integer("first", SLOTS + " Defaults to main hand.", false),
                                integer("second", "Other slot, defaults to 37 (offhand)", false)),
                        (p, a) -> compare(new Pack(p), a, data)),
                read(
                        "enchant_compatibility",
                        "Check each stored enchantment of a carried book against one target item for compatibility, conflicts and possible level upgrades.",
                        object(
                                integer("target", SLOTS + " Default main hand.", false),
                                integer("book", "Enchanted book slot, default offhand", false)),
                        (p, a) -> compatibility(new Pack(p), a, data)),
                read(
                        "find_enchantment",
                        "Find carried equipment or books with a specific enchantment and minimum level.",
                        object(
                                string("enchantment", "Resource key such as minecraft:mending or sharpness", true),
                                integer("min_level", "Minimum level 1-255, default 1", false)),
                        (p, a) -> find(new Pack(p), a, data)),
                read(
                        "mending_queue",
                        "Identify damaged Mending competitors in hand or armor and stowed Mending items. No repairs.",
                        object(),
                        (p, a) -> mending(new Pack(p), data)));
    }

    private static String describe(WorkbenchData data, ItemStack stack, int slot) {
        return "slot=" + slot + " " + stack.getType().name() + " durability="
                + data.wear(stack).summary();
    }

    private static String compare(Pack pack, JsonObject args, WorkbenchData data) {
        int first = pack.select(args, "first", 0), second = pack.select(args, "second", 37);
        if (first == second) throw new InvalidInput("Choose different slots.");
        ItemStack a = pack.require(first), b = pack.require(second);
        var before = data.enchants(a);
        var after = data.enchants(b);
        Set<String> keys = new TreeSet<>(before.keySet());
        keys.addAll(after.keySet());
        var differences = new StringJoiner(", ");
        for (String key : keys) {
            int left = before.getOrDefault(key, 0), right = after.getOrDefault(key, 0);
            differences.add(key + " " + left + "->" + right);
        }
        return describe(data, a, first) + " vs " + describe(data, b, second)
                + "\nEnchantment levels (first->second, 0 absent, books show stored levels): "
                + differences
                + "\nCompare suitability by task. These fields cannot predict actual damage or a custom item's value.";
    }

    private static String compatibility(Pack pack, JsonObject args, WorkbenchData data) {
        int target = pack.select(args, "target", 0), book = pack.select(args, "book", 37);
        if (target == book) throw new InvalidInput("Choose a separate book and target.");
        ItemStack base = pack.require(target), source = pack.require(book);
        if (source.getType() != Material.ENCHANTED_BOOK)
            throw new InvalidInput("The source must be an enchanted book.");
        var proposed = data.enchants(source);
        if (proposed.isEmpty()) throw new InvalidInput("This book contains no stored enchantments.");
        var current = data.enchants(base);
        var fits = data.fits(base, source);
        var out = new StringBuilder(
                "Book slot=" + book + " target=" + target + " " + base.getType().name()
                        + ". Each candidate evaluated separately against current item. Actual anvil output, cost and server rules unverified.");
        for (var e : proposed.entrySet()) {
            String id = e.getKey();
            var fit = fits.get(id);
            if (fit == null) throw new InvalidInput("Enchantment registry data unavailable.");
            int resident = current.getOrDefault(id, 0), incoming = e.getValue();
            out.append("\n")
                    .append(id)
                    .append(" on_target=")
                    .append(resident)
                    .append(" book=")
                    .append(incoming);
            if (!fit.conflicts().isEmpty()) out.append(" conflicts_with=").append(fit.conflicts());
            else if (!fit.applicable()) out.append(" incompatible");
            else if (incoming < 1 || resident < 0 || Math.max(incoming, resident) > fit.maximum())
                out.append(" nonstandard levels");
            else {
                int merged =
                        resident == incoming ? Math.min(resident + 1, fit.maximum()) : Math.max(resident, incoming);
                out.append(merged > resident ? " potential_level=" + merged : " no_upgrade");
            }
        }
        return out.toString();
    }

    private static String find(Pack pack, JsonObject args, WorkbenchData data) {
        String id = word(args, "enchantment").toLowerCase(Locale.ROOT);
        if (!id.contains(":")) id = "minecraft:" + id;
        if (!id.matches("[a-z0-9._-]+:[a-z0-9._/-]+"))
            throw new InvalidInput("Supply a valid enchantment key, for example minecraft:mending.");
        int minimum = args.has("min_level") ? number(args, "min_level", 1, 255) : 1;
        var matches = new ArrayList<String>();
        for (int slot : pack.occupied(41)) {
            var stack = pack.at(slot);
            int level = data.enchants(stack).getOrDefault(id, 0);
            if (level >= minimum)
                matches.add("slot=" + slot + " " + stack.getType().name() + " level=" + level
                        + (stack.getType() == Material.ENCHANTED_BOOK ? " stored" : " applied"));
        }
        return "Searched for exact key " + id + " min_level=" + minimum + " matches=" + matches
                + ". Empty can also mean an unknown key. " + SLOTS;
    }

    private static String mending(Pack pack, WorkbenchData data) {
        List<String> equipped = new ArrayList<>(), stowed = new ArrayList<>();
        var active = pack.equipped();
        for (int slot : pack.occupied(41)) {
            ItemStack item = pack.at(slot);
            if (item.getType() == Material.ENCHANTED_BOOK
                    || data.enchants(item).getOrDefault("minecraft:mending", 0) < 1) continue;
            var wear = data.wear(item);
            if (wear.damage() <= 0 || wear.maximum() <= 0 || wear.unbreakable()) continue;
            (active.contains(slot) ? equipped : stowed)
                    .add("slot=" + slot + " " + item.getType().name() + " damage=" + wear.damage());
        }
        return "Equipped damaged Mending candidates=" + equipped + " stowed=" + stowed + ". " + SLOTS
                + " Only hand and wearable candidates compete in the vanilla model. Hold the desired item; no guaranteed order or XP yield.";
    }
}
