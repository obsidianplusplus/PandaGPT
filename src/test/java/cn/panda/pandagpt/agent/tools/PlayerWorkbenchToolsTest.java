package cn.panda.pandagpt.agent.tools;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import cn.panda.pandagpt.agent.*;
import cn.panda.pandagpt.agent.tools.WorkbenchData.*;
import com.google.gson.JsonParser;
import java.util.*;
import java.util.stream.Collectors;
import org.bukkit.Material;
import org.bukkit.Statistic;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.potion.PotionEffect;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Real slot, query, ordering and arithmetic logic with offline stand-ins only for Paper's live registry. */
class PlayerWorkbenchToolsTest {
    private final Player player = mock(Player.class);
    private final PlayerInventory inventory = mock(PlayerInventory.class);
    private final ItemStack[] storage = new ItemStack[36];
    private final UUID id = UUID.randomUUID();
    private final ToolContext ctx =
            new ToolContext(player, new AgentTurn(id, AgentTurn.Kind.CONVERSATION, "我的物品"), "zh_CN");
    private final Map<ItemStack, Map<String, Integer>> enchants = new IdentityHashMap<>();
    private final Map<ItemStack, Food> servings = new IdentityHashMap<>();
    private final Map<ItemStack, Rocket> fireworks = new IdentityHashMap<>();
    private final Map<ItemStack, Wear> damage = new IdentityHashMap<>();
    private final List<Effect> effects = new ArrayList<>();
    private final Map<String, Fit> checks = new HashMap<>();
    private final WorkbenchData data = new WorkbenchData() {
        @Override
        boolean item(Material m) {
            return m != Material.WATER;
        }

        @Override
        Map<String, Integer> enchants(ItemStack s) {
            return enchants.getOrDefault(s, Map.of());
        }

        @Override
        Map<String, Fit> fits(ItemStack target, ItemStack book) {
            return checks;
        }

        @Override
        Wear wear(ItemStack s) {
            return damage.getOrDefault(s, new Wear(100, 0, false));
        }

        @Override
        Food food(ItemStack s) {
            return servings.get(s);
        }

        @Override
        Rocket rocket(ItemStack s) {
            return fireworks.get(s);
        }

        @Override
        List<String> loaded(ItemStack s) {
            return List.of("TIPPED_ARROW");
        }

        @Override
        List<Effect> effects(Collection<PotionEffect> live) {
            return effects;
        }

        @Override
        Bottle bottle(ItemStack item) {
            return new Bottle("minecraft:swiftness", effects);
        }

        @Override
        Stat stat(Player p, String name) {
            return name.equals("armor") ? new Stat(0, 17) : new Stat(1, 1.25);
        }
    };
    private final Map<String, AgentTool> tools =
            PlayerWorkbenchTools.tools(data).stream().collect(Collectors.toMap(AgentTool::name, t -> t));

    @BeforeEach
    void setUp() {
        when(player.getUniqueId()).thenReturn(id);
        when(player.isOnline()).thenReturn(true);
        when(player.hasPermission("pandagpt.use")).thenReturn(true);
        when(player.getInventory()).thenReturn(inventory);
        when(inventory.getStorageContents()).thenReturn(storage);
        when(inventory.getHeldItemSlot()).thenReturn(2);
        when(inventory.getMaxStackSize()).thenReturn(64);
        when(inventory.getItemInMainHand()).thenAnswer(call -> storage[2]);
    }

    private ItemStack at(int slot, Material material, int count) {
        var item = mock(ItemStack.class);
        when(item.getType()).thenReturn(material);
        when(item.getAmount()).thenReturn(count);
        when(item.getMaxStackSize()).thenReturn(64);
        switch (slot) {
            case 37 -> when(inventory.getItemInOffHand()).thenReturn(item);
            case 38 -> when(inventory.getHelmet()).thenReturn(item);
            case 39 -> when(inventory.getChestplate()).thenReturn(item);
            case 40 -> when(inventory.getLeggings()).thenReturn(item);
            case 41 -> when(inventory.getBoots()).thenReturn(item);
            default -> storage[slot - 1] = item;
        }
        return item;
    }

    private ToolResult query(String key, String json) {
        return tools.get(key)
                .call(ctx, JsonParser.parseString(json).getAsJsonObject())
                .join();
    }

