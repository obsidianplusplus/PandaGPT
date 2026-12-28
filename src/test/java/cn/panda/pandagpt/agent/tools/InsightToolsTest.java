package cn.panda.pandagpt.agent.tools;

import static cn.panda.pandagpt.agent.tools.InsightData.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import cn.panda.pandagpt.ChatGPTIntegration;
import cn.panda.pandagpt.agent.*;
import cn.panda.pandagpt.config.Settings;
import com.google.gson.*;
import io.papermc.paper.advancement.AdvancementDisplay;
import io.papermc.paper.datacomponent.item.*;
import io.papermc.paper.datacomponent.item.consumable.ItemUseAnimation;
import io.papermc.paper.registry.set.RegistryKeySet;
import java.util.*;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import org.bukkit.*;
import org.bukkit.advancement.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Player;
import org.bukkit.entity.Pose;
import org.bukkit.inventory.*;
import org.bukkit.util.BoundingBox;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Run the actual tool bodies with detached Paper registry entries and no running server. */
class InsightToolsTest {
    private final Player p = mock(Player.class);
    private final World w = mock(World.class);
    private final Server server = mock(Server.class);
    private final UUID id = UUID.randomUUID();
    private final ToolContext ctx = new ToolContext(p, new AgentTurn(id, AgentTurn.Kind.CONVERSATION), "zh_CN");
    private final ChatGPTIntegration plugin = mock(ChatGPTIntegration.class);
    private final Settings config = mock(Settings.class);
    private final PlayerInventory inventory = mock(PlayerInventory.class);
    private final ItemStack[] items = new ItemStack[36];
    private final Map<ItemStack, Map<Property<?>, Object>> properties = new IdentityHashMap<>();
    private final InsightData data = new InsightData() {
        @Override
        @SuppressWarnings("unchecked")
        <T> T get(ItemStack i, Property<T> k) {
            return (T) properties.getOrDefault(i, Map.of()).get(k);
        }

        @Override
        Material resolve(JsonObject args) {
            return Material.valueOf(args.get("item").getAsString());
        }

        @Override
        boolean flag(Player p, Supplier<GameRule<Boolean>> key) {
            return true;
        }

        @Override
        int setting(Player p, Supplier<GameRule<Integer>> key) {
            return 50;
        }

        @Override
        double attr(Player p, Supplier<Attribute> key) {
            return 3.5;
        }
    };
    private final Map<String, AgentTool> tools =
            InsightTools.build(plugin, data).stream().collect(Collectors.toMap(AgentTool::name, t -> t));

    @BeforeEach
    void setup() {
        when(plugin.settings()).thenReturn(config);
        when(config.environmentEnabled()).thenReturn(true);
        when(p.getUniqueId()).thenReturn(id);
        when(p.getServer()).thenReturn(server);
        when(p.getWorld()).thenReturn(w);
        when(p.getInventory()).thenReturn(inventory);
        when(p.isOnline()).thenReturn(true);
        when(p.hasPermission("pandagpt.use")).thenReturn(true);
        when(inventory.getStorageContents()).thenReturn(items);
        when(inventory.getMaxStackSize()).thenReturn(64);
        when(p.getGameMode()).thenReturn(GameMode.SURVIVAL);
        when(w.getDifficulty()).thenReturn(Difficulty.HARD);
    }

    private ItemStack at(int slot, Material m, int count) {
        var s = mock(ItemStack.class);
        when(s.getType()).thenReturn(m);
        when(s.getAmount()).thenReturn(count);
        when(s.getMaxStackSize()).thenReturn(64);
        if (slot == 37) when(inventory.getItemInOffHand()).thenReturn(s);
        else if (slot == 38) when(inventory.getHelmet()).thenReturn(s);
        else items[slot - 1] = s;
        return s;
    }

    private <T> T attach(ItemStack i, Property<T> k, T v) {
        properties.computeIfAbsent(i, s -> new HashMap<>()).put(k, v);
        return v;
    }

    private static final Gson G = new Gson();

