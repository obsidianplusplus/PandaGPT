package cn.panda.pandagpt.agent.tools;

import static cn.panda.pandagpt.agent.Schema.integer;
import static cn.panda.pandagpt.agent.Schema.object;
import static cn.panda.pandagpt.agent.Schema.string;
import static cn.panda.pandagpt.agent.tools.PlayerWorkbenchTools.*;

import cn.panda.pandagpt.agent.AgentTool;
import com.google.gson.JsonObject;
import java.util.*;
import org.bukkit.Material;
import org.bukkit.Statistic;
import org.bukkit.entity.Player;

final class WorkbenchCoach {
    private WorkbenchCoach() {}

    static List<AgentTool> tools(WorkbenchData data) {
        return List.of(
                read(
                        "potion_stock",
                        "Find carried potion types and formats, including custom effects and tipped arrows. Shows base effect durations.",
                        object(),
                        (p, a) -> stock(new Pack(p), data)),
                read(
                        "effect_timeline",
                        "Order active effects by expiration and separate infinite effects and those ending within a time window.",
                        object(integer("seconds", "Upcoming time window 1-3600 seconds, default 60", false)),
                        (p, a) -> timeline(
                                data.effects(p.getActivePotionEffects()),
                                a.has("seconds") ? number(a, "seconds", 1, 3600) : 60)),
                read(
                        "choose_food",
                        "Choose a carried food serving for current hunger and saturation while avoiding consumable effects and waste.",
                        object(),
                        (p, a) -> food(p, data)),
                read(
                        "hazard_status",
                        "Check remaining air, freezing and burning ticks, fall distance and relevant current protective effects.",
                        object(),
                        (p, a) -> hazards(p, data)),
                read(
                        "movement_profile",
                        "Compare current vs base movement speed, gravity, step height, jump and water attributes.",
                        object(),
                        (p, a) -> "sprinting=" + p.isSprinting() + " sneaking=" + p.isSneaking() + " swimming="
                                + p.isSwimming() + " "
                                + data.attributes(
                                        p,
                                        "movement_speed",
                                        "step_height",
                                        "jump_strength",
                                        "gravity",
                                        "water_efficiency",
                                        "safe_fall_distance")
                                + ". Attribute values, not measured travel speed or guaranteed jump or fall limits."),
                read(
                        "experience_goal",
                        "Estimate current XP point gap to a target level, taking partial progress into account.",
                        object(integer("level", "Target level 1-10000. Default 30.", false)),
                        (p, a) -> experience(p, a.has("level") ? number(a, "level", 1, 10_000) : 30)),
                read(
                        "item_history",
                        "Server lifetime counts of crafting, using, breaking, picking up and dropping one material.",
                        object(string("item", "Optional material ID. Defaults to the held item.", false)),
                        (p, a) -> itemHistory(p, a, data)),
                read(
                        "mob_history",
                        "Check lifetime kills and personal deaths attributed to a particular mob.",
                        object(string("mob", "One living non-player mob ID, for example minecraft:zombie", true)),
                        (p, a) -> {
                            var mob = data.mob(word(a, "mob"));
                            return "Server statistics for " + mob.name() + " kills="
                                    + p.getStatistic(Statistic.KILL_ENTITY, mob) + " deaths_to="
                                    + p.getStatistic(Statistic.ENTITY_KILLED_BY, mob) + ". Totals can be reset.";
                        }));
    }

    private static String stock(Pack pack, WorkbenchData data) {
        List<String> rows = new ArrayList<>();
        int count = 0;
        for (int slot : pack.occupied(37)) {
            var item = pack.at(slot);
            switch (item.getType()) {
                case POTION, SPLASH_POTION, LINGERING_POTION, TIPPED_ARROW -> {
                    count++;
                    if (rows.size() >= 12) continue;
                    var bottle = data.bottle(item);
                    String details = bottle == null
                            ? "unknown contents"
                            : bottle.base() + " effects="
                                    + bottle.effects().stream()
                                            .limit(3)
                                            .map(WorkbenchData.Effect::summary)
                                            .toList() + (bottle.effects().size() > 3 ? " more omitted" : "");
                    rows.add("slot=" + slot + " " + item.getType().name() + " x" + item.getAmount() + " " + details);
                }
                default -> {}
            }
        }
        return "Potion or arrow stacks=" + count + " shown=" + rows.size()
                + ". Raw effect durations before delivery, distance or scale modifiers. " + SLOTS + "\n"
                + String.join("\n", rows);
    }

    static String timeline(List<WorkbenchData.Effect> effects, int seconds) {
        List<String> ending = new ArrayList<>(), later = new ArrayList<>(), infinite = new ArrayList<>();
        effects.stream()
                .sorted(Comparator.comparingInt(WorkbenchData.Effect::duration).thenComparing(WorkbenchData.Effect::id))
                .forEach(e -> {
                    var group = e.infinite() ? infinite : e.duration() <= 20 * seconds ? ending : later;
                    group.add(e.summary());
                });
        return "Window=" + seconds + "s ending=" + ending + " later=" + later + " infinite=" + infinite
                + ". Current visible effects only. Durations may change after refresh.";
    }