    private String ok(String key, String json) {
        var result = query(key, json);
        assertEquals(ToolResult.State.READ, result.state(), result.content());
        return result.content();
    }

    private String ok(String key) {
        return ok(key, "{}");
    }

    private void error(String key, String json) {
        var result = query(key, json);
        assertEquals(ToolResult.State.ERROR, result.state(), result.content());
    }

    @Test
    void allReadsArePermissionedAndPlayerScoped() {
        assertEquals(22, tools.size());
        assertTrue(PlayerWorkbenchTools.create(null).stream().allMatch(AgentTool::independentRead));
        when(player.hasPermission("pandagpt.use")).thenReturn(false);
        for (var tool : tools.values()) {
            assertFalse(tool.available(player));
            error(tool.name(), "{}");
        }
        when(player.hasPermission("pandagpt.use")).thenReturn(true);
        when(player.getUniqueId()).thenReturn(UUID.randomUUID());
        error("ranged_readiness", "{}");
        when(player.getUniqueId()).thenReturn(id);
        when(player.isOnline()).thenReturn(false);
        error("merge_stacks", "{}");
        verifyNoInteractions(inventory);
    }

    @Test
    void rejectsMalformedInputsForeignTargetsAndNonItems() {
        for (String item : List.of("unknown", "WATER", "AIR", "LEGACY_STONE", "plug:ore"))
            error("locate_stack", "{\"item\":\"" + item + "\"}");
        error("locate_stack", "{\"item\":{}}");
        error("locate_stack", "{\"item\":\"stone\",\"player\":\"other\"}");
        error("supply_checklist", "{\"needs\":[]}");
        error("supply_checklist", "{\"needs\":[{\"item\":\"stone\",\"quantity\":1.1}]}");
        error("supply_checklist", "{\"needs\":[{\"item\":\"stone\",\"quantity\":1e300}]}");
        error("supply_checklist", "{\"needs\":[" + "{\"item\":\"stone\",\"quantity\":1},".repeat(12) + "{}]}");
        error("pickup_capacity", "{\"slot\":42}");
        error("pickup_capacity", "{\"slot\":-1}");
        error("compare_gear", "{\"first\":3,\"second\":0}");
        error("hotbar_plan", "{\"activity\":\"combat;execute\"}");
        error("find_enchantment", "{\"enchantment\":\"foo:bar:extra\"}");
        error("experience_goal", "{\"level\":10001}");
        error("effect_timeline", "{\"seconds\":\"600\"}");
        error("item_history", "{}");
    }

    @Test
    void locateSeparatesEquippedAndOffhandWithoutDoubleCountingTheSelectedSlot() {
        at(3, Material.IRON_INGOT, 10);
        at(10, Material.IRON_INGOT, 4);
        at(37, Material.IRON_INGOT, 2);
        at(38, Material.IRON_INGOT, 1);
        var r = ok("locate_stack", "{\"item\":\"铁锭\"}");
        assertTrue(r.contains("storage=14 offhand=2 worn=1"), r);
        assertTrue(r.contains("main_slot=3"));
        verify(inventory, never()).getItemInMainHand();
    }

    @Test
    void partialCapacityHonorsSimilarityCustomLimitAndActualFreeSlots() {
        var sample = at(3, Material.PAPER, 5);
        var matching = at(5, Material.PAPER, 4);
        var variant = at(7, Material.PAPER, 3);
        when(sample.getMaxStackSize()).thenReturn(16);
        when(sample.isSimilar(sample)).thenReturn(true);
        when(matching.isSimilar(sample)).thenReturn(true);
        String result = ok("pickup_capacity", "{\"quantity\":560}");
        assertTrue(result.contains("free_slots=33 room_in_matching_stacks=23 capacity=551 overflow=9"), result);
        verify(variant).isSimilar(sample);
        verify(variant, never()).setAmount(anyInt());
    }

    @Test
    void mergeSimulatesPartialSourcesAndPreservesIncompatibleStacks() {
        var a = at(1, Material.OAK_LOG, 60);
        var b = at(2, Material.OAK_LOG, 20);
        var c = at(3, Material.OAK_LOG, 7);
        var variant = at(4, Material.OAK_LOG, 3);
        when(a.isSimilar(c)).thenReturn(true);
        when(b.isSimilar(c)).thenReturn(true);
        String result = ok("merge_stacks");
        assertTrue(result.contains("3->1 OAK_LOG x4") && result.contains("3->2 OAK_LOG x3"), result);
        assertTrue(result.contains("slots_freed=1"));
        assertFalse(result.contains("4->"));
        for (var item : List.of(a, b, c, variant)) verify(item, never()).setAmount(anyInt());
    }

