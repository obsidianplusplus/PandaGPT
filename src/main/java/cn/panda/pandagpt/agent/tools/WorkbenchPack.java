package cn.panda.pandagpt.agent.tools;

import static cn.panda.pandagpt.agent.Schema.*;
import static cn.panda.pandagpt.agent.tools.PlayerWorkbenchTools.*;

import cn.panda.pandagpt.agent.AgentTool;
import com.google.gson.JsonObject;
import java.util.*;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/** Physical slots and compatible stacks. Never transfers an item. */
final class WorkbenchPack {
    private WorkbenchPack() {}

    static List<AgentTool> tools(WorkbenchData data) {
        return List.of(
                read(
                        "locate_stack",
                        "Find all player slots carrying one material, separating storage, worn and offhand. No container search.",
                        object(string("item", "Material ID or common Chinese name", true)),
                        (p, a) -> locate(new Pack(p), material(a, "item", data))),
                read(
                        "pickup_capacity",
                        "How many more identical copies of this stack fit in storage? Checks similar stacks and free slots.",
                        object(
                                integer("slot", SLOTS + " Defaults to main hand.", false),
                                integer("quantity", "Optional incoming count 1-1000000", false)),
                        WorkbenchPack::capacity),
                read(
                        "merge_stacks",
                        "Find exactly stack-compatible items to consolidate in the 36 storage slots and estimate freed slots. Plan only.",
                        object(),
                        (p, a) -> merge(p)),
                read(
                        "hotbar_plan",
                        "Suggest which carried items to keep handy for one activity and list missing roles. Never rearranges items.",
                        object(choice("activity", "Activity", true, "combat", "mining", "travel")),
                        (p, a) -> hotbar(new Pack(p), word(a, "activity"))),
                read(
                        "supply_checklist",
                        "Check several requested material totals against storage plus offhand. Combine duplicate requests. No crafting.",
                        object(array(
                                "needs",
                                "One to twelve {item,quantity} entries",
                                shape(
                                        string("item", "Material ID or common Chinese name", true),
                                        integer("quantity", "1-1000000", true)),
                                true)),
                        (p, a) -> checklist(p, a, data)));
    }

    private static String locate(Pack pack, Material m) {
        long storage = 0, off = 0, worn = 0;
        StringJoiner slots = new StringJoiner(", ");
        for (int slot : pack.occupied(41)) {
            ItemStack stack = pack.at(slot);
            if (stack.getType() != m) continue;
            if (slot < 37) storage += stack.getAmount();
            else if (slot == 37) off += stack.getAmount();
            else worn += stack.getAmount();
            slots.add(slot + " x" + stack.getAmount());
        }
        return m.name() + " storage=" + storage + " offhand=" + off + " worn=" + worn + " slots=[" + slots
                + "] main_slot=" + pack.hand + ". " + SLOTS;
    }

    private static int stackLimit(Player p, ItemStack item) {
        int limit = Math.min(p.getInventory().getMaxStackSize(), item.getMaxStackSize());
        if (limit < 1 || limit > 127) throw new InvalidInput("Unsupported stack size on this server.");
        return limit;
    }

    private static String capacity(Player p, JsonObject args) {
        var pack = new Pack(p);
        int slot = pack.select(args, "slot", 0);
        var exemplar = pack.require(slot);
        int limit = stackLimit(p, exemplar), free = 0, partial = 0;
        for (int i = 1; i <= 36; i++) {
            ItemStack existing = pack.at(i);
            if (existing == null) free++;
            else if (existing.getType() == exemplar.getType()
                    && existing.getAmount() < limit
                    && existing.isSimilar(exemplar)) partial += limit - existing.getAmount();
        }
        int capacity = limit * free + partial;
        return "slot=" + slot + " " + exemplar.getType().name() + " stack_limit=" + limit + " free_slots=" + free
                + " room_in_matching_stacks="
                + partial + " capacity=" + capacity
                + (args.has("quantity")
                        ? " overflow=" + Math.max(0, number(args, "quantity", 1, 1_000_000) - capacity)
                        : "")
                + ". Storage only. An estimate for identical items, subject to server pickup rules.";
    }

    private static String merge(Player p) {
        var pack = new Pack(p);
        var slots = pack.occupied(36);
        int[] amounts = new int[37];
        for (int i : slots) amounts[i] = pack.at(i).getAmount();
        List<String> moves = new ArrayList<>();
        int freed = 0;
        for (int i : slots) {
            if (amounts[i] == 0) continue;
            var target = pack.at(i);
            int limit = stackLimit(p, target);
            if (limit <= 1 || amounts[i] >= limit) continue;
            for (int j : slots.reversed()) {
                if (i >= j || amounts[i] == limit) break;
                if (amounts[j] < 1
                        || amounts[j] > limit
                        || pack.at(j).getType() != target.getType()
                        || !target.isSimilar(pack.at(j))) continue;
                int amount = Math.min(limit - amounts[i], amounts[j]);
                amounts[i] += amount;
                amounts[j] -= amount;
                if (amounts[j] == 0) freed++;
                moves.add(j + "->" + i + " " + target.getType().name() + " x" + amount);
            }
        }
        return "Proposed manual merges only. " + SLOTS + " free_before=" + (36 - slots.size()) + " slots_freed=" + freed
                + " free_after=" + (36 - slots.size() + freed) + " moves=" + moves;
    }