    private record Choice(int slot, Material type, int gain, double saturation, int waste) {}

    private static final Comparator<Choice> FOOD_PRIORITY = Comparator.comparingInt(Choice::gain)
            .reversed()
            .thenComparingInt(Choice::waste)
            .thenComparing(Comparator.comparingDouble(Choice::saturation).reversed())
            .thenComparingInt(Choice::slot);
    private static final Set<String> SPECIAL_FOODS = Set.of(
            "CHICKEN",
            "ROTTEN_FLESH",
            "PUFFERFISH",
            "SPIDER_EYE",
            "POISONOUS_POTATO",
            "CHORUS_FRUIT",
            "SUSPICIOUS_STEW",
            "GOLDEN_APPLE",
            "ENCHANTED_GOLDEN_APPLE");

    private static String food(Player p, WorkbenchData data) {
        int hunger = p.getFoodLevel();
        if (hunger >= 20) return "Hunger already full. No ordinary serving needed.";
        if (hunger < 0) throw new InvalidInput("Nonstandard food meter.");
        float saturation = p.getSaturation();
        var pack = new Pack(p);
        List<Choice> candidates = new ArrayList<>();
        int excluded = 0;
        for (int slot : pack.occupied(37)) {
            var stack = pack.at(slot);
            var food = data.food(stack);
            if (food == null || food.points() < 1) continue;
            if (food.additionalEffects()
                    || SPECIAL_FOODS.contains(stack.getType().name())) {
                excluded++;
                continue;
            }
            int gain = Math.min(food.points(), 20 - hunger);
            double sat = Math.max(0, Math.min(food.saturation(), hunger + gain - saturation));
            candidates.add(new Choice(slot, stack.getType(), gain, sat, food.points() - gain));
        }
        String intro = "Hunger gap=" + (20 - hunger) + " special_or_effect_stacks_excluded=" + excluded + ". ";
        if (candidates.isEmpty()) return intro + "No ordinary candidate identified.";
        var result = new StringJoiner(
                "\n",
                intro + "Ranked by restored hunger, then less waste and more saturation. Estimates per serving.\n",
                "");
        candidates.stream()
                .sorted(FOOD_PRIORITY)
                .limit(3)
                .forEach(c -> result.add("slot=" + c.slot + " " + c.type.name() + " hunger_gain=" + c.gain + " waste="
                        + c.waste + " saturation_gain=" + decimal(c.saturation)));
        return result.toString();
    }

    private static String hazards(Player p, WorkbenchData data) {
        var useful = Set.of(
                "minecraft:water_breathing",
                "minecraft:conduit_power",
                "minecraft:fire_resistance",
                "minecraft:slow_falling",
                "minecraft:resistance");
        var protections = data.effects(p.getActivePotionEffects()).stream()
                .filter(e -> useful.contains(e.id()))
                .map(WorkbenchData.Effect::summary)
                .toList();
        int air = p.getRemainingAir(), max = p.getMaximumAir(), fire = p.getFireTicks(), frozen = p.getFreezeTicks();
        return "Air_ticks=" + air + "/" + max + " low_air=" + (max > 0 && (long) air * 4 <= max) + " fire_ticks="
                + Math.max(0, fire) + " freeze_ticks=" + frozen + "/" + p.getMaxFreezeTicks() + " fall_distance="
                + decimal(p.getFallDistance()) + " active_protection=" + protections
                + ". Exposure snapshot, not time to damage. No terrain or safety inference.";
    }

    /** Vanilla level thresholds as integral quadratics. See CraftPlayer#calculateTotalExperiencePoints. */
    static long threshold(long level) {
        if (level <= 16) return level * (level + 6);
        if (level <= 31) return (5 * level * level - 81 * level + 720) / 2;
        return (9 * level * level - 325 * level + 4440) / 2;
    }

    private static String experience(Player p, int target) {
        int current = p.getLevel();
        if (current < 0 || current > 10_000) throw new InvalidInput("Current level outside 0..10000.");
        int points = p.calculateTotalExperiencePoints();
        if (points < threshold(current) || points > threshold(current + 1))
            throw new InvalidInput("Level and point totals do not match vanilla progression.");
        long total = threshold(target);
        return "level=" + current + " current_xp=" + points + " target_level=" + target + " target_xp=" + total
                + " points_missing=" + Math.max(0, total - points)
                + ". Vanilla curve estimate. Future spending or Mending not deducted.";
    }

    private static String itemHistory(Player p, JsonObject args, WorkbenchData data) {
        Material type;
        if (args.has("item")) type = material(args, "item", data);
        else {
            var held = p.getInventory().getItemInMainHand();
            if (empty(held)) throw new InvalidInput("Hold an item or specify its material ID.");
            type = held.getType();
        }
        var out = new StringBuilder("Server lifetime totals for " + type.name() + ". May be reset. Variants combined.");
        for (var key : List.of(
                Statistic.CRAFT_ITEM, Statistic.USE_ITEM, Statistic.BREAK_ITEM, Statistic.PICKUP, Statistic.DROP))
            out.append(" ").append(key.name()).append("=").append(p.getStatistic(key, type));
        return out.toString();
    }
}