    @Test
    void hotbarPrefersReadyMaterialsAndMarksAbsentRoles() {
        at(6, Material.STONE_PICKAXE, 1);
        at(25, Material.IRON_PICKAXE, 1);
        at(37, Material.TORCH, 8);
        at(28, Material.DIRT, 10);
        var result = ok("hotbar_plan", "{\"activity\":\"mining\"}");
        assertTrue(result.contains("STONE_PICKAXE slot=6 hotbar"));
        assertTrue(result.contains("TORCH slot=37 offhand"));
        assertTrue(result.contains("slot=28 consider moving"));
        assertTrue(result.contains("water=no common match"));
    }

    @Test
    void shoppingCoalescesAliasesAndShowsShortagesBeforeReadyItems() {
        at(4, Material.REDSTONE, 3);
        at(37, Material.REDSTONE, 5);
        at(38, Material.REDSTONE, 8);
        at(1, Material.STONE, 2);
        String result = ok("supply_checklist", """
            {"needs":[{"item":"stone","quantity":1},{"item":"redstone","quantity":4},{"item":"minecraft:redstone","quantity":6}]}
            """);
        assertTrue(result.contains("REDSTONE wanted=10 carried=8 missing=2"), result);
        assertTrue(result.indexOf("REDSTONE") < result.indexOf("STONE wanted=1 carried=2"));
    }

    @Test
    void comparisonDistinguishesDurabilityEnchantLevelsAndSlots() {
        var item = at(3, Material.DIAMOND_SWORD, 1);
        var other = at(37, Material.IRON_SWORD, 1);
        damage.put(item, new Wear(700, 100, false));
        damage.put(other, new Wear(50, 0, true));
        enchants.put(item, Map.of("minecraft:sharpness", 4));
        enchants.put(other, Map.of("minecraft:sharpness", 3, "minecraft:mending", 1));
        String result = ok("compare_gear");
        for (var key : List.of("600/700", "unbreakable", "sharpness 4->3", "mending 0->1"))
            assertTrue(result.contains(key), result);
    }

    @Test
    void bookChecksConflictApplicabilityUpgradeAndMaxLevel() {
        var target = at(3, Material.DIAMOND_PICKAXE, 1);
        at(37, Material.BOOK, 1);
        error("enchant_compatibility", "{}");
        var book = at(37, Material.ENCHANTED_BOOK, 1);
        enchants.put(target, Map.of("fortune", 2, "mending", 1));
        enchants.put(book, Map.of("fortune", 2, "mending", 1, "silk_touch", 1, "infinity", 1));
        checks.put("fortune", new Fit(true, 3, List.of()));
        checks.put("mending", new Fit(true, 1, List.of()));
        checks.put("silk_touch", new Fit(true, 1, List.of("fortune")));
        checks.put("infinity", new Fit(false, 1, List.of()));
        String result = ok("enchant_compatibility");
        for (String text : List.of("potential_level=3", "no_upgrade", "conflicts_with=[fortune]", "incompatible"))
            assertTrue(result.contains(text), result);
    }

    @Test
    void enchantmentSearchFindsAppliedOrStoredLevelsWithNamespace() {
        var helmet = at(38, Material.IRON_HELMET, 1);
        var book = at(3, Material.ENCHANTED_BOOK, 1);
        enchants.put(helmet, Map.of("minecraft:protection", 3));
        enchants.put(book, Map.of("minecraft:protection", 1));
        var all = ok("find_enchantment", "{\"enchantment\":\"protection\"}");
        assertTrue(all.contains("level=3 applied") && all.contains("level=1 stored"));
        var high = ok("find_enchantment", "{\"enchantment\":\"protection\",\"min_level\":2}");
        assertFalse(high.contains("stored"));
    }

