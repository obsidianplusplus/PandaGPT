package cn.panda.pandagpt.agent.tools;

import static cn.panda.pandagpt.agent.Schema.*;

import cn.panda.pandagpt.ChatGPTIntegration;
import cn.panda.pandagpt.agent.AgentTool;
import cn.panda.pandagpt.agent.ToolResult;
import cn.panda.pandagpt.perception.GoalProgress;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.BiFunction;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/** Owner-only, bounded inventory and character diagnostics. Runs on the server thread. */
public final class PlayerWorkbenchTools {
    private PlayerWorkbenchTools() {}

    public static List<AgentTool> create(ChatGPTIntegration plugin) {
        return tools(new WorkbenchData());
    }

    static List<AgentTool> tools(WorkbenchData data) {
        var tools = new ArrayList<AgentTool>();
        tools.addAll(WorkbenchPack.tools(data));
        tools.addAll(WorkbenchGear.tools(data));
        tools.addAll(WorkbenchCombat.tools(data));
        tools.addAll(WorkbenchCoach.tools(data));
        return List.copyOf(tools);
    }

    static AgentTool read(
            String name, String description, JsonObject schema, BiFunction<Player, JsonObject, String> body) {
        var keys = schema.getAsJsonObject("properties").keySet();
        return AgentTool.readOnlyOf(
                name, description, schema, p -> p.hasPermission("pandagpt.use"), null, (ctx, args) -> {
                    var p = ctx.player();
                    if (!p.isOnline()
                            || !p.hasPermission("pandagpt.use")
                            || ctx.turn() == null
                            || !p.getUniqueId().equals(ctx.turn().player()))
                        return ToolResult.error("Only the requesting online player can be inspected.");
                    if (!keys.containsAll(args.keySet())) return ToolResult.error("Use only the listed parameters.");
                    try {
                        return ToolResult.ok(body.apply(p, args));
                    } catch (InvalidInput bad) {
                        return ToolResult.error(bad.getMessage());
                    } catch (IllegalArgumentException | UnsupportedOperationException unavailable) {
                        return ToolResult.error("The server cannot report these item or player values.");
                    }
                });
    }

    static final class InvalidInput extends IllegalArgumentException {
        InvalidInput(String msg) {
            super(msg);
        }
    }

    static String word(JsonObject args, String key) {
        var value = args.get(key);
        if (value != null
                && value.isJsonPrimitive()
                && value.getAsJsonPrimitive().isString()) {
            String word = value.getAsString();
            if (!word.isBlank() && word.length() <= 80) return word.strip();
        }
        throw new InvalidInput("Supply " + key + " as a short name.");
    }

    static int number(JsonObject args, String key, int min, int max) {
        var value = args.get(key);
        if (value != null
                && value.isJsonPrimitive()
                && value.getAsJsonPrimitive().isNumber()
                && value.getAsString().length() <= 24) {
            try {
                int n = value.getAsBigDecimal().intValueExact();
                if (n >= min && n <= max) return n;
            } catch (ArithmeticException | NumberFormatException ignored) {
            }
        }
        throw new InvalidInput("Supply " + key + " as a whole number in " + min + ".." + max + ".");
    }

    static Material material(JsonObject args, String key, WorkbenchData data) {
        String id = GoalProgress.normalize(word(args, key));
        Material m = Material.getMaterial(id);
        if (m == null || m == Material.AIR || id.startsWith("LEGACY_") || !data.item(m))
            throw new InvalidInput("Unrecognized item. Use an exact vanilla material ID.");
        return m;
    }

    static boolean empty(ItemStack item) {
        return item == null || item.getAmount() <= 0 || item.getType() == Material.AIR;
    }

    static final String SLOTS =
            "1-9 hotbar, 10-36 storage, 37 offhand, 38 helmet, 39 chest, 40 legs, 41 boots. 0=main hand.";

    /** Read each physical slot at most once per inventory snapshot. Main hand aliases one hotbar slot. */
    static final class Pack {
        private final ItemStack[] items = new ItemStack[42];
        final int hand;

        Pack(Player p) {
            var inv = p.getInventory();
            hand = inv.getHeldItemSlot() + 1;
            if (hand < 1 || hand > 9) throw new InvalidInput("The current hotbar slot is unavailable.");
            var storage = inv.getStorageContents();
            if (storage.length != 36)
                throw new InvalidInput("This inventory does not expose the usual 36 storage slots.");
            System.arraycopy(storage, 0, items, 1, 36);
            items[37] = inv.getItemInOffHand();
            items[38] = inv.getHelmet();
            items[39] = inv.getChestplate();
            items[40] = inv.getLeggings();
            items[41] = inv.getBoots();
        }

        int select(JsonObject args, String key, int fallback) {
            int slot = args.has(key) ? number(args, key, 0, 41) : fallback;
            if (slot < 0) throw new InvalidInput("Supply " + key + ". " + SLOTS);
            return slot == 0 ? hand : slot;
        }

        ItemStack at(int slot) {
            return empty(items[slot]) ? null : items[slot];
        }

        ItemStack require(int slot) {
            ItemStack stack = at(slot);
            if (stack == null) throw new InvalidInput("Slot " + slot + " is empty. " + SLOTS);
            return stack;
        }

        List<Integer> occupied(int last) {
            List<Integer> result = new ArrayList<>();
            for (int i = 1; i <= last; i++) if (at(i) != null) result.add(i);
            return result;
        }

        List<Integer> equipped() {
            return List.of(hand, 37, 38, 39, 40, 41).stream()
                    .filter(s -> at(s) != null)
                    .toList();
        }
    }

    static String decimal(double value) {
        return Double.isFinite(value) ? String.format(Locale.ROOT, "%.3f", value) : "unknown";
    }

    static String ticks(int value) {
        return value + "t (~" + decimal(value / 20.0) + "s at 20 TPS)";
    }
}
