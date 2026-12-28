package cn.panda.pandagpt.agent.tools;

import static cn.panda.pandagpt.agent.Schema.*;
import static cn.panda.pandagpt.agent.tools.InsightData.*;
import static cn.panda.pandagpt.agent.tools.InsightTools.*;
import static cn.panda.pandagpt.agent.tools.PlayerWorkbenchTools.*;

import java.util.*;
import org.bukkit.Material;

final class InsightKits {
    private InsightKits() {}

    static void register(InsightTools c, InsightData data) {
        c.read(
                "beacon_base",
                "Plan a one-beacon pyramid from carried mineral blocks, with optional ingot compression. No construction.",
                (p, a) -> beacon(new Stock(new Pack(p)), value(a, "tiers", 4, 1, 4)),
                integer("tiers", "Target 1-4 tiers, default 4", false));
        c.read(
                "conduit_frame",
                "Estimate mixed prismarine and sea lantern frame progress for a conduit from carried stock.",
                (p, a) -> conduit(new Stock(new Pack(p))));
        c.read(
                "library_budget",
                "Plan bookshelves for an enchanting room from existing shelves, books, paper, leather and planks.",
                (p, a) -> library(new Stock(new Pack(p)), value(a, "shelves", 15, 1, 64)),
                integer("shelves", "Target normal shelves 1-64, default 15", false));
        c.read(
                "brewing_charge",
                "Budget brewing stand fuel and ingredient applications for batches of up to three bottles. Includes carried blaze rod conversion.",
                (p, a) -> brewing(
                        new Stock(new Pack(p)),
                        PlayerWorkbenchTools.number(a, "bottles", 1, 10000),
                        value(a, "steps", 2, 1, 16)),
                integer("bottles", "Bottles in one recipe 1-10000", true),
                integer("steps", "Ingredient stages per batch 1-16", false));
        c.read(
                "portal_supply",
                "Check carried obsidian, ignition options, optional corners and target internal dimensions for a nether portal.",
                (p, a) -> portal(new Stock(new Pack(p)), value(a, "width", 2, 2, 21), value(a, "height", 3, 3, 21)),
                integer("width", "Inside width 2-21", false),
                integer("height", "Inside height 3-21", false));
        c.read(
                "eye_supply",
                "Plan Eyes of Ender for empty portal sockets and a travel reserve. Accounts for pearls and converted rods.",
                (p, a) -> eyes(new Stock(new Pack(p)), value(a, "filled", 0, 0, 12), value(a, "reserve", 0, 0, 256)),
                integer("filled", "Already filled end portal frames 0-12", false),
                integer("reserve", "Spare eyes 0-256", false));
        c.read(
                "armor_kit",
                "Count complete spare armor sets and missing pieces of a chosen tier, separating worn slots.",
                (p, a) -> armor(new Pack(p), word(a, "tier")),
                choice(
                        "tier",
                        "Standard armor type",
                        true,
                        "leather",
                        "chainmail",
                        "copper",
                        "iron",
                        "golden",
                        "diamond",
                        "netherite"));
        c.read(
                "lifesaver_stock",
                "Find death-protection items in hands and in reserve. Do not infer invulnerability.",
                (p, a) -> rescue(new Pack(p), data));
    }

    static final class Stock {
        final Map<String, Long> units = new TreeMap<>();

        Stock(Pack pack) {
            for (int i : pack.occupied(37)) {
                var item = pack.at(i);
                units.merge(item.getType().name(), (long) item.getAmount(), Long::sum);
            }
        }

        long n(String... ids) {
            long n = 0;
            for (String id : ids) n += units.getOrDefault(id, 0L);
            return n;
        }

        long missing(long n, String... ids) {
            return Math.max(0, n - n(ids));
        }
    }

    static Map<String, Object> beacon(Stock stock, int tiers) {
        int target = 0;
        var rows = new ArrayList<Integer>();
        for (int i = 1; i <= tiers; i++) {
            int width = 2 * i + 1;
            target += width * width;
            rows.add(target);
        }
        long current = stock.n("IRON_BLOCK", "GOLD_BLOCK", "DIAMOND_BLOCK", "EMERALD_BLOCK", "NETHERITE_BLOCK");
        long possible = 0;
        for (String ingot : List.of("IRON_INGOT", "GOLD_INGOT", "DIAMOND", "EMERALD", "NETHERITE_INGOT"))
            possible += stock.n(ingot) / 9;
        return Map.of(
                "cumulative_blocks_per_tier",
                rows,
                "ready_blocks",
                current,
                "optional_extra_blocks",
                possible,
                "missing_now",
                Math.max(0, target - current),
                "missing_after_compression",
                Math.max(0, target - current - possible),
                "carried_beacons",
                stock.n("BEACON"),
                "note",
                "Excludes activation payment, sky access and placement.");
    }

    static Object conduit(Stock s) {
        long held = s.n("PRISMARINE", "PRISMARINE_BRICKS", "DARK_PRISMARINE", "SEA_LANTERN");
        return Map.of(
                "frame_blocks",
                held,
                "missing_for_16",
                Math.max(0, 16 - held),
                "missing_for_42",
                Math.max(0, 42 - held),
                "carried_conduits",
                s.n("CONDUIT"),
                "shells_to_craft_one_missing",
                s.missing(8, "NAUTILUS_SHELL"),
                "heart_to_craft_one_missing",
                s.missing(1, "HEART_OF_THE_SEA"),
                "scope",
                "No water or geometry checked.");
    }

