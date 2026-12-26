package cn.panda.pandagpt.agent.tools;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import cn.panda.pandagpt.agent.AgentTool;
import cn.panda.pandagpt.agent.AgentTurn;
import cn.panda.pandagpt.agent.ToolContext;
import cn.panda.pandagpt.agent.ToolResult;
import cn.panda.pandagpt.agent.tools.ExpeditionTools.Components;
import com.google.gson.JsonParser;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Component snapshots are supplied directly to avoid requiring a running Paper item registry. */
class ExpeditionToolsTest {
    private final UUID id = UUID.randomUUID();
    private final Player player = mock(Player.class);
    private final PlayerInventory inventory = mock(PlayerInventory.class);
    private final Map<ItemStack, Components> values = new IdentityHashMap<>();
    private final List<AgentTool> queries = ExpeditionTools.tools(values::get);
    private final ToolContext ctx =
            new ToolContext(player, new AgentTurn(id, AgentTurn.Kind.CONVERSATION, "准备远征"), "zh_CN");

    @BeforeEach
    void setup() {
        when(player.getUniqueId()).thenReturn(id);
        when(player.hasPermission("pandagpt.use")).thenReturn(true);
        when(player.isOnline()).thenReturn(true);
        when(player.getInventory()).thenReturn(inventory);
        when(inventory.getStorageContents()).thenReturn(new ItemStack[0]);
    }

    private ItemStack item(Material type, int count, int nutrition) {
        var result = mock(ItemStack.class);
        when(result.getType()).thenReturn(type);
        when(result.getAmount()).thenReturn(count);
        values.put(result, new Components(nutrition, 0, 0, false));
        return result;
    }

    private ToolResult query(String name, String json) {
        return queries.stream()
                .filter(t -> t.name().equals(name))
                .findFirst()
                .orElseThrow()
                .call(ctx, JsonParser.parseString(json).getAsJsonObject())
                .join();
    }

    private String read(String name, String json) {
        var result = query(name, json);
        assertEquals(ToolResult.State.READ, result.state(), result.content());
        return result.content();
    }

    @Test
    void onlyOwnCurrentPlayerCanBeCheckedAndAllToolsAreReadOnly() {
        assertEquals(5, queries.size());
        assertTrue(ExpeditionTools.create(null).stream().allMatch(AgentTool::independentRead));
        when(player.getUniqueId()).thenReturn(UUID.randomUUID());
        assertEquals(ToolResult.State.ERROR, query("food_supply", "{}").state());
        when(player.getUniqueId()).thenReturn(id);
        when(player.hasPermission("pandagpt.use")).thenReturn(false);
        assertTrue(queries.stream().noneMatch(tool -> tool.available(player)));
        assertEquals(ToolResult.State.ERROR, query("gear_durability", "{}").state());
        when(player.hasPermission("pandagpt.use")).thenReturn(true);
        when(player.isOnline()).thenReturn(false);
        assertEquals(ToolResult.State.ERROR, query("food_supply", "{}").state());
        verifyNoInteractions(inventory);
    }

    @Test
    void countStorageAndOffHandOnlyOnceAndExcludeRiskyFoods() {
        var bread = item(Material.BREAD, 3, 5);
        var golden = item(Material.GOLDEN_CARROT, 2, 6);
        var risk = item(Material.PUFFERFISH, 4, 1);
        var other = item(Material.STONE, 32, 0);
        when(inventory.getStorageContents()).thenReturn(new ItemStack[] {bread, null, risk, other});
        when(inventory.getItemInMainHand()).thenReturn(bread);
        when(inventory.getItemInOffHand()).thenReturn(golden);
        when(player.getFoodLevel()).thenReturn(12);
        var result = read("food_supply", "{}");
        assertTrue(result.contains("Hunger=12/20"));
        assertTrue(result.contains("BREAD=3") && result.contains("GOLDEN_CARROT=2"));
        assertTrue(result.contains("points=27"));
        assertTrue(result.contains("excluded from total={PUFFERFISH=4}"));
        assertFalse(result.contains("STONE"));
        verify(inventory, never()).getItemInMainHand();
        verify(other, never()).getItemMeta();
    }

    @Test
    void durabilityUsesServerMaximumAndReportsUnbreakableAndEmptySlots() {
        var helmet = item(Material.LEATHER_HELMET, 1, 0);
        var pick = item(Material.IRON_PICKAXE, 1, 0);
        var boots = item(Material.GOLDEN_BOOTS, 1, 0);
        values.put(helmet, new Components(0, 1000, 800, false));
        values.put(pick, new Components(0, 25, 26, false));
        values.put(boots, new Components(0, 20, 19, true));
        when(inventory.getHelmet()).thenReturn(helmet);
        when(inventory.getItemInMainHand()).thenReturn(pick);
        when(inventory.getBoots()).thenReturn(boots);
        String result = read("gear_durability", "{}");
        assertTrue(result.contains("helmet=LEATHER_HELMET 200/1000 LOW"));
        assertTrue(result.contains("main_hand=IRON_PICKAXE 0/25 LOW"));
        assertTrue(result.contains("boots=GOLDEN_BOOTS unbreakable"));
        assertTrue(result.contains("off_hand=empty"));
    }