    private ToolResult call(String name, Map<String, ?> args) {
        return tools.get(name).call(ctx, G.toJsonTree(args).getAsJsonObject()).join();
    }

    private JsonObject run(String name) {
        return run(name, Map.of());
    }

    private JsonObject run(String name, Map<String, ?> args) {
        var result = call(name, args);
        assertEquals(ToolResult.State.READ, result.state(), name + " " + result.content());
        return JsonParser.parseString(result.content()).getAsJsonObject();
    }

    private JsonObject sample(String name) {
        return run(name).getAsJsonObject("inspection");
    }

    private void reject(String name, Map<String, ?> args) {
        assertEquals(ToolResult.State.ERROR, call(name, args).state(), name);
    }

    @Test
    void allSixtyFourAreOwnerOnlyAndSkipAutonomousTurns() {
        assertEquals(64, tools.size());
        var other = new ToolContext(p, new AgentTurn(UUID.randomUUID(), AgentTurn.Kind.CONVERSATION), "zh_CN");
        var auto = new ToolContext(p, new AgentTurn(id, AgentTurn.Kind.PROACTIVE), "zh_CN");
        for (var t : tools.values()) {
            assertTrue(t.available(p));
            assertFalse(t.independentRead());
            assertEquals(
                    ToolResult.State.ERROR,
                    t.call(auto, new JsonObject()).join().state());
            assertEquals(
                    ToolResult.State.ERROR,
                    t.call(other, new JsonObject()).join().state());
            reject(t.name(), Map.of("player", "someone"));
        }
        when(config.environmentEnabled()).thenReturn(false);
        assertEquals(14, tools.values().stream().filter(t -> !t.available(p)).count());
        reject("damage_rules", Map.of());
        when(p.hasPermission("pandagpt.use")).thenReturn(false);
        assertTrue(tools.values().stream().noneMatch(t -> t.available(p)));
        reject("pack_density", Map.of());
        when(p.hasPermission("pandagpt.use")).thenReturn(true);
        when(p.isOnline()).thenReturn(false);
        reject("raid_ledger", Map.of());
        verifyNoInteractions(inventory);
    }

    @Test
    void missingNonIntegralOversizedAndMixedArgumentsFailClosed() {
        reject("withdraw_plan", Map.of("amount", 1));
        reject("portal_supply", Map.of("width", 22));
        reject("beacon_base", Map.of("tiers", 1.1));
        reject("beacon_base", Map.of("tiers", "3"));
        reject("eye_supply", Map.of("reserve", -1));
        reject("armor_kit", Map.of("tier", "invalid"));
        reject("bundle_manifest", Map.of("slot", 42));
        reject("repair_inputs", Map.of());
        reject("recipe_unlock", Map.of("recipe", "myplugin:custom"));
        reject("advancement_tree", Map.of("id", "../secret"));
        reject("recent_unlocks", Map.of("limit", 13));
        reject("sleep_vote", Map.of("eligible", 0));
        reject("milestone_gap", Map.of("metric", "fish", "goal", Integer.MAX_VALUE));
    }

    @Test
    void refillAllocatesOnlyRemainingDonorsAndSortNeverTouchesHotbar() {
        var first = at(1, Material.STONE, 62);
        var second = at(2, Material.STONE, 60);
        var donor = at(11, Material.STONE, 3);
        at(22, Material.DIRT, 8);
        when(first.isSimilar(donor)).thenReturn(true);
        when(second.isSimilar(donor)).thenReturn(true);
        when(second.isSimilar(first)).thenReturn(true);
        var pressure = run("pack_density");
        assertEquals(32, pressure.get("storage_free").getAsInt());
        assertEquals(2, pressure.get("hotbar_occupied").getAsInt());
        assertEquals(
                "[[11,1,2],[11,2,1]]", run("quick_refill").get("from_to_count").toString());
        assertEquals(
                "[22,11]",
                run("cargo_sort").get("original_slots_in_destination_order").toString());
        assertEquals(
                2,
                run("stack_conflicts", Map.of("item", "STONE"))
                        .getAsJsonArray("similarity_groups")
                        .size());
        var take = run("withdraw_plan", Map.of("item", "STONE", "amount", 104, "reserve", 25));
        assertEquals(25, take.get("after").getAsInt());
        assertEquals(4, take.get("missing").getAsInt());
        verify(donor, never()).setAmount(anyInt());
    }

