package cn.panda.pandagpt.agent.tools;

import static cn.panda.pandagpt.agent.tools.PlayerWorkbenchTools.*;

import io.papermc.paper.datacomponent.DataComponentTypes;
import java.util.*;
import org.bukkit.Material;
import org.bukkit.attribute.Attribute;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;

/** Paper registry and data component reads, kept separate from calculations for offline tests. */
class WorkbenchData {
    record Wear(int maximum, int damage, boolean unbreakable) {
        int left() {
            return Math.clamp((long) maximum - damage, 0, Math.max(0, maximum));
        }

        String summary() {
            return unbreakable ? "unbreakable" : maximum <= 0 ? "none" : left() + "/" + maximum;
        }
    }

    record Food(int points, float saturation, boolean additionalEffects) {}

    record Effect(String id, int level, int duration, boolean infinite, boolean instant) {
        String summary() {
            return id + " level=" + level + " " + (instant ? "instant" : infinite ? "infinite" : ticks(duration));
        }
    }

    record Fit(boolean applicable, int maximum, List<String> conflicts) {}

    record Stat(double base, double current) {}

    boolean item(Material material) {
        return material.asItemType() != null;
    }

    Wear wear(ItemStack stack) {
        return new Wear(
                stack.getDataOrDefault(DataComponentTypes.MAX_DAMAGE, 0),
                stack.getDataOrDefault(DataComponentTypes.DAMAGE, 0),
                stack.hasData(DataComponentTypes.UNBREAKABLE));
    }

    Food food(ItemStack stack) {
        var food = stack.getData(DataComponentTypes.FOOD);
        if (food == null) return null;
        var use = stack.getData(DataComponentTypes.CONSUMABLE);
        return use == null
                ? null
                : new Food(
                        food.nutrition(),
                        food.saturation(),
                        !use.consumeEffects().isEmpty());
    }

    Map<Enchantment, Integer> raw(ItemStack stack) {
        var component = stack.getData(
                stack.getType() == Material.ENCHANTED_BOOK
                        ? DataComponentTypes.STORED_ENCHANTMENTS
                        : DataComponentTypes.ENCHANTMENTS);
        if (component == null) return Map.of();
        var enchants = component.enchantments();
        if (enchants.size() > 32)
            throw new InvalidInput("Oversized enchantment component. Inspect this item manually.");
        return enchants;
    }

    Map<String, Integer> enchants(ItemStack stack) {
        Map<String, Integer> result = new TreeMap<>();
        raw(stack).forEach((e, level) -> result.put(e.key().asString(), level));
        return result;
    }

    Map<String, Fit> fits(ItemStack target, ItemStack book) {
        var current = raw(target);
        Map<String, Fit> result = new TreeMap<>();
        for (Enchantment candidate : raw(book).keySet()) {
            var conflicts = current.keySet().stream()
                    .filter(e -> !e.equals(candidate))
                    .filter(e -> candidate.conflictsWith(e) || e.conflictsWith(candidate))
                    .map(e -> e.key().asString())
                    .sorted()
                    .toList();
            result.put(
                    candidate.key().asString(),
                    new Fit(
                            target.getType() == Material.ENCHANTED_BOOK || candidate.canEnchantItem(target),
                            candidate.getMaxLevel(),
                            conflicts));
        }
        return result;
    }

    List<Effect> effects(Collection<PotionEffect> values) {
        if (values.size() > 64) throw new InvalidInput("Too many effects to inspect in one query.");
        return values.stream()
                .map(e -> new Effect(
                        e.getType().key().asString(),
                        e.getAmplifier() + 1,
                        e.getDuration(),
                        e.isInfinite(),
                        e.getType().isInstant()))
                .toList();
    }

    Stat stat(Player p, String key) {
        var attribute = switch (key) {
            case "armor" -> Attribute.ARMOR;
            case "toughness" -> Attribute.ARMOR_TOUGHNESS;
            case "knockback_resistance" -> Attribute.KNOCKBACK_RESISTANCE;
            case "attack_damage" -> Attribute.ATTACK_DAMAGE;
            case "attack_speed" -> Attribute.ATTACK_SPEED;
            case "sweeping_ratio" -> Attribute.SWEEPING_DAMAGE_RATIO;
            case "movement_speed" -> Attribute.MOVEMENT_SPEED;
            case "step_height" -> Attribute.STEP_HEIGHT;
            case "jump_strength" -> Attribute.JUMP_STRENGTH;
            case "gravity" -> Attribute.GRAVITY;
            case "water_efficiency" -> Attribute.WATER_MOVEMENT_EFFICIENCY;
            case "safe_fall_distance" -> Attribute.SAFE_FALL_DISTANCE;
            default -> throw new IllegalArgumentException("Unexpected attribute");
        };
        var value = p.getAttribute(attribute);
        return value == null ? null : new Stat(value.getBaseValue(), value.getValue());
    }

    String attributes(Player p, String... names) {
        StringJoiner result = new StringJoiner(", ", "base->effective [", "]");
        for (String name : names) {
            var s = stat(p, name);
            result.add(name + "=" + (s == null ? "unknown" : decimal(s.base()) + "->" + decimal(s.current())));
        }
        return result.toString();
    }

    record Rocket(int duration, int effects) {}

    record Bottle(String base, List<Effect> effects) {}

    Rocket rocket(ItemStack item) {
        var value = item.getData(DataComponentTypes.FIREWORKS);
        return value == null
                ? null
                : new Rocket(value.flightDuration(), value.effects().size());
    }

    List<String> loaded(ItemStack weapon) {
        var data = weapon.getData(DataComponentTypes.CHARGED_PROJECTILES);
        if (data == null) return List.of();
        return data.projectiles().stream().limit(5).map(i -> i.getType().name()).toList();
    }

    Bottle bottle(ItemStack item) {
        var contents = item.getData(DataComponentTypes.POTION_CONTENTS);
        if (contents == null) return null;
        return new Bottle(
                contents.potion() == null ? "no_base" : contents.potion().key().asString(),
                effects(contents.allEffects()));
    }

    EntityType mob(String name) {
        String id =
                name.toUpperCase(Locale.ROOT).replaceFirst("^MINECRAFT:", "").replace(' ', '_');
        try {
            var kind = EntityType.valueOf(id);
            if (kind != EntityType.PLAYER && kind.isAlive()) return kind;
        } catch (IllegalArgumentException ignored) {
        }
        throw new InvalidInput("Use a living non-player mob ID, for example zombie.");
    }
}
