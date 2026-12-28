package cn.panda.pandagpt.agent.tools;

import static cn.panda.pandagpt.agent.tools.InsightData.*;
import static cn.panda.pandagpt.agent.tools.InsightTools.*;
import static cn.panda.pandagpt.agent.tools.PlayerWorkbenchTools.*;

import java.util.*;
import org.bukkit.inventory.ItemStack;

final class InsightItems {
    private InsightItems() {}

    static void register(InsightTools c, InsightData d) {
        c.sample(
                "mining_component",
                "Report the tool component's fallback speed, damage cost, rules and drop flags. Does not check a block.",
                i -> {
                    var tool = need(d.get(i, MINING), "tool");
                    var rules = tool.rules().stream()
                            .limit(8)
                            .map(r -> Map.of(
                                    "block_types",
                                    r.blocks().size(),
                                    "speed_override",
                                    Objects.toString(r.speed(), "unspecified"),
                                    "correct_drops",
                                    r.correctForDrops().name()))
                            .toList();
                    return Map.of(
                            "default_mining_speed",
                            tool.defaultMiningSpeed(),
                            "damage_per_block",
                            tool.damagePerBlock(),
                            "may_destroy_in_creative",
                            tool.canDestroyBlocksInCreative(),
                            "rule_count",
                            tool.rules().size(),
                            "first_rules",
                            rules);
                });
        c.sample(
                "weapon_traits",
                "Inspect weapon-specific reach overrides, shield disable interval, kinetic and piercing behavior.",
                i -> weapon(d, i));
        c.sample(
                "guard_rules",
                "Inspect an item's guard startup, disable scaling, coverage and damage reduction formulas.",
                i -> {
                    var block = need(d.get(i, GUARD), "blocks attacks");
                    return Map.of(
                            "block_delay_seconds",
                            block.blockDelaySeconds(),
                            "cooldown_scale",
                            block.disableCooldownScale(),
                            "rule_count",
                            block.damageReductions().size(),
                            "first_reductions",
                            block.damageReductions().stream()
                                    .limit(8)
                                    .map(r -> Map.of(
                                            "horizontal_degrees",
                                            r.horizontalBlockingAngle(),
                                            "base",
                                            r.base(),
                                            "factor",
                                            r.factor(),
                                            "types",
                                            r.type() == null ? "any" : r.type().size()))
                                    .toList());
                });
        c.sample(
                "equip_fit",
                "Check the preferred equipment slot, equip restrictions, quick swap, dispenser and on-hurt wear rules.",
                i -> {
                    var fit = need(d.get(i, WEAR), "equippable");
                    var types = fit.allowedEntities();
                    return Map.of(
                            "slot",
                            fit.slot().name(),
                            "allows_player_by_type",
                            types == null
                                    || types.values().stream()
                                            .anyMatch(k -> k.asString().equals("minecraft:player")),
                            "swappable",
                            fit.swappable(),
                            "dispensable",
                            fit.dispensable(),
                            "damaged_on_hurt",
                            fit.damageOnHurt(),
                            "equip_on_interact",
                            fit.equipOnInteract(),
                            "shearable",
                            fit.canBeSheared());
                });
        c.sample(
                "repair_inputs",
                "Find matching repair material IDs and prior anvil cost component. No final price estimate.",
                i -> {
                    var types = need(d.get(i, REPAIR), "repairable").types();
                    return Map.of(
                            "material_count",
                            types.size(),
                            "first_material_ids",
                            types.values().stream()
                                    .limit(12)
                                    .map(key -> key.asString())
                                    .toList(),
                            "prior_work_component",
                            Objects.requireNonNullElse(d.get(i, PENALTY), 0));
                });
        c.sample(
                "modifier_list",
                "List the item's attribute modifier values, operations and applicable equipment slot groups.",
                i -> {
                    var entries = need(d.get(i, MODS), "attribute modifiers").modifiers();
                    return Map.of(
                            "count",
                            entries.size(),
                            "first_entries",
                            entries.stream()
                                    .limit(12)
                                    .map(entry -> Map.of(
                                            "attribute",
                                            entry.attribute().key().asString(),
                                            "operation",
                                            entry.modifier().getOperation().name(),
                                            "amount",
                                            entry.modifier().getAmount(),
                                            "slot_group",
                                            entry.modifier().getSlotGroup().toString()))
                                    .toList());
                });
        c.read(
                "enchant_profile",
                "Rank carried enchantable items by base enchantability and separate previous anvil costs. No enchantment roll.",
                (p, a) -> enchantable(new Pack(p), d));
        c.sample(
                "consume_profile",
                "Explain one consumable's use time, food value, cooldown and leftover container. Never consumes it.",
                i -> consume(d, i));
    }