    @Test
    void containerManifestIsFlatAndCapped() {
        var bag = at(1, Material.BUNDLE, 1);
        var box = at(2, Material.SHULKER_BOX, 1);
        var payload = at(3, Material.COAL, 17);
        var contents = attach(bag, BUNDLE, mock(BundleContents.class));
        var carried = attach(box, BOX, mock(ItemContainerContents.class));
        when(contents.contents()).thenReturn(List.of(box, payload));
        when(carried.contents()).thenReturn(List.of(payload, payload));
        assertEquals(18, sample("bundle_manifest").get("units").getAsInt());
        assertEquals(
                34,
                run("box_manifest", Map.of("slot", 2))
                        .getAsJsonObject("inspection")
                        .get("units")
                        .getAsInt());
        when(contents.contents()).thenReturn(Collections.nCopies(257, payload));
        reject("bundle_manifest", Map.of());
    }

    @Test
    void paletteTreatsLightBlueAsOneColorAndKeepsVariantFamiliesSeparate() {
        at(1, Material.LIGHT_BLUE_WOOL, 3);
        at(2, Material.BLUE_CONCRETE, 4);
        at(37, Material.BLACK_WOOL, 1);
        var result = run("palette_coverage", Map.of("family", "wool"));
        assertEquals(14, result.getAsJsonArray("missing").size());
        assertEquals(3, result.getAsJsonObject("counts").get("LIGHT_BLUE").getAsInt());
        assertEquals(0, result.getAsJsonObject("counts").get("BLUE").getAsInt());
    }

    @Test
    void beaconCompressionKeepsMineralsSeparateAndConduitAcceptsMixedBlocks() {
        at(1, Material.GOLD_INGOT, 8);
        at(2, Material.IRON_INGOT, 10);
        at(3, Material.IRON_BLOCK, 6);
        var beacon = run("beacon_base");
        assertEquals("[9,34,83,164]", beacon.get("cumulative_blocks_per_tier").toString());
        assertEquals(157, beacon.get("missing_after_compression").getAsInt());
        at(5, Material.SEA_LANTERN, 5);
        at(6, Material.DARK_PRISMARINE, 14);
        var conduit = run("conduit_frame");
        assertEquals(0, conduit.get("missing_for_16").getAsInt());
        assertEquals(23, conduit.get("missing_for_42").getAsInt());
    }

    @Test
    void shelvesUseExistingBooksAndFuelBatchesRoundUp() {
        at(1, Material.BOOKSHELF, 13);
        at(2, Material.BOOK, 2);
        at(3, Material.PAPER, 9);
        at(37, Material.OAK_PLANKS, 8);
        var library = run("library_budget");
        assertEquals(3, library.get("paper_missing").getAsInt());
        assertEquals(4, library.get("leather_missing").getAsInt());
        assertEquals(4, library.get("planks_missing").getAsInt());
        var brew = run("brewing_charge", Map.of("bottles", 19, "steps", 3));
        assertEquals(7, brew.get("batches").getAsInt());
        assertEquals(2, brew.get("fuel_powder").getAsInt());
    }

    @Test
    void portalSeparatesCornersAndEyesConsumeSharedPowder() {
        at(1, Material.OBSIDIAN, 10);
        at(2, Material.CRYING_OBSIDIAN, 4);
        assertEquals(4, run("portal_supply").get("missing_for_full_frame").getAsInt());
        at(3, Material.ENDER_EYE, 3);
        at(4, Material.BLAZE_POWDER, 1);
        at(5, Material.BLAZE_ROD, 2);
        at(6, Material.ENDER_PEARL, 4);
        var eyes = run("eye_supply", Map.of("filled", 1, "reserve", 2));
        assertEquals(4, eyes.get("can_make_toward_target").getAsInt());
        assertEquals(3, eyes.get("extra_rods_required").getAsInt());
        assertEquals(6, eyes.get("missing_pearls").getAsInt());
    }

