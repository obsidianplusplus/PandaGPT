package cn.panda.pandagpt.agent.tools;

import static cn.panda.pandagpt.agent.Schema.*;
import static cn.panda.pandagpt.agent.tools.InsightData.*;
import static cn.panda.pandagpt.agent.tools.InsightTools.*;
import static cn.panda.pandagpt.agent.tools.PlayerWorkbenchTools.*;

import java.util.*;
import org.bukkit.DyeColor;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

final class InsightPack {
    private InsightPack() {}

    static void register(InsightTools c, InsightData data) {
        c.read(
                "pack_density",
                "Rank materials consuming the most storage slots; report occupied hotbar vs backpack and single-unit stacks.",
                (p, a) -> density(new Pack(p)));
        c.read(
                "stack_conflicts",
                "Group stacks of one material by actual stack compatibility. Avoid exposing custom text.",
                (p, a) -> conflicts(new Pack(p), data.resolve(a)),
                string("item", "Material ID", true));
        c.read(
                "withdraw_plan",
                "Pick source slots for a requested material amount while preserving a minimum reserve. Uses storage only. No transfer.",
                (p, a) -> withdraw(
                        new Pack(p),
                        data.resolve(a),
                        PlayerWorkbenchTools.number(a, "amount", 1, 1000000),
                        value(a, "reserve", 0, 0, 1000000)),
                string("item", "Material ID", true),
                integer("amount", "Target units 1-1000000", true),
                integer("reserve", "Leave at least 0-1000000 in storage", false));
        c.read(
                "quick_refill",
                "Plan top-ups of partial hotbar stacks from compatible backpack stacks, sharing donor amounts only once.",
                (p, a) -> refill(new Pack(p), p.getInventory().getMaxStackSize()));
        c.read(
                "cargo_sort",
                "Propose a stable backpack layout sorted by material or amount. Locks the hotbar and equipment. No moves.",
                (p, a) -> sort(new Pack(p), "amount".equals(a.has("order") ? word(a, "order") : "material")),
                choice("order", "Sort order", false, "material", "amount"));
        c.sample(
                "bundle_manifest",
                "Count item types, units and stacks inside one carried bundle. No recursive reads or weight assumptions.",
                i -> manifest(need(data.get(i, BUNDLE), "bundle").contents(), true));
        c.sample(
                "box_manifest",
                "Count material totals and occupied entries inside a carried container such as a shulker. No placed container or nested read.",
                i -> manifest(need(data.get(i, BOX), "container").contents(), false));
        c.read(
                "palette_coverage",
                "Find missing dye colors and least stocked colors in a carried building palette.",
                (p, a) -> palette(new Pack(p), word(a, "family")),
                choice(
                        "family",
                        "Material family",
                        true,
                        "wool",
                        "concrete",
                        "concrete_powder",
                        "stained_glass",
                        "terracotta",
                        "carpet",
                        "dye",
                        "banner",
                        "bed"));
    }

    static Map<String, Object> density(Pack pack) {
        Map<String, Integer> slots = new TreeMap<>();
        int hot = 0, single = 0;
        for (int i : pack.occupied(36)) {
            if (i <= 9) hot++;
            var s = pack.at(i);
            if (s.getAmount() == 1) single++;
            slots.merge(s.getType().name(), 1, Integer::sum);
        }
        int total = slots.values().stream().mapToInt(n -> n).sum();
        var top = slots.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                .limit(8)
                .map(e -> e.getKey() + "=" + e.getValue())
                .toList();
        return Map.of(
                "hotbar_occupied",
                hot,
                "backpack_occupied",
                total - hot,
                "storage_free",
                36 - total,
                "single_unit_slots",
                single,
                "distinct_materials",
                slots.size(),
                "largest_slot_counts",
                top);
    }

    static Object conflicts(Pack pack, Material material) {
        Map<Integer, List<Integer>> groups = new LinkedHashMap<>();
        for (int i : pack.occupied(36)) {
            var stack = pack.at(i);
            if (stack.getType() != material) continue;
            int representative = groups.keySet().stream()
                    .filter(j -> stack.isSimilar(pack.at(j)))
                    .findFirst()
                    .orElse(i);
            groups.computeIfAbsent(representative, k -> new ArrayList<>()).add(i);
        }
        return Map.of(
                "material",
                material.name(),
                "similarity_groups",
                groups.values(),
                "different_metadata",
                groups.size() > 1,
                "limit",
                "Groups describe similarity only. Stack caps still apply.");
    }