    static Map<String, Object> weapon(InsightData d, ItemStack i) {
        var out = new LinkedHashMap<String, Object>();
        var hit = d.get(i, ATTACK);
        if (hit != null)
            out.put(
                    "weapon",
                    Map.of(
                            "damage_per_attack",
                            hit.itemDamagePerAttack(),
                            "disable_guard_seconds",
                            hit.disableBlockingForSeconds()));
        var range = d.get(i, RANGE);
        if (range != null)
            out.put(
                    "item_reach",
                    Map.of(
                            "regular",
                            List.of(range.minReach(), range.maxReach()),
                            "creative",
                            List.of(range.minCreativeReach(), range.maxCreativeReach()),
                            "hitbox_margin",
                            range.hitboxMargin()));
        var kinetic = d.get(i, CHARGE);
        if (kinetic != null)
            out.put(
                    "kinetic",
                    Map.of(
                            "contact_cooldown_ticks",
                            kinetic.contactCooldownTicks(),
                            "delay_ticks",
                            kinetic.delayTicks(),
                            "damage_multiplier",
                            kinetic.damageMultiplier(),
                            "forward_movement",
                            kinetic.forwardMovement()));
        var pierce = d.get(i, PIERCE);
        if (pierce != null)
            out.put("piercing", Map.of("dismounts", pierce.dismounts(), "knockback", pierce.dealsKnockback()));
        if (out.isEmpty()) throw new InvalidInput("No weapon, reach, kinetic or piercing component.");
        return out;
    }

    static Object enchantable(Pack pack, InsightData d) {
        record Candidate(int slot, String material, int enchantability, int prior_work) {}
        List<Candidate> options = new ArrayList<>();
        for (int i : pack.occupied(41)) {
            var item = pack.at(i);
            var enchant = d.get(item, TABLE);
            if (enchant != null)
                options.add(new Candidate(
                        i,
                        item.getType().name(),
                        enchant.value(),
                        Objects.requireNonNullElse(d.get(item, PENALTY), 0)));
        }
        options.sort(Comparator.comparingInt(Candidate::enchantability).reversed());
        return Map.of(
                "candidates",
                list(options, 16),
                "scope",
                "Base component values only. Enchanted items may be ineligible for the table.");
    }

    static Map<String, Object> consume(InsightData d, ItemStack i) {
        var consume = need(d.get(i, USE), "consumable");
        var out = new LinkedHashMap<String, Object>();
        out.put("use_seconds", consume.consumeSeconds());
        out.put("animation", consume.animation().name());
        out.put("additional_effect_count", consume.consumeEffects().size());
        var food = d.get(i, FOOD_VALUE);
        if (food != null)
            out.put(
                    "food",
                    Map.of(
                            "points",
                            food.nutrition(),
                            "saturation",
                            food.saturation(),
                            "usable_when_full",
                            food.canAlwaysEat()));
        var cooldown = d.get(i, COOLDOWN);
        if (cooldown != null) out.put("cooldown_seconds", cooldown.seconds());
        var remainder = d.get(i, LEFTOVER);
        if (remainder != null)
            out.put("returns", remainder.transformInto().getType().name());
        return out;
    }
}