    @Test
    void distinguishWornArmorAndHandsFromReserve() {
        at(38, Material.IRON_HELMET, 1);
        at(10, Material.IRON_LEGGINGS, 1);
        var armor = run("armor_kit", Map.of("tier", "iron"));
        assertEquals(2, armor.getAsJsonArray("missing_for_first_set").size());
        var guard = mock(DeathProtection.class);
        for (int slot : List.of(1, 2, 37)) attach(at(slot, Material.TOTEM_OF_UNDYING, 1), RESCUE, guard);
        var hands = run("lifesaver_stock");
        assertEquals("[1,37]", hands.get("hand_slots").toString());
        assertEquals("[2]", hands.get("stored_slots").toString());
    }

    @Test
    void usefulToolWeaponAndShieldComponentsAreSeparate() {
        var item = at(1, Material.STONE_AXE, 1);
        var tool = attach(item, MINING, mock(Tool.class));
        when(tool.damagePerBlock()).thenReturn(1);
        assertEquals(1, sample("mining_component").get("damage_per_block").getAsInt());
        reject("weapon_traits", Map.of());
        var kinetic = attach(item, CHARGE, mock(KineticWeapon.class));
        when(kinetic.delayTicks()).thenReturn(12);
        assertEquals(
                12,
                sample("weapon_traits")
                        .getAsJsonObject("kinetic")
                        .get("delay_ticks")
                        .getAsInt());
        var shield = attach(item, GUARD, mock(BlocksAttacks.class));
        when(shield.blockDelaySeconds()).thenReturn(.25f);
        assertEquals(.25, sample("guard_rules").get("block_delay_seconds").getAsDouble());
    }

    @Test
    @SuppressWarnings("unchecked")
    void slotRepairEnchantAndModifierReportsUseOnlyDeclaredData() {
        var item = at(1, Material.IRON_HELMET, 1);
        var fit = attach(item, WEAR, mock(Equippable.class));
        when(fit.slot()).thenReturn(EquipmentSlot.HEAD);
        assertEquals("HEAD", sample("equip_fit").get("slot").getAsString());
        var repair = attach(item, REPAIR, mock(Repairable.class));
        RegistryKeySet<ItemType> keys = mock(RegistryKeySet.class);
        when(repair.types()).thenReturn(keys);
        attach(item, PENALTY, 7);
        assertEquals(7, sample("repair_inputs").get("prior_work_component").getAsInt());
        attach(item, MODS, mock(ItemAttributeModifiers.class));
        assertEquals(0, sample("modifier_list").get("count").getAsInt());
        var enchant = attach(item, TABLE, mock(Enchantable.class));
        when(enchant.value()).thenReturn(15);
        assertEquals(
                1,
                run("enchant_profile")
                        .getAsJsonObject("candidates")
                        .get("total_entries")
                        .getAsInt());
        assertEquals(0, run("armor_trims").get("distinct_patterns").getAsInt());
    }

    @Test
    void bookContentAndRawModelStringsStayPrivate() {
        var book = at(1, Material.WRITTEN_BOOK, 1);
        var signed = attach(book, SIGNED, mock(WrittenBookContent.class));
        when(signed.generation()).thenReturn(2);
        assertFalse(sample("book_copy").get("vanilla_generation_allows_copy").getAsBoolean());
        verify(signed, never()).author();
        verify(signed, never()).title();
        var model = attach(book, MODEL, mock(CustomModelData.class));
        when(model.strings()).thenReturn(List.of("secret-text"));
        assertFalse(sample("model_layers").toString().contains("secret-text"));
    }

