package cn.panda.pandagpt.agent.tools;

import static cn.panda.pandagpt.agent.Schema.choice;
import static cn.panda.pandagpt.agent.Schema.integer;
import static cn.panda.pandagpt.agent.Schema.object;
import static cn.panda.pandagpt.agent.Schema.string;

import cn.panda.pandagpt.ChatGPTIntegration;
import cn.panda.pandagpt.agent.AgentTool;
import cn.panda.pandagpt.agent.ToolContext;
import cn.panda.pandagpt.agent.ToolResult;
import cn.panda.pandagpt.perception.GoalProgress;
import com.google.gson.JsonObject;
import java.math.BigDecimal;
import java.util.List;
import java.util.function.BiFunction;
import java.util.regex.Pattern;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.FurnaceRecipe;
import org.bukkit.inventory.ItemStack;

/** Constant-time estimates plus at most one scan of the requesting player's storage slots per tool. */
public final class PlanningTools {
    private static final int MAX_ITEMS = 1_000_000_000;
    private static final Pattern WHOLE = Pattern.compile("[0-9]{1,10}(?:\\.0{1,8})?");
    private static final String INVENTORY =
            " Counts storage slots by material only, excluding equipment, offhand and containers.";

    /** The live item registry is unavailable in offline tests. */
    record Item(Material material, boolean block, int stackSize, int burnTicks) {}

    interface Catalog {
        Item item(Material material);

        int cookingTicks(NamespacedKey key);
    }

    public static List<AgentTool> create(ChatGPTIntegration plugin) {
        return tools(new Catalog() {
            @Override
            public Item item(Material material) {
                var type = material.asItemType();
                return type == null
                        ? null
                        : new Item(material, material.isBlock(), type.getMaxStackSize(), type.getBurnDuration());
            }

            @Override
            public int cookingTicks(NamespacedKey key) {
                if (plugin.settings().maxRecipes() == 0)
                    throw new IllegalArgumentException(
                            "Recipe lookup disabled. Use an explicit cooking time if provided.");
                var recipe = plugin.getServer().getRecipe(key);
                if (!(recipe instanceof FurnaceRecipe furnace))
                    throw new IllegalArgumentException(
                            "Unknown ordinary furnace recipe. Ask for a valid ID or explicit ticks_per_input.");
                return furnace.getCookingTime();
            }
        });
    }

    static List<AgentTool> tools(Catalog catalog) {
        return List.of(
                estimate(
                        "building_materials",
                        "Count one-block-thick walls, floor, hollow shell or solid cuboid, including corners once. Add block for an inventory gap. No preview or building.",
                        object(
                                choice(
                                        "shape",
                                        "Outer dimensions in blocks. Shell includes roof and floor.",
                                        true,
                                        "walls",
                                        "floor",
                                        "shell",
                                        "solid"),
                                integer("width", "Outer width 1-1000", true),
                                integer("depth", "Outer depth 1-1000", true),
                                integer("height", "1-1000. Required except floor, whose height is 1.", false),
                                integer(
                                        "openings",
                                        "Distinct occupied positions to omit for doors/windows, default 0",
                                        false),
                                string(
                                        "block",
                                        "Optional block ID or common material name for inventory check",
                                        false)),
                        (ctx, a) -> building(ctx, a, catalog)),
                estimate(
                        "batch_budget",
                        "Estimate one input of a known trade or recipe from a supplied ratio. Target counts new output. Check actual terms separately.",
                        object(
                                integer("target", "Desired new output, 1-1000000000", true),
                                integer("output_per_batch", "Units received per batch, 1-1000000000", true),
                                integer("input_per_batch", "Units spent per batch, 1-1000000000", true),
                                string("input", "Optional payment or ingredient item for inventory check", false)),
                        (ctx, a) -> batch(ctx, a, catalog)),
                estimate(
                        "gathering_budget",
                        "Compare a total item goal with inventory and estimate gathering rounds from a player-provided yield. No tracking or reminders.",
                        object(
                                string("item", "Desired item ID or common material name", true),
                                integer("target", "Total items wanted, including current stock, 1-1000000000", true),
                                integer("per_round", "Items expected per trip or harvest, 1-1000000000", true),
                                integer("minutes_per_round", "Optional expected minutes per round, 1-1000000", false)),
                        (ctx, a) -> gathering(ctx, a, catalog)),
                estimate(
                        "storage_capacity",
                        "Estimate stacks and empty container count for identical items at the server's default stack size. No containers inspected.",
                        object(
                                string("item", "Item ID or common material name", true),
                                integer("quantity", "1-1000000000. Omit to use current carried storage count.", false),
                                integer("slots_per_container", "Usable empty slots per container, 1-1000000", true)),
                        (ctx, a) -> storage(ctx, a, catalog)),
                estimate(
                        "smelting_budget",
                        "Budget continuous ordinary furnace fuel and inventory gap. Give exactly one server recipe ID or explicit per-input cooking time. No smelting.",
                        object(
                                string("fuel", "Fuel material ID or common name", true),
                                integer("quantity", "Number of inputs to process, 1-1000000000", true),
                                string(
                                        "recipe_id",
                                        "Registered ordinary furnace recipe key, e.g. minecraft:glass",
                                        false),
                                integer("ticks_per_input", "Only when supplied, 1-1000000 ticks per operation", false)),
                        (ctx, a) -> smelting(ctx, a, catalog)));
    }