    @Test
    void checklistsReportCountedGearAndExplicitShortfalls() {
        var boots = item(Material.GOLDEN_BOOTS, 1, 0);
        var torches = item(Material.TORCH, 13, 0);
        var pick = item(Material.STONE_PICKAXE, 1, 0);
        when(inventory.getStorageContents()).thenReturn(new ItemStack[] {boots, torches, pick});
        String nether = "{\"destination\":\"nether\"}";
        assertTrue(read("expedition_check", nether).contains("gold_armor_worn have=0 suggested=1 short=1"));
        when(inventory.getBoots()).thenReturn(boots);
        assertTrue(read("expedition_check", nether).contains("gold_armor_worn have=1 suggested=1 short=0"));
        String mine = read("expedition_check", "{\"destination\":\"mining\"}");
        assertTrue(mine.contains("torches have=13 suggested=16 short=3"));
        assertTrue(mine.contains("pickaxe have=1 suggested=1 short=0"));
        assertTrue(read("expedition_check", "{\"destination\":\"end\"}").contains("bow_or_crossbow"));
        assertTrue(read("expedition_check", "{\"destination\":\"ocean\"}").contains("boat_or_raft"));
    }

    @Test
    void unsupportedChecklistNeverGuesses() {
        for (String arg : List.of("{}", "{\"destination\":\"desert\"}", "{\"destination\":[\"ocean\"]}")) {
            assertEquals(ToolResult.State.ERROR, query("expedition_check", arg).state());
        }
        verifyNoInteractions(inventory);
    }

    @Test
    void portalConversionsRoundNegativeBlockCoordinatesDown() {
        String result = read("portal_coordinates", "{\"source\":\"overworld\",\"x\":-9,\"z\":15}");
        assertTrue(result.contains("nether X=-2 Z=1"));
        assertTrue(read("portal_coordinates", "{\"source\":\"nether\",\"x\":-9,\"z\":15}")
                .contains("overworld X=-72 Z=120"));
        verify(player, never()).getWorld();
        verify(player, never()).getLocation();
    }

    @Test
    void currentPortalRejectsUnsupportedDimensionsWithoutLoadingOtherWorlds() {
        var world = mock(World.class);
        when(player.getLocation()).thenReturn(new Location(world, -0.5, 80, 16.9));
        when(player.getWorld()).thenReturn(world);
        when(world.getEnvironment()).thenReturn(World.Environment.NORMAL);
        assertTrue(read("portal_coordinates", "{}").contains("nether X=-1 Z=2"));
        when(world.getEnvironment()).thenReturn(World.Environment.THE_END);
        assertEquals(ToolResult.State.ERROR, query("portal_coordinates", "{}").state());
        verify(world, times(2)).getEnvironment();
        verifyNoMoreInteractions(world);
    }

    @Test
    void incompleteFractionalAndOutOfBoundsPortalCoordinatesAreRejected() {
        for (String arg : List.of(
                "{\"source\":\"nether\",\"x\":1}",
                "{\"x\":1,\"z\":2}",
                "{\"source\":\"overworld\",\"x\":-0.3,\"z\":1}",
                "{\"source\":\"nether\",\"x\":3750001,\"z\":1}",
                "{\"source\":\"nether\",\"x\":1e99,\"z\":1}",
                "{\"source\":\"nether\",\"x\":true,\"z\":1}")) {
            assertEquals(
                    ToolResult.State.ERROR, query("portal_coordinates", arg).state(), arg);
        }
        verify(player, never()).getLocation();
    }

    @Test
    void routeDirectionUsesMinecraftAxesAndOptionalHeight() {
        when(player.getLocation()).thenReturn(new Location(null, 10, 64, 20));
        String result = read("route_vector", "{\"to\":[13,76,16]}");
        assertTrue(result.contains("dx=3 dz=-4 horizontal=5.00 blocks direction=north-east dy=12 straight_3d=13.00"));
        assertTrue(read("route_vector", "{\"from\":[0,90,0],\"to\":[0,60,0]}").contains("direction=none dy=-30"));
        String west = read("route_vector", "{\"from\":[4,0],\"to\":[-1,0]}");
        assertTrue(west.contains("direction=west"));
        assertFalse(west.contains("dy="));
        verify(player, times(1)).getLocation();
    }

    @Test
    void malformedOrIncompatiblePointsCannotStartALiveRoute() {
        for (String arg : List.of(
                "{}",
                "{\"to\":[1.5,2]}",
                "{\"to\":[4]}",
                "{\"to\":[1,2,3,4]}",
                "{\"from\":[0,0],\"to\":[3,66,4]}",
                "{\"to\":[0,null,2]}",
                "{\"to\":[0,\"bad\"]}")) {
            assertEquals(ToolResult.State.ERROR, query("route_vector", arg).state(), arg);
        }
        verify(player, never()).getLocation();
    }
}