    @Test
    void mendingSeparatesEligibleGearFromStowedStacksAndBooks() {
        for (int slot : List.of(3, 11, 37, 39)) {
            var item = at(slot, slot == 37 ? Material.ENCHANTED_BOOK : Material.DIAMOND_PICKAXE, 1);
            enchants.put(item, Map.of("minecraft:mending", 1));
            damage.put(item, new Wear(100, 10, false));
        }
        String result = ok("mending_queue");
        assertTrue(result.contains("slot=3 ") && result.contains("slot=39 ") && result.contains("stowed=[slot=11 "));
        assertFalse(result.contains("slot=37"));
    }

    @Test
    void ammoSeparatesOrdinarySpecialLoadedAndInfinity() {
        var bow = at(1, Material.BOW, 1);
        enchants.put(bow, Map.of("minecraft:infinity", 1));
        at(3, Material.CROSSBOW, 1);
        at(8, Material.TIPPED_ARROW, 30);
        at(37, Material.SPECTRAL_ARROW, 12);
        var result = ok("ranged_readiness");
        for (String part : List.of(
                "ordinary_arrows=0",
                "infinity=true",
                "loaded_up_to_5=[TIPPED_ARROW]",
                "TIPPED_ARROW=30",
                "SPECTRAL_ARROW=12")) assertTrue(result.contains(part), result);
    }

    @Test
    void defenseShowsEffectiveValuesAndOnlyRelevantEnchantments() {
        var boots = at(41, Material.IRON_BOOTS, 1);
        enchants.put(boots, Map.of("minecraft:feather_falling", 4, "minecraft:mending", 1));
        when(player.isBlocking()).thenReturn(true);
        String result = ok("defense_profile");
        assertTrue(result.contains("armor=0.000->17.000") && result.contains("blocking=true"));
        assertTrue(result.contains("boots=IRON_BOOTS minecraft:feather_falling 4"));
        assertFalse(result.contains("mending"));
    }

    @Test
    void attackSeparatesChargeAndAttributeSpeed() {
        at(3, Material.IRON_AXE, 1);
        when(player.getAttackCooldown()).thenReturn(.75f);
        when(player.getCooldownPeriod()).thenReturn(10f);
        String result = ok("attack_readiness");
        assertTrue(result.contains("IRON_AXE charge=0.750 fully_charged=false period_ticks=10.000"), result);
        assertTrue(result.contains("attack_speed=1.000->1.250"));
    }

    @Test
    void cooldownsUsePerStackKeysAndOrderByTime() {
        var pearl = at(2, Material.ENDER_PEARL, 3);
        var shield = at(37, Material.SHIELD, 1);
        at(18, Material.STONE, 6);
        when(player.getCooldown(pearl)).thenReturn(40);
        when(player.getCooldown(shield)).thenReturn(5);
        var result = ok("item_cooldowns");
        assertTrue(result.contains("40t")
                && result.contains("5t")
                && result.indexOf("SHIELD") < result.indexOf("ENDER_PEARL"));
        assertFalse(result.contains("STONE"));
    }

    @Test
    void flightDoesNotCountExplosiveOrUnknownRocketsAsPlain() {
        var chest = at(39, Material.ELYTRA, 1);
        damage.put(chest, new Wear(432, 431, false));
        at(5, Material.ELYTRA, 1);
        fireworks.put(at(1, Material.FIREWORK_ROCKET, 10), new Rocket(2, 0));
        fireworks.put(at(37, Material.FIREWORK_ROCKET, 5), new Rocket(2, 1));
        at(12, Material.FIREWORK_ROCKET, 3);
        var result = ok("flight_supplies");
        for (String part : List.of(
                "critical",
                "spare_slots=[5]",
                "plain_rockets_by_power={2=10}",
                "explosive_rockets=5",
                "unknown_rockets=3")) assertTrue(result.contains(part), result);
    }

    @Test
    void potionListIncludesOffHandAndTippedArrowsButReportsTruncation() {
        effects.add(new Effect("minecraft:speed", 2, 1800, false, false));
        at(37, Material.SPLASH_POTION, 1);
        at(4, Material.TIPPED_ARROW, 14);
        String report = ok("potion_stock");
        assertTrue(report.contains("slot=37 SPLASH_POTION"));
        assertTrue(report.contains("TIPPED_ARROW x14") && report.contains("speed level=2"));
        for (int i = 1; i <= 13; i++) at(i, Material.POTION, 1);
        assertTrue(ok("potion_stock").contains("stacks=14 shown=12"));
    }