    private static AgentTool estimate(
            String name, String description, JsonObject params, BiFunction<ToolContext, JsonObject, String> body) {
        return AgentTool.readOnlyOf(name, description, params, p -> true, null, (ctx, args) -> {
            try {
                for (String parameter : args.keySet())
                    if (!params.getAsJsonObject("properties").has(parameter))
                        return ToolResult.error("Unexpected parameter. Use only the declared fields and units.");
                return ToolResult.ok(body.apply(ctx, args));
            } catch (IllegalArgumentException e) {
                return ToolResult.error(e.getMessage());
            }
        });
    }

    private static String building(ToolContext ctx, JsonObject a, Catalog catalog) {
        String shape = text(a, "shape");
        long width = integerIn(a, "width", 1, 1000);
        long depth = integerIn(a, "depth", 1, 1000);
        long height = shape.equals("floor") && !a.has("height") ? 1 : integerIn(a, "height", 1, 1000);
        if (shape.equals("floor") && height != 1) throw new IllegalArgumentException("A floor has height 1.");
        long inside = Math.max(0, width - 2) * Math.max(0, depth - 2);
        long total = switch (shape) {
            case "walls" -> (width * depth - inside) * height;
            case "shell" -> width * depth * height - inside * Math.max(0, height - 2);
            case "solid", "floor" -> width * depth * height;
            default -> throw new IllegalArgumentException("Choose walls, floor, shell or solid.");
        };
        long openings = a.has("openings") ? integerIn(a, "openings", 0, (int) total) : 0;
        long required = total - openings;
        String result = "shape=" + shape + " outer_width_depth_height=" + width + "x" + depth + "x" + height + " gross="
                + total + " openings=" + openings + " blocks_needed=" + required
                + ". Assumes one item per occupied position.";
        if (!a.has("block")) return result + " No material or inventory evaluated.";
        Item item = item(a, "block", catalog);
        if (!item.block()) throw new IllegalArgumentException("Choose a placeable block material.");
        return result + gap(ctx, item, required);
    }

    private static String batch(ToolContext ctx, JsonObject a, Catalog catalog) {
        long target = quantity(a, "target");
        long output = quantity(a, "output_per_batch");
        long input = quantity(a, "input_per_batch");
        long batches = Math.ceilDiv(target, output);
        long spent = batches * input;
        String result = "Supplied ratio " + input + " -> " + output + " batches=" + batches + " input_needed=" + spent
                + " new_output="
                + batches * output + " excess_output=" + (batches * output - target)
                + ". One input only. Does not check recipe, stock limits, discounts or availability.";
        if (!a.has("input")) return result + " Inventory not evaluated.";
        return result + gap(ctx, item(a, "input", catalog), spent);
    }

    private static String gathering(ToolContext ctx, JsonObject a, Catalog catalog) {
        long target = quantity(a, "target");
        long yieldPerRound = quantity(a, "per_round");
        Item item = item(a, "item", catalog);
        long owned = count(ctx, item);
        long remaining = Math.max(0, target - owned);
        long rounds = Math.ceilDiv(remaining, yieldPerRound);
        String time = a.has("minutes_per_round")
                ? " estimated_minutes=" + rounds * integerIn(a, "minutes_per_round", 1, 1_000_000)
                : "";
        return "item=" + item.material().name() + " target=" + target + " carried=" + owned + " missing=" + remaining
                + " expected_per_round="
                + yieldPerRound + " rounds=" + rounds + " estimated_total=" + (owned + rounds * yieldPerRound) + time
                + ". Assumes the supplied yield each round. No tracking started."
                + INVENTORY;
    }