    @Test
    void creativeComponentsAndConsumption() {
        var item = at(1, Material.APPLE, 1);
        var consume = attach(item, USE, mock(Consumable.class));
        when(consume.animation()).thenReturn(ItemUseAnimation.EAT);
        assertEquals("EAT", sample("consume_profile").get("animation").getAsString());
        var rocket = attach(item, ROCKET, mock(Fireworks.class));
        var star = FireworkEffect.builder()
                .withColor(Color.fromRGB(0xABCD))
                .withTrail()
                .build();
        when(rocket.effects()).thenReturn(List.of(star));
        assertTrue(sample("firework_palette").toString().contains("#00ABCD"));
        attach(item, BANNER, mock(BannerPatternLayers.class));
        attach(item, BASE, DyeColor.GREEN);
        assertEquals(
                "GREEN", sample("banner_design").get("base_color_or_material").getAsString());
        reject("pot_motifs", Map.of());
    }

    @Test
    void duplicateMapIdsAndNoDiscAssumptions() {
        var map = mock(MapId.class);
        when(map.id()).thenReturn(2);
        attach(at(1, Material.FILLED_MAP, 2), MAP, map);
        attach(at(37, Material.FILLED_MAP, 1), MAP, map);
        assertEquals(2, run("map_copies").get("extra_copies").getAsInt());
        assertEquals(0, run("disc_library").get("distinct_tracks").getAsInt());
    }

    @Test
    void personalAttributeChecksRetainFractionalMarginsAndUncertainty() {
        when(p.getBoundingBox()).thenReturn(new BoundingBox(0, 0, 0, .6, 1.8, .6));
        when(p.getPose()).thenReturn(Pose.STANDING);
        assertFalse(run("pose_fit", Map.of("height", 28)).get("fits_dimensions").getAsBoolean());
        assertEquals(
                -1.5,
                run("reach_check", Map.of("distance", 5))
                        .get("entity_range_margin")
                        .getAsDouble());
        assertEquals(
                2.5,
                run("fall_exposure", Map.of("drop", 6)).get("excess_distance").getAsDouble());
        when(p.getFoodLevel()).thenReturn(12);
        assertTrue(run("regen_diagnosis").toString().contains("hunger threshold"));
        when(p.getSentChunkKeys()).thenReturn(Set.of(5L, 6L));
        assertEquals(2, run("render_budget").get("sent_chunk_count").getAsInt());
        assertFalse(run("use_progress").get("active").getAsBoolean());
        assertTrue(run("hurt_window").has("no_damage_ticks"));
        assertTrue(run("warden_alarm").has("warning_level"));
        assertTrue(run("locator_bounds").has("receive_range"));
        assertTrue(run("underwater_work").has("submerged_mining_speed"));
    }

    @Test
    void worldReportsRespectRequestedPopulationAndOverrides() {
        assertEquals(
                4,
                run("sleep_vote", Map.of("eligible", 7))
                        .get("required_under_standard_rules")
                        .getAsInt());
        assertEquals(1L, InsightWorld.sleep(p, 0, 10).get("required_under_standard_rules"));
        assertEquals(false, InsightWorld.sleep(p, 101, 10).get("possible_by_count"));
        when(p.getPlayerWeather()).thenReturn(WeatherType.CLEAR);
        assertEquals("CLEAR", run("weather_cycle").get("personal_override").getAsString());
        for (String name :
                List.of("respawn_policy", "blast_policy", "farm_limits", "portal_wait", "spawn_policy", "damage_rules"))
            assertTrue(run(name).size() >= 4);
        verify(server, never()).getOnlinePlayers();
    }

