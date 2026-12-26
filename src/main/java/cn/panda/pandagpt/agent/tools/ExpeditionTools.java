package cn.panda.pandagpt.agent.tools;

import static cn.panda.pandagpt.agent.Schema.choice;
import static cn.panda.pandagpt.agent.Schema.integer;
import static cn.panda.pandagpt.agent.Schema.integers;
import static cn.panda.pandagpt.agent.Schema.object;

import cn.panda.pandagpt.ChatGPTIntegration;
import cn.panda.pandagpt.agent.AgentTool;
import cn.panda.pandagpt.agent.ToolResult;
import cn.panda.pandagpt.i18n.Msg;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import io.papermc.paper.datacomponent.DataComponentTypes;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.BiFunction;
import java.util.function.Function;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

/** Read-only expedition checks and block coordinate calculations. No chunk loads or world searches. */
public final class ExpeditionTools {
    private ExpeditionTools() {}

    private static final Set<String> DESTINATIONS = Set.of("mining", "nether", "end", "ocean");
    private static final Set<String> CAUTION_FOODS = Set.of(
            "ROTTEN_FLESH",
            "CHICKEN",
            "PUFFERFISH",
            "SPIDER_EYE",
            "POISONOUS_POTATO",
            "SUSPICIOUS_STEW",
            "CHORUS_FRUIT");
    private static final List<String> COMPASS =
            List.of("east", "south-east", "south", "south-west", "west", "north-west", "north", "north-east");

    public static List<AgentTool> create(ChatGPTIntegration plugin) {
        return tools(ExpeditionTools::components);
    }

    /** Resolve effective components, including custom durability and nutrition supplied by the server. */
    record Components(int nutrition, int maximum, int damage, boolean unbreakable) {}

    private static Components components(ItemStack item) {
        var food = item.getData(DataComponentTypes.FOOD);
        int nutrition = food != null && item.hasData(DataComponentTypes.CONSUMABLE) ? food.nutrition() : 0;
        return new Components(
                nutrition,
                item.getDataOrDefault(DataComponentTypes.MAX_DAMAGE, 0),
                item.getDataOrDefault(DataComponentTypes.DAMAGE, 0),
                item.hasData(DataComponentTypes.UNBREAKABLE));
    }

    static List<AgentTool> tools(Function<ItemStack, Components> read) {
        return List.of(
                query(
                        "expedition_check",
                        "Compare carried supplies and equipped armor against a suggested trip checklist. Reports shortfalls, never guarantees safety.",
                        object(choice("destination", "Trip type", true, "mining", "nether", "end", "ocean")),
                        ToolSupport.activity("status"),
                        (p, a) -> {
                            String trip = option(a.get("destination"));
                            if (!DESTINATIONS.contains(trip))
                                return ToolResult.error("Choose mining, nether, end or ocean.");
                            return checklist(p, trip, read);
                        }),
                query(
                        "gear_durability",
                        "Check remaining durability for all four armor slots and both hands. Flags low durability.",
                        object(),
                        ToolSupport.activity("status"),
                        (p, a) -> durability(p.getInventory(), read)),
                query(
                        "food_supply",
                        "Count food in storage and off-hand, list nominal nutrition, separate foods with potential side effects.",
                        object(),
                        ToolSupport.activity("status"),
                        (p, a) -> {
                            Supplies pack = inspect(p.getInventory(), read);
                            return ToolResult.ok("Hunger=" + p.getFoodLevel() + "/20, saturation=" + p.getSaturation()
                                    + "\n" + pack.foodReport());
                        }),
                query(
                        "portal_coordinates",
                        "Estimate vanilla portal destination X/Z between overworld and nether. Supply all three fields or omit all for current block. No portal search or teleport.",
                        object(
                                choice("source", "Starting dimension", false, "overworld", "nether"),
                                integer("x", "Source block X", false),
                                integer("z", "Source block Z", false)),
                        null,
                        ExpeditionTools::portal),
                query(
                        "route_vector",
                        "Straight-line distance, axis differences and compass direction for two block positions in the same dimension. No pathfinding.",
                        object(
                                integers("to", "Target [X,Z] or [X,Y,Z]", true),
                                integers("from", "Same shape as to. Defaults to your current block.", false)),
                        null,
                        ExpeditionTools::vector));
    }

    private static AgentTool query(
            String name,
            String description,
            JsonObject schema,
            Msg activity,
            BiFunction<Player, JsonObject, ToolResult> compute) {
        return AgentTool.readOnlyOf(
                name, description, schema, p -> p.hasPermission("pandagpt.use"), activity, (context, args) -> {
                    Player p = context.player();
                    if (!p.isOnline()
                            || !p.hasPermission("pandagpt.use")
                            || !p.getUniqueId().equals(context.turn().player()))
                        return ToolResult.error("Player access is no longer available.");
                    return compute.apply(p, args);
                });
    }