    static Map<String, Object> library(Stock s, int target) {
        long shelves = s.n("BOOKSHELF"), left = Math.max(0, target - shelves), books = s.n("BOOK");
        long paper = s.n("PAPER"), leather = s.n("LEATHER"), makeBooks = Math.max(0, left * 3 - books);
        long planks = s.units.entrySet().stream()
                .filter(e -> e.getKey().endsWith("_PLANKS"))
                .mapToLong(e -> e.getValue())
                .sum();
        return Map.of(
                "carried_shelves",
                shelves,
                "shelves_to_build",
                left,
                "books_to_make",
                makeBooks,
                "paper_missing",
                Math.max(0, 3 * makeBooks - paper),
                "leather_missing",
                Math.max(0, makeBooks - leather),
                "planks_missing",
                Math.max(0, left * 6 - planks),
                "can_build_toward_target",
                Math.min(left, Math.min(planks / 6, (books + Math.min(paper / 3, leather)) / 3)),
                "table_carried",
                s.n("ENCHANTING_TABLE"));
    }

    static Map<String, Object> brewing(Stock s, int bottles, int stages) {
        int batches = (bottles + 2) / 3, applications = batches * stages;
        long fuel = (applications + 19) / 20, powder = s.n("BLAZE_POWDER");
        return Map.of(
                "batches",
                batches,
                "applications_per_stage",
                batches,
                "brewing_operations",
                applications,
                "fuel_powder",
                fuel,
                "additional_rods_needed_after_held_powder",
                Math.max(0, fuel - powder + 1) / 2,
                "fuel_short_in_powder_after_rods",
                Math.max(0, fuel - powder - s.n("BLAZE_ROD") * 2),
                "stands",
                s.n("BREWING_STAND"),
                "scope",
                "One recipe, empty fuel gauge. Excludes ingredients and stand crafting.");
    }

    static Map<String, Object> portal(Stock s, int width, int height) {
        int minimum = 2 * (width + height);
        return Map.of(
                "without_corners",
                minimum,
                "with_corners",
                minimum + 4,
                "regular_obsidian",
                s.n("OBSIDIAN"),
                "missing_for_minimal_frame",
                s.missing(minimum, "OBSIDIAN"),
                "missing_for_full_frame",
                s.missing(minimum + 4, "OBSIDIAN"),
                "crying_obsidian_excluded",
                s.n("CRYING_OBSIDIAN"),
                "ignition_items",
                s.n("FLINT_AND_STEEL", "FIRE_CHARGE"),
                "can_combine_flint_and_iron",
                s.n("FLINT") > 0 && s.n("IRON_INGOT") > 0);
    }

    static Map<String, Object> eyes(Stock s, int filled, int reserve) {
        long target = 12 - filled + reserve, existing = s.n("ENDER_EYE"), needed = Math.max(0, target - existing);
        long powder = s.n("BLAZE_POWDER"), pearls = s.n("ENDER_PEARL"), potential = powder + 2 * s.n("BLAZE_ROD");
        return Map.of(
                "target",
                target,
                "ready_eyes",
                existing,
                "to_make",
                needed,
                "can_make_toward_target",
                Math.min(needed, Math.min(pearls, potential)),
                "missing_pearls",
                Math.max(0, needed - pearls),
                "rods_to_convert_after_powder",
                (Math.max(0, needed - powder) + 1) / 2,
                "extra_rods_required",
                (Math.max(0, needed - potential) + 1) / 2);
    }

    static Object armor(Pack pack, String tier) {
        var spare = new TreeMap<String, Long>();
        var worn = new ArrayList<String>();
        var missing = new ArrayList<String>();
        int slot = 38;
        for (String piece : List.of("HELMET", "CHESTPLATE", "LEGGINGS", "BOOTS")) {
            String material = tier.toUpperCase(Locale.ROOT) + "_" + piece;
            if (Material.getMaterial(material) == null) throw new InvalidInput("This armor tier is unavailable.");
            long n = pack.occupied(37).stream()
                    .map(pack::at)
                    .filter(item -> material.equals(item.getType().name()))
                    .mapToLong(item -> item.getAmount())
                    .sum();
            spare.put(piece, n);
            if (pack.at(slot) != null && material.equals(pack.at(slot).getType().name())) worn.add(piece);
            else if (n == 0) missing.add(piece);
            slot++;
        }
        return Map.of(
                "matching_worn",
                worn,
                "spare_by_piece",
                spare,
                "complete_spare_sets",
                Collections.min(spare.values()),
                "missing_for_first_set",
                missing,
                "limit",
                "Material only. No durability or curse check.");
    }

    static Map<String, Object> rescue(Pack pack, InsightData data) {
        var hands = new ArrayList<Integer>();
        var spare = new ArrayList<Integer>();
        long total = 0;
        for (int slot : pack.occupied(37)) {
            var item = pack.at(slot);
            if (data.get(item, RESCUE) == null) continue;
            total += item.getAmount();
            (slot == 37 || slot == pack.hand ? hands : spare).add(slot);
        }
        return Map.of(
                "hand_slots",
                hands,
                "stored_slots",
                spare,
                "units",
                total,
                "scope",
                "Component presence only. No survival guarantee.");
    }
}