    @Test
    void careerAggregationsAreBoundedAndHandleZeroDenominators() {
        when(p.getStatistic(Statistic.BOAT_ONE_CM)).thenReturn(150);
        when(p.getStatistic(Statistic.HORSE_ONE_CM)).thenReturn(225);
        assertEquals(3.75, run("transport_mix").get("sum_of_listed_metres").getAsDouble());
        when(p.getStatistic(Statistic.FISH_CAUGHT)).thenReturn(1000);
        var gap = run("milestone_gap", Map.of("metric", "fish", "goal", 500));
        assertEquals(1500, gap.get("next_multiple").getAsInt());
        assertEquals(0, gap.get("missing").getAsInt());
        assertEquals("undefined", run("trade_conversion").get("trades_per_talk").getAsString());
        when(p.getStatistic(Statistic.MINE_BLOCK, Material.IRON_ORE)).thenReturn(6);
        when(p.getStatistic(Statistic.MINE_BLOCK, Material.DEEPSLATE_IRON_ORE)).thenReturn(12);
        assertEquals(
                18,
                run("harvest_profile")
                        .getAsJsonObject("ranked_mined_blocks")
                        .get("IRON_ORE")
                        .getAsInt());
        assertEquals(13, run("station_history").size());
        assertTrue(run("damage_ledger").has("raw_counters"));
        assertTrue(run("survival_streak").has("since_rest_ticks"));
        assertTrue(run("raid_ledger").has("raids_triggered"));
    }

    private Advancement displayed(String id, boolean hidden) {
        var node = mock(Advancement.class);
        var display = mock(AdvancementDisplay.class);
        var key = NamespacedKey.minecraft(id);
        when(node.key()).thenReturn(key);
        when(node.getDisplay()).thenReturn(display);
        when(display.frame()).thenReturn(AdvancementDisplay.Frame.CHALLENGE);
        when(display.isHidden()).thenReturn(hidden);
        when(node.getRoot()).thenReturn(node);
        when(server.getAdvancement(key)).thenReturn(node);
        return node;
    }

    @Test
    void hiddenEntriesNeverLoadProgressOrAppearInSearch() {
        var hidden = displayed("hidden", true);
        var publicNode = displayed("visible", false);
        var progress = mock(AdvancementProgress.class);
        when(p.getAdvancementProgress(publicNode)).thenReturn(progress);
        when(server.advancementIterator())
                .thenAnswer(i -> List.of(hidden, publicNode).iterator());
        assertTrue(run("advancement_branches").toString().contains("visible 0/1"));
        assertFalse(run("challenge_totals").toString().contains("hidden"));
        reject("advancement_tree", Map.of("id", "hidden"));
        verify(p, never()).getAdvancementProgress(hidden);
        when(progress.isDone()).thenReturn(true);
        when(progress.getAwardedCriteria()).thenReturn(List.of("criterion"));
        when(progress.getDateAwarded("criterion")).thenReturn(new Date(12345));
        var recent = run("recent_unlocks");
        assertTrue(recent.toString().contains("visible"));
        assertFalse(recent.toString().contains("12345"));
    }

    @Test
    void orAlternativesCountAsOneRequirementAndCyclesStop() {
        var node = displayed("target", false);
        var progress = mock(AdvancementProgress.class);
        when(p.getAdvancementProgress(node)).thenReturn(progress);
        when(progress.getAwardedCriteria()).thenReturn(List.of("a"));
        var req = mock(AdvancementRequirements.class);
        var group = mock(AdvancementRequirement.class);
        var other = mock(AdvancementRequirement.class);
        when(node.getRequirements()).thenReturn(req);
        when(req.getRequirements()).thenReturn(List.of(group, other));
        when(group.getRequiredCriteria()).thenReturn(List.of("a", "b"));
        when(other.getRequiredCriteria()).thenReturn(List.of("c", "d"));
        assertEquals(
                1,
                run("criterion_groups", Map.of("id", "target"))
                        .get("pending_groups")
                        .getAsInt());
        when(node.getParent()).thenReturn(node);
        assertEquals(
                1,
                run("advancement_tree", Map.of("id", "minecraft:target"))
                        .getAsJsonArray("selected_to_ancestors")
                        .size());
        var key = NamespacedKey.minecraft("crafting_table");
        when(server.hasRecipe(key)).thenReturn(true);
        when(p.hasDiscoveredRecipe(key)).thenReturn(true);
        assertTrue(run("recipe_unlock", Map.of("recipe", "crafting_table"))
                .get("discovered")
                .getAsBoolean());
        verify(progress, never()).awardCriteria(anyString());
    }
}