    private static String option(JsonElement value) {
        return value != null
                        && value.isJsonPrimitive()
                        && value.getAsJsonPrimitive().isString()
                ? value.getAsString()
                : "";
    }

    private static boolean empty(ItemStack item) {
        return item == null || item.getType() == Material.AIR || item.getAmount() <= 0;
    }

    private static Map<String, ItemStack> armor(PlayerInventory inv) {
        Map<String, ItemStack> slots = new LinkedHashMap<>();
        slots.put("helmet", inv.getHelmet());
        slots.put("chestplate", inv.getChestplate());
        slots.put("leggings", inv.getLeggings());
        slots.put("boots", inv.getBoots());
        return slots;
    }

    private static ToolResult durability(PlayerInventory inv, Function<ItemStack, Components> read) {
        var slots = armor(inv);
        slots.put("main_hand", inv.getItemInMainHand());
        slots.put("off_hand", inv.getItemInOffHand());
        StringBuilder out = new StringBuilder("Equipped gear (low = at most 20% of maximum).");
        slots.forEach((slot, item) -> {
            out.append('\n').append(slot).append('=');
            if (empty(item)) {
                out.append("empty");
                return;
            }
            out.append(item.getType().name());
            var data = read.apply(item);
            if (data.unbreakable()) out.append(" unbreakable");
            else if (data.maximum() > 0) {
                int left = (int) Math.clamp((long) data.maximum() - data.damage(), 0, data.maximum());
                out.append(' ').append(left).append('/').append(data.maximum());
                if (left * 5L <= data.maximum()) out.append(" LOW");
            } else out.append(" no durability");
        });
        return ToolResult.ok(out.toString());
    }

    private static final class Supplies {
        final Map<String, Integer> carried = new TreeMap<>(), food = new TreeMap<>(), caution = new TreeMap<>();
        long nutrition;

        void add(ItemStack item, Function<ItemStack, Components> read) {
            if (empty(item)) return;
            String type = item.getType().name();
            int quantity = item.getAmount();
            carried.merge(type, quantity, Integer::sum);
            var data = read.apply(item);
            if (data.nutrition() <= 0) return;
            if (CAUTION_FOODS.contains(type)) caution.merge(type, quantity, Integer::sum);
            else {
                food.merge(type, quantity, Integer::sum);
                nutrition += (long) quantity * data.nutrition();
            }
        }

        int quantity(String suffix) {
            return carried.entrySet().stream()
                    .filter(e -> e.getKey().endsWith(suffix))
                    .mapToInt(Map.Entry::getValue)
                    .sum();
        }

        String foodReport() {
            return "Storage and off-hand food=" + food + ", nominal hunger points=" + nutrition
                    + " (before caps). Potential side effects, excluded from total=" + caution
                    + ". Custom effects and nested containers not inspected.";
        }
    }

    private static Supplies inspect(PlayerInventory inv, Function<ItemStack, Components> read) {
        Supplies stock = new Supplies();
        // The selected main-hand stack is already in storage. Armor and off-hand are separate.
        for (ItemStack item : inv.getStorageContents()) stock.add(item, read);
        stock.add(inv.getItemInOffHand(), read);
        return stock;
    }

    private static void check(StringBuilder out, String label, long have, long suggested) {
        out.append('\n')
                .append(label)
                .append(" have=")
                .append(have)
                .append(" suggested=")
                .append(suggested)
                .append(" short=")
                .append(Math.max(0, suggested - have));
    }

    private static ToolResult checklist(Player player, String trip, Function<ItemStack, Components> read) {
        var inv = player.getInventory();
        var stock = inspect(inv, read);
        var worn = armor(inv);
        StringBuilder out = new StringBuilder("Suggested ")
                .append(trip)
                .append(" checklist only. Terrain, effects, enchants and route safety unverified.\n")
                .append(stock.foodReport());
        check(out, "food_points", stock.nutrition, 20);
        out.append("\nWorn slots");
        worn.forEach((slot, item) -> out.append(' ')
                .append(slot)
                .append('=')
                .append(empty(item) ? "empty" : item.getType().name()));
        switch (trip) {
            case "mining" -> {
                check(out, "pickaxe", stock.quantity("_PICKAXE"), 1);
                check(out, "torches", stock.carried.getOrDefault("TORCH", 0), 16);
                check(out, "water_bucket", stock.carried.getOrDefault("WATER_BUCKET", 0), 1);
            }
            case "nether" -> {
                check(
                        out,
                        "gold_armor_worn",
                        worn.entrySet().stream()
                                .filter(e -> !empty(e.getValue())
                                        && e.getValue()
                                                .getType()
                                                .name()
                                                .equals("GOLDEN_" + e.getKey().toUpperCase(Locale.ROOT)))
                                .count(),
                        1);
                check(
                        out,
                        "flint_and_steel_or_fire_charge",
                        stock.carried.getOrDefault("FLINT_AND_STEEL", 0) + stock.carried.getOrDefault("FIRE_CHARGE", 0),
                        1);
                check(out, "pickaxe", stock.quantity("_PICKAXE"), 1);
            }
            case "end" -> {
                check(out, "water_bucket", stock.carried.getOrDefault("WATER_BUCKET", 0), 1);
                check(
                        out,
                        "bow_or_crossbow",
                        stock.carried.getOrDefault("BOW", 0) + stock.carried.getOrDefault("CROSSBOW", 0),
                        1);
                check(out, "arrows", stock.quantity("ARROW"), 16);
            }
            case "ocean" -> {
                check(out, "boat_or_raft", stock.quantity("_BOAT") + stock.quantity("_RAFT"), 1);
                out.append("\nCheck air supply separately. No underwater breathing duration inferred.");
                check(out, "doors", stock.quantity("_DOOR"), 1);
            }
            default -> throw new IllegalArgumentException("Unknown destination");
        }
        return ToolResult.ok(out.toString());
    }

