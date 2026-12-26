package cn.panda.pandagpt.agent.tools;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import cn.panda.pandagpt.ChatGPTIntegration;
import cn.panda.pandagpt.agent.*;
import cn.panda.pandagpt.agent.tools.PlanningTools.Item;
import com.google.gson.JsonParser;
import java.util.UUID;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class PlanningToolsTest {
    private final Player player = mock(Player.class);
    private final PlayerInventory inventory = mock(PlayerInventory.class);
    private final ToolContext context =
            new ToolContext(player, new AgentTurn(UUID.randomUUID(), AgentTurn.Kind.CONVERSATION, "核对材料"), "zh_CN");
    private final ToolRegistry tools = new ToolRegistry();

    @BeforeEach
    void setup() {
        when(player.getInventory()).thenReturn(inventory);
        stock(Material.COBBLESTONE, 34);
        tools.register(PlanningTools.tools(new PlanningTools.Catalog() {
            public Item item(Material material) {
                return switch (material) {
                    case COBBLESTONE -> new Item(material, true, 64, 0);
                    case DIAMOND_PICKAXE -> new Item(material, false, 1, 0);
                    case COAL -> new Item(material, false, 64, 1600);
                    case ENDER_PEARL -> new Item(material, false, 16, 0);
                    default -> null;
                };
            }

            public int cookingTicks(NamespacedKey key) {
                if (!key.equals(NamespacedKey.minecraft("glass")))
                    throw new IllegalArgumentException("Unknown recipe.");
                return 200;
            }
        }));
    }

    private void stock(Material material, int count) {
        var stack = mock(ItemStack.class);
        when(stack.getType()).thenReturn(material);
        when(stack.getAmount()).thenReturn(count);
        when(inventory.getStorageContents()).thenReturn(new ItemStack[] {null, stack, null});
    }

    private ToolResult invoke(String tool, String args) {
        return tools.get(tool)
                .call(context, JsonParser.parseString(args).getAsJsonObject())
                .join();
    }

    private void check(String tool, String args, String... expected) {
        var result = invoke(tool, args);
        assertEquals(ToolResult.State.READ, result.state(), result::content);
        for (String part : expected) assertTrue(result.content().contains(part), result::content);
    }

    private void error(String tool, String args) {
        var result = invoke(tool, args);
        assertEquals(ToolResult.State.ERROR, result.state(), result::content);
    }

    @Test
    void allAreIndependentEstimatesWithNoWorldOrContainerAccess() {
        var entries = PlanningTools.create(mock(ChatGPTIntegration.class));
        assertEquals(5, entries.size());
        for (var entry : entries) {
            assertTrue(entry.independentRead());
            assertTrue(entry.available(player));
            assertNotNull(tools.get(entry.name()));
            error(entry.name(), "{}");
        }
        verifyNoInteractions(player, inventory);
    }

    @Test
    void wallsCornersAndOpeningsCountOnceAndOnlyStorageIsRead() {
        check("building_materials", """
            {"shape":"walls","width":5,"depth":4,"height":3,"openings":2,"block":"圆石"}
            """, "gross=42", "blocks_needed=40", "carried=34", "missing=6");
        verify(player).getInventory();
        verify(inventory).getStorageContents();
        verifyNoMoreInteractions(player, inventory);
    }

    @Test
    void shellHandlesThinDimensionsAndFloorRejectsExtraLayers() {
        check("building_materials", """
            {"shape":"shell","width":5,"depth":4,"height":3}
            """, "blocks_needed=54");
        check("building_materials", """
            {"shape":"shell","width":1,"depth":8,"height":3}
            """, "blocks_needed=24");
        check("building_materials", """
            {"shape":"floor","width":11,"depth":9}
            """, "blocks_needed=99");
        check("building_materials", """
            {"shape":"solid","width":1000,"depth":1000,"height":1000}
            """, "blocks_needed=1000000000");
        error("building_materials", """
            {"shape":"floor","width":5,"depth":5,"height":2}
            """);
        error("building_materials", """
            {"shape":"walls","width":4,"depth":4,"height":1,"openings":13}
            """);
        error("building_materials", """
            {"shape":"floor","width":4,"depth":4,"block":"钻石镐"}
            """);
        verifyNoInteractions(inventory);
    }

    @Test
    void batchesRoundUpAndRetainLongProducts() {
        check("batch_budget", """
            {"target":13,"input_per_batch":12,"output_per_batch":6,"input":"minecraft:cobblestone"}
            """, "batches=3", "input_needed=36", "new_output=18", "excess_output=5", "missing=2");
        check("batch_budget", """
            {"target":1000000000,"input_per_batch":1000000000,"output_per_batch":1}
            """, "input_needed=1000000000000000000");
    }

    @Test
    void gatheringStartsFromActualStockAndStopsAtTarget() {
        check("gathering_budget", """
            {"item":"cobblestone","target":64,"per_round":"14.0","minutes_per_round":7}
            """, "missing=30", "rounds=3", "estimated_minutes=21", "estimated_total=76");
        check("gathering_budget", """
            {"item":"cobblestone","target":15,"per_round":1}
            """, "missing=0", "rounds=0", "estimated_total=34");
    }

    @Test
    void storageRespectsRealStackSizesAndEmptyStock() {
        check(
                "storage_capacity",
                """
            {"item":"ender pearl","quantity":433,"slots_per_container":27}
            """,
                "full_stacks=27",
                "loose_items=1",
                "slots_needed=28",
                "containers_needed=2",
                "unused_slots=26");
        check("storage_capacity", """
            {"item":"diamond pickaxe","quantity":27,"slots_per_container":27}
            """, "slots_needed=27", "containers_needed=1", "unused_slots=0");
        check("storage_capacity", """
            {"item":"coal","slots_per_container":27}
            """, "quantity=0", "slots_needed=0", "containers_needed=0");
        check("storage_capacity", """
            {"item":"圆石","slots_per_container":27}
            """, "quantity=34", "slots_needed=1", "containers_needed=1");
    }

    @Test
    void furnaceUsesRegisteredOrExplicitTimesWithNoSilentDefaults() {
        stock(Material.COAL, 1);
        check("smelting_budget", """
            {"fuel":"煤炭","quantity":9,"recipe_id":"minecraft:glass"}
            """, "total_ticks=1800", "fuel_needed=2", "residual_burn_ticks=1400", "missing=1");
        check("smelting_budget", """
            {"fuel":"coal","quantity":8,"ticks_per_input":400}
            """, "total_ticks=3200", "fuel_needed=2", "residual_burn_ticks=0");
        for (String raw : new String[] {
            "{\"fuel\":\"coal\",\"quantity\":2}",
            "{\"fuel\":\"coal\",\"quantity\":2,\"recipe_id\":\"other:missing\"}",
            "{\"fuel\":\"coal\",\"quantity\":2,\"recipe_id\":\"glass\",\"ticks_per_input\":200}",
            "{\"fuel\":\"cobblestone\",\"quantity\":2,\"ticks_per_input\":200}",
            "{\"fuel\":\"coal\",\"quantity\":2,\"ticks_per_input\":0}"
        }) error("smelting_budget", raw);
    }

    @Test
    void malformedNumbersUnknownMaterialsAndUnexpectedArgumentsFailClosed() {
        for (String value : new String[] {
            "null",
            "0",
            "-2",
            "3.1",
            "3.00000000000000001",
            "1000000001",
            "1e999999999",
            "[]",
            "{}",
            "true",
            "[3]",
            "\"\""
        }) error("batch_budget", "{\"target\":" + value + ",\"output_per_batch\":1,\"input_per_batch\":1}");
        for (String material : new String[] {"air", "mine", "unknown", "legacy_stone", "water", "mod:stone", " "})
            error("storage_capacity", "{\"item\":\"" + material + "\",\"slots_per_container\":27}");
        error("building_materials", "{\"shape\":\"floor\",\"depth\":5,\"width\":4,\"thickness\":2}");
        verifyNoInteractions(inventory);
    }
}