    @Test
    void expiryAndHazardChecksSeparateInfiniteEffectsAndRecentThreats() {
        effects.add(new Effect("minecraft:speed", 1, 101, false, false));
        effects.add(new Effect("minecraft:slow_falling", 1, 100, false, false));
        effects.add(new Effect("minecraft:water_breathing", 1, -1, true, false));
        String result = ok("effect_timeline", "{\"seconds\":5}");
        assertTrue(result.contains("ending=[minecraft:slow_falling")
                && result.contains("later=[minecraft:speed")
                && result.contains("infinite=[minecraft:water_breathing"));
        when(player.getRemainingAir()).thenReturn(25);
        when(player.getMaximumAir()).thenReturn(100);
        when(player.getFireTicks()).thenReturn(-3);
        var hazard = ok("hazard_status");
        assertTrue(hazard.contains("low_air=true fire_ticks=0") && hazard.contains("slow_falling"));
        assertFalse(hazard.contains("speed"));
    }

    @Test
    void foodPrioritizesLowWasteAndSeparatesKnownOrCustomEffects() {
        when(player.getFoodLevel()).thenReturn(15);
        servings.put(at(2, Material.COOKED_BEEF, 1), new Food(8, 12, false));
        servings.put(at(3, Material.BREAD, 1), new Food(5, 6, false));
        servings.put(at(4, Material.ROTTEN_FLESH, 1), new Food(5, 6, false));
        servings.put(at(5, Material.CARROT, 1), new Food(5, 9, true));
        String report = ok("choose_food");
        assertTrue(report.indexOf("BREAD") < report.indexOf("COOKED_BEEF") && report.contains("waste=3"));
        assertFalse(report.contains("ROTTEN_FLESH") || report.contains("CARROT"));
        when(player.getFoodLevel()).thenReturn(20);
        assertTrue(ok("choose_food").contains("already full"));
    }

    @Test
    void movementProfileUsesBaseAndEffectiveAttributesAndPose() {
        when(player.isSwimming()).thenReturn(true);
        String result = ok("movement_profile");
        assertTrue(result.contains("swimming=true") && result.contains("water_efficiency=1.000->1.250"));
    }

    @Test
    void xpCurveUsesLivePointsAndRejectsInconsistentProgress() {
        assertEquals(352, WorkbenchCoach.threshold(16));
        assertEquals(394, WorkbenchCoach.threshold(17));
        assertEquals(1395, WorkbenchCoach.threshold(30));
        assertEquals(1507, WorkbenchCoach.threshold(31));
        assertEquals(1628, WorkbenchCoach.threshold(32));
        when(player.getLevel()).thenReturn(16);
        when(player.calculateTotalExperiencePoints()).thenReturn(380);
        assertTrue(ok("experience_goal").contains("points_missing=1015"));
        assertTrue(ok("experience_goal", "{\"level\":5}").contains("points_missing=0"));
        when(player.calculateTotalExperiencePoints()).thenReturn(900);
        error("experience_goal", "{}");
    }

    @Test
    void itemHistoryUsesOneMaterialAndTypedStatistics() {
        at(3, Material.IRON_PICKAXE, 1);
        when(player.getStatistic(Statistic.BREAK_ITEM, Material.IRON_PICKAXE)).thenReturn(3);
        var result = ok("item_history");
        assertTrue(result.contains("BREAK_ITEM=3"));
        assertTrue(ok("item_history", "{\"item\":\"diamond\"}").contains("DIAMOND"));
    }

    @Test
    void mobCountsAreTypedAndPlayerTargetsAreRejected() {
        when(player.getStatistic(Statistic.KILL_ENTITY, EntityType.ZOMBIE)).thenReturn(15);
        when(player.getStatistic(Statistic.ENTITY_KILLED_BY, EntityType.ZOMBIE)).thenReturn(2);
        assertTrue(ok("mob_history", "{\"mob\":\"minecraft:zombie\"}").contains("kills=15 deaths_to=2"));
        error("mob_history", "{\"mob\":\"player\"}");
        error("mob_history", "{\"mob\":\"minecart\"}");
        error("mob_history", "{\"mob\":\"not_a_mob\"}");
    }
}
