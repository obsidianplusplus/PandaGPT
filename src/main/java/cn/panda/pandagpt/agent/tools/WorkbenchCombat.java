package cn.panda.pandagpt.agent.tools;

import static cn.panda.pandagpt.agent.Schema.object;
import static cn.panda.pandagpt.agent.tools.PlayerWorkbenchTools.*;

import cn.panda.pandagpt.agent.AgentTool;
import java.util.*;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

final class WorkbenchCombat {
    private WorkbenchCombat() {}

    static List<AgentTool> tools(WorkbenchData data) {
        return List.of(
                read(
                        "ranged_readiness",
                        "Check bow and crossbow ammunition types, loaded projectiles and Infinity conditions.",
                        object(),
                        (p, a) -> ranged(new Pack(p), data)),
                read(
                        "defense_profile",
                        "Diagnose current armor and toughness, protection enchantments, blocking and empty armor slots.",
                        object(),
                        (p, a) -> defense(p, data)),
                read(
                        "attack_readiness",
                        "Check current melee attack charge and effective attack damage and speed before the next hit.",
                        object(),
                        (p, a) -> attack(p, data)),
                read(
                        "item_cooldowns",
                        "Find carried items currently on server cooldown and when they may be usable again.",
                        object(),
                        (p, a) -> cooldowns(p)),
                read(
                        "flight_supplies",
                        "Check worn elytra and spare wings plus rockets grouped by flight duration and explosive effects.",
                        object(),
                        (p, a) -> flight(p, data)));
    }

    private static String ranged(Pack pack, WorkbenchData data) {
        Map<String, Long> ammo = new TreeMap<>();
        List<String> weapons = new ArrayList<>();
        for (int i : pack.occupied(37)) {
            ItemStack item = pack.at(i);
            switch (item.getType()) {
                case ARROW, SPECTRAL_ARROW, TIPPED_ARROW, FIREWORK_ROCKET ->
                    ammo.merge(item.getType().name(), (long) item.getAmount(), Long::sum);
                case BOW ->
                    weapons.add("bow slot=" + i + " infinity="
                            + (data.enchants(item).getOrDefault("minecraft:infinity", 0) > 0));
                case CROSSBOW -> weapons.add("crossbow slot=" + i + " loaded_up_to_5=" + data.loaded(item));
                default -> {}
            }
        }
        return "Storage + offhand. Weapons=" + weapons + " loose_ammo=" + ammo + " ordinary_arrows="
                + ammo.getOrDefault("ARROW", 0L)
                + ". For vanilla survival Infinity check ordinary arrows separately. Rockets are crossbow-specific. No shot count inferred.";
    }

    private static String defense(Player p, WorkbenchData data) {
        var pack = new Pack(p);
        var result = new StringBuilder(data.attributes(p, "armor", "toughness", "knockback_resistance"))
                .append(" blocking=")
                .append(p.isBlocking())
                .append(" absorption_hp=")
                .append(decimal(p.getAbsorptionAmount()));
        for (int slot = 38; slot <= 41; slot++) {
            result.append("\n")
                    .append(List.of("helmet", "chest", "legs", "boots").get(slot - 38))
                    .append("=");
            ItemStack item = pack.at(slot);
            if (item == null) {
                result.append("empty");
                continue;
            }
            result.append(item.getType().name());
            data.enchants(item).forEach((name, level) -> {
                if (name.endsWith("protection") || name.equals("minecraft:feather_falling"))
                    result.append(" ").append(name).append(" ").append(level);
            });
        }
        return result.append(
                        "\nEffective attributes include server modifiers. Damage source and final reduction unknown.")
                .toString();
    }

    private static String attack(Player p, WorkbenchData data) {
        ItemStack main = p.getInventory().getItemInMainHand();
        float charge = p.getAttackCooldown();
        return "Main=" + (empty(main) ? "empty" : main.getType().name()) + " charge=" + decimal(charge)
                + " fully_charged=" + (charge >= 1) + " period_ticks=" + decimal(p.getCooldownPeriod()) + " "
                + data.attributes(p, "attack_damage", "attack_speed", "sweeping_ratio")
                + ". Snapshot, not damage after criticals, enchantments, target defenses or plugin events.";
    }

    private static String cooldowns(Player p) {
        var pack = new Pack(p);
        Map<Integer, List<String>> groups = new TreeMap<>();
        for (int slot : pack.occupied(41)) {
            var item = pack.at(slot);
            int remaining = p.getCooldown(item);
            if (remaining > 0)
                groups.computeIfAbsent(remaining, n -> new ArrayList<>())
                        .add(slot + "=" + item.getType().name());
        }
        var result = new StringBuilder("Item use cooldowns, grouped by remaining ticks. " + SLOTS);
        if (groups.isEmpty()) result.append("\nNo positive cooldowns in carried slots.");
        groups.forEach((time, items) ->
                result.append("\n").append(ticks(time)).append(" ").append(items));
        return result.toString();
    }

    private static String flight(Player p, WorkbenchData data) {
        var pack = new Pack(p);
        String wings = "none";
        List<Integer> spares = new ArrayList<>();
        Map<Integer, Long> plain = new TreeMap<>();
        long explosive = 0, unknown = 0;
        for (int slot : pack.occupied(41)) {
            var item = pack.at(slot);
            if (item.getType() == Material.ELYTRA) {
                if (slot == 39) {
                    var wear = data.wear(item);
                    wings = wear.summary();
                    if (!wear.unbreakable() && wear.maximum() > 0 && wear.left() <= 1) wings += " critical";
                } else if (slot <= 37) spares.add(slot);
            } else if (slot <= 37 && item.getType() == Material.FIREWORK_ROCKET) {
                var rocket = data.rocket(item);
                if (rocket == null) unknown += item.getAmount();
                else if (rocket.effects() > 0) explosive += item.getAmount();
                else plain.merge(rocket.duration(), (long) item.getAmount(), Long::sum);
            }
        }
        return "gliding=" + p.isGliding() + " worn_elytra=" + wings + " spare_slots=" + spares
                + " plain_rockets_by_power=" + plain + " explosive_rockets="
                + explosive + " unknown_rockets=" + unknown
                + ". Prefer rockets without explosive effects. No flight time or safe landing inferred.";
    }
}