    private static Integer coordinate(JsonElement e) {
        if (e == null
                || !e.isJsonPrimitive()
                || !e.getAsJsonPrimitive().isNumber()
                || e.getAsString().length() > 32) return null;
        try {
            int value = e.getAsBigDecimal().intValueExact();
            return Math.abs((long) value) <= 30_000_000 ? value : null;
        } catch (ArithmeticException | NumberFormatException ignored) {
            return null;
        }
    }

    private static ToolResult portal(Player p, JsonObject a) {
        String source;
        int x, z;
        if (a.size() == 0) {
            var loc = p.getLocation();
            source = switch (p.getWorld().getEnvironment()) {
                case NORMAL -> "overworld";
                case NETHER -> "nether";
                default -> "";
            };
            x = loc.getBlockX();
            z = loc.getBlockZ();
        } else {
            Integer px = coordinate(a.get("x")), pz = coordinate(a.get("z"));
            if (px == null || pz == null)
                return ToolResult.error("Supply source, x and z together as a dimension and two block integers.");
            x = px;
            z = pz;
            source = option(a.get("source"));
        }
        boolean fromOverworld = source.equals("overworld");
        if (!fromOverworld && !source.equals("nether"))
            return ToolResult.error("Only overworld and nether have this vanilla conversion.");
        long dx = fromOverworld ? Math.floorDiv(x, 8) : 8L * x;
        long dz = fromOverworld ? Math.floorDiv(z, 8) : 8L * z;
        if (Math.abs(dx) > 30_000_000 || Math.abs(dz) > 30_000_000)
            return ToolResult.error("Converted point outside the supported coordinate range.");
        return ToolResult.ok(
                source + " X=" + x + " Z=" + z + " -> " + (fromOverworld ? "nether" : "overworld") + " X=" + dx + " Z="
                        + dz
                        + ". Vanilla 8:1 block estimate. Do not scale Y. Portal pairing, custom scales, borders and safe ground unverified.");
    }

    private record Point(int x, Integer y, int z) {}

    private static Point parsePoint(JsonElement e) {
        if (e == null || !e.isJsonArray()) return null;
        var values = e.getAsJsonArray();
        if (values.size() != 2 && values.size() != 3) return null;
        Integer x = coordinate(values.get(0)), z = coordinate(values.get(values.size() - 1));
        Integer y = values.size() == 3 ? coordinate(values.get(1)) : null;
        if (x == null || z == null || (values.size() == 3 && y == null)) return null;
        return new Point(x, y, z);
    }

    private static ToolResult vector(Player p, JsonObject a) {
        Point to = parsePoint(a.get("to"));
        if (to == null) return ToolResult.error("Target must contain two or three integer coordinates.");
        Point from;
        if (a.has("from")) from = parsePoint(a.get("from"));
        else {
            var loc = p.getLocation();
            from = new Point(loc.getBlockX(), to.y == null ? null : loc.getBlockY(), loc.getBlockZ());
        }
        if (from == null || (from.y == null) != (to.y == null))
            return ToolResult.error("Use the same coordinate format for both points.");
        long x = (long) to.x - from.x, z = (long) to.z - from.z;
        double horizontal = Math.hypot(x, z);
        String direction =
                horizontal == 0 ? "none" : COMPASS.get(Math.floorMod(Math.round(Math.atan2(z, x) * 4 / Math.PI), 8));
        String result = String.format(
                Locale.ROOT, "dx=%d dz=%d horizontal=%.2f blocks direction=%s", x, z, horizontal, direction);
        if (to.y != null) {
            long y = (long) to.y - from.y;
            result += String.format(Locale.ROOT, " dy=%d straight_3d=%.2f blocks", y, Math.hypot(horizontal, y));
        }
        return ToolResult.ok(result + ". Same-dimension geometry only. Terrain and passability unverified.");
    }
}