    private static String storage(ToolContext ctx, JsonObject a, Catalog catalog) {
        Item item = item(a, "item", catalog);
        long stack = item.stackSize();
        if (stack <= 0) throw new IllegalArgumentException("Unknown default maximum stack size.");
        long slots = integerIn(a, "slots_per_container", 1, 1_000_000);
        long owned = count(ctx, item);
        long amount = a.has("quantity") ? quantity(a, "quantity") : owned;
        long stacks = Math.ceilDiv(amount, stack);
        long containers = Math.ceilDiv(stacks, slots);
        return "item=" + item.material().name() + " quantity=" + amount + " carried=" + owned + " default_stack_limit="
                + stack + " full_stacks="
                + amount / stack + " loose_items=" + amount % stack + " slots_needed=" + stacks
                + " slots_per_container="
                + slots + " containers_needed=" + containers + " unused_slots=" + (containers * slots - stacks)
                + ". Lower bound assuming empty containers and identical items. Metadata, custom stacking and placement restrictions may differ."
                + INVENTORY;
    }

    private static String smelting(ToolContext ctx, JsonObject a, Catalog catalog) {
        if (a.has("recipe_id") == a.has("ticks_per_input"))
            throw new IllegalArgumentException(
                    "Give exactly one ordinary furnace recipe_id or explicit ticks_per_input.");
        long quantity = quantity(a, "quantity");
        Item fuel = item(a, "fuel", catalog);
        if (fuel.burnTicks() <= 0)
            throw new IllegalArgumentException("This material is not registered as furnace fuel.");
        long ticks;
        String source;
        if (a.has("recipe_id")) {
            var key = NamespacedKey.fromString(text(a, "recipe_id"));
            if (key == null) throw new IllegalArgumentException("Invalid recipe_id.");
            ticks = catalog.cookingTicks(key);
            source = key.toString();
        } else {
            ticks = integerIn(a, "ticks_per_input", 1, 1_000_000);
            source = "supplied";
        }
        if (ticks <= 0) throw new IllegalArgumentException("Recipe has no positive cooking time.");
        long duration = quantity * ticks;
        long needed = Math.ceilDiv(duration, (long) fuel.burnTicks());
        return "inputs=" + quantity + " cooking_time_source=" + source + " ticks_per_input=" + ticks
                + " fuel_ticks_each="
                + fuel.burnTicks() + " total_ticks=" + duration + " fuel_needed=" + needed + " residual_burn_ticks="
                + (needed * fuel.burnTicks() - duration)
                + ". One ordinary furnace, continuous processing from cold. No check of inputs, output space or plugin changes."
                + gap(ctx, fuel, needed);
    }

    private static Item item(JsonObject args, String name, Catalog catalog) {
        String id = GoalProgress.normalize(text(args, name));
        Material material = Material.getMaterial(id);
        Item resolved = material == null || material == Material.AIR || id.startsWith("LEGACY_")
                ? null
                : catalog.item(material);
        if (resolved == null)
            throw new IllegalArgumentException(
                    "Unknown or non-item " + name + ". Use a canonical Minecraft material ID.");
        return resolved;
    }

    private static long count(ToolContext context, Item item) {
        var storage = context.player().getInventory().getStorageContents();
        if (storage == null) throw new IllegalArgumentException("Inventory unavailable.");
        long total = 0;
        for (ItemStack stack : storage)
            if (stack != null && stack.getType() == item.material()) total += Math.max(0, stack.getAmount());
        return total;
    }

    private static String gap(ToolContext ctx, Item item, long needed) {
        long owned = count(ctx, item);
        return " Material=" + item.material().name() + " carried=" + owned + " missing=" + Math.max(0, needed - owned)
                + INVENTORY;
    }

    private static String text(JsonObject args, String name) {
        var value = args.get(name);
        if (value == null
                || !value.isJsonPrimitive()
                || !value.getAsJsonPrimitive().isString()
                || value.getAsString().isBlank()
                || value.getAsString().length() > 128)
            throw new IllegalArgumentException(name + " requires a nonempty string of up to 128 characters.");
        return value.getAsString().strip();
    }

    // Bounded decimal input avoids lossy double casts, overflow and pathological exponent expansion.
    private static int integerIn(JsonObject args, String name, int min, int max) {
        var value = args.get(name);
        if (value != null && value.isJsonPrimitive()) {
            String raw = value.getAsString().strip();
            if (raw.length() <= 19 && WHOLE.matcher(raw).matches()) {
                long parsed = new BigDecimal(raw).longValueExact();
                if (parsed >= min && parsed <= max) return (int) parsed;
            }
        }
        throw new IllegalArgumentException(name + " must be a whole number from " + min + " to " + max + ".");
    }

    private static int quantity(JsonObject args, String name) {
        return integerIn(args, name, 1, MAX_ITEMS);
    }

    private PlanningTools() {}
}