    static Map<String, Object> withdraw(Pack pack, Material material, int amount, int reserve) {
        var slots = pack.occupied(36).stream()
                .filter(i -> pack.at(i).getType() == material)
                .sorted(Comparator.<Integer>comparingInt(i -> pack.at(i).getAmount())
                        .reversed())
                .toList();
        long total = slots.stream().mapToLong(i -> pack.at(i).getAmount()).sum();
        int target = (int) Math.min(amount, Math.max(0, total - reserve)), left = target;
        List<List<Integer>> moves = new ArrayList<>();
        for (int slot : slots) {
            if (left == 0) break;
            int take = Math.min(left, pack.at(slot).getAmount());
            moves.add(List.of(slot, take));
            left -= take;
        }
        return Map.of(
                "available",
                total,
                "after",
                total - target,
                "missing",
                amount - target,
                "reserve_already_short",
                Math.max(0, reserve - total),
                "source_slot_and_units",
                moves,
                "caution",
                "Material only. Check custom items before moving.");
    }

    static Map<String, Object> refill(Pack pack, int limit) {
        if (limit <= 0) throw new InvalidInput("Unknown storage stack limit.");
        int[] remaining = new int[37];
        for (int i : pack.occupied(36)) remaining[i] = pack.at(i).getAmount();
        List<List<Integer>> plan = new ArrayList<>();
        for (int target = 1; target <= 9; target++) {
            var sample = pack.at(target);
            if (sample == null) continue;
            int need = Math.min(limit, sample.getMaxStackSize()) - sample.getAmount();
            for (int source = 10; need > 0 && source <= 36; source++) {
                if (remaining[source] == 0 || !sample.isSimilar(pack.at(source))) continue;
                int n = Math.min(need, remaining[source]);
                plan.add(List.of(source, target, n));
                remaining[source] -= n;
                need -= n;
            }
        }
        return Map.of("from_to_count", plan, "order", "Left to right. No empty or incompatible hotbar slots filled.");
    }

    static Object sort(Pack pack, boolean amount) {
        var occupied = pack.occupied(36).stream().filter(i -> i > 9).toList();
        var alpha =
                Comparator.<Integer, String>comparing(i -> pack.at(i).getType().name());
        var quantity =
                Comparator.<Integer>comparingInt(i -> pack.at(i).getAmount()).reversed();
        var ordered = occupied.stream()
                .sorted(amount ? quantity.thenComparing(alpha) : alpha.thenComparing(quantity))
                .toList();
        return Map.of(
                "original_slots_in_destination_order",
                ordered,
                "destinations",
                "Slots 10 through 36, unused slots at end. Desired layout only, not an in-place swap sequence.");
    }

    static Map<String, Object> manifest(List<ItemStack> contents, boolean bundle) {
        if (contents.size() > 256) throw new InvalidInput("Container exceeds the 256-entry inspection cap.");
        Map<String, Long> totals = new TreeMap<>();
        int occupied = 0;
        for (var stack : contents) {
            if (empty(stack)) continue;
            occupied++;
            totals.merge(stack.getType().name(), (long) stack.getAmount(), Long::sum);
        }
        return Map.of(
                "nonempty_entries",
                occupied,
                "units",
                totals.values().stream().mapToLong(v -> v).sum(),
                "kind",
                bundle ? "bundle" : "container",
                "materials",
                list(
                        totals.entrySet().stream()
                                .map(e -> e.getKey() + "=" + e.getValue())
                                .toList(),
                        32));
    }

    static Map<String, Object> palette(Pack pack, String family) {
        Map<String, Long> colors = new TreeMap<>();
        String suffix = "_" + family.toUpperCase(Locale.ROOT);
        for (var dye : DyeColor.values()) colors.put(dye.name(), 0L);
        for (int i : pack.occupied(37)) {
            var stack = pack.at(i);
            String name = stack.getType().name();
            if (name.endsWith(suffix))
                colors.computeIfPresent(
                        name.substring(0, name.length() - suffix.length()), (k, v) -> v + stack.getAmount());
        }
        return Map.of(
                "family",
                family,
                "counts",
                colors,
                "complete_palettes",
                Collections.min(colors.values()),
                "missing",
                colors.keySet().stream().filter(k -> colors.get(k) == 0L).toList());
    }
}