    private record Role(String label, List<String> endings) {
        boolean matches(Material material) {
            String name = material.name();
            return endings.stream().anyMatch(s -> s.startsWith("_") ? name.endsWith(s) : name.equals(s));
        }
    }

    private static Role role(String label, String... endings) {
        return new Role(label, List.of(endings));
    }

    private static String hotbar(Pack pack, String activity) {
        var pick = role("pick", "_PICKAXE");
        var bucket = role("water", "WATER_BUCKET");
        var light = role("light", "TORCH", "SOUL_TORCH", "LANTERN");
        var blade = role("weapon", "_SWORD", "_AXE", "MACE", "TRIDENT");
        var blocks = role("blocks", "DIRT", "STONE", "COBBLESTONE", "COBBLED_DEEPSLATE", "NETHERRACK", "_PLANKS");
        var snack = role(
                "food", "COOKED_BEEF", "COOKED_PORKCHOP", "GOLDEN_CARROT", "BREAD", "BAKED_POTATO", "COOKED_CHICKEN");
        List<Role> roles = switch (activity) {
            case "mining" -> List.of(pick, light, bucket, blocks, blade, snack);
            case "combat" ->
                List.of(
                        blade,
                        role("ranged", "BOW", "CROSSBOW"),
                        role("shield", "SHIELD"),
                        bucket,
                        role("emergency", "TOTEM_OF_UNDYING", "GOLDEN_APPLE", "ENCHANTED_GOLDEN_APPLE"),
                        blocks,
                        snack);
            case "travel" ->
                List.of(
                        role("direction", "COMPASS", "RECOVERY_COMPASS", "FILLED_MAP"),
                        blade,
                        pick,
                        role("boat", "_BOAT", "_RAFT"),
                        role("sleep", "_BED"),
                        blocks,
                        light,
                        snack);
            default -> throw new InvalidInput("Choose mining, combat or travel.");
        };
        StringBuilder result = new StringBuilder(
                "Manual " + activity + " suggestions. Uses common examples only. Verify before moving. " + SLOTS);
        var carried = new ArrayList<>(pack.occupied(37));
        carried.sort(Comparator.comparingInt(slot -> slot <= 9 ? 0 : slot == 37 ? 1 : 2));
        for (var role : roles) {
            result.append("\n").append(role.label).append("=");
            var slot = carried.stream()
                    .filter(s -> role.matches(pack.at(s).getType()))
                    .findFirst()
                    .orElse(null);
            if (slot == null) result.append("no common match");
            else
                result.append(pack.at(slot).getType().name())
                        .append(" slot=")
                        .append(slot)
                        .append(slot <= 9 ? " hotbar" : slot == 37 ? " offhand" : " consider moving to hotbar");
        }
        return result.toString();
    }

    private static String checklist(Player p, JsonObject args, WorkbenchData data) {
        var needs = args.get("needs");
        if (needs == null
                || !needs.isJsonArray()
                || needs.getAsJsonArray().isEmpty()
                || needs.getAsJsonArray().size() > 12) throw new InvalidInput("Supply 1-12 needs.");
        Map<Material, Integer> requested = new LinkedHashMap<>();
        for (var value : needs.getAsJsonArray()) {
            if (!value.isJsonObject() || value.getAsJsonObject().size() != 2)
                throw new InvalidInput("Each entry requires only item and quantity.");
            JsonObject row = value.getAsJsonObject();
            requested.merge(material(row, "item", data), number(row, "quantity", 1, 1_000_000), Integer::sum);
        }
        var pack = new Pack(p);
        Map<Material, Long> available = new HashMap<>();
        for (int i : pack.occupied(37)) {
            ItemStack item = pack.at(i);
            available.merge(item.getType(), (long) item.getAmount(), Long::sum);
        }
        List<String> missing = new ArrayList<>(), ready = new ArrayList<>();
        requested.forEach((m, wanted) -> {
            long have = available.getOrDefault(m, 0L);
            (wanted > have ? missing : ready)
                    .add(m.name() + " wanted=" + wanted + " carried=" + have + " missing="
                            + Math.max(0, wanted - have));
        });
        return "Storage + offhand by material. Variants combined. shortages=" + missing + " sufficient=" + ready;
    }
}
