package cn.panda.pandagpt.agent.tools;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import cn.panda.pandagpt.ChatGPTIntegration;
import cn.panda.pandagpt.agent.*;
import cn.panda.pandagpt.config.Settings;
import cn.panda.pandagpt.vision.*;
import com.google.gson.*;
import java.util.*;
import org.bukkit.*;
import org.bukkit.block.*;
import org.bukkit.block.data.*;
import org.bukkit.block.data.type.*;
import org.bukkit.entity.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.util.RayTraceResult;
import org.junit.jupiter.api.*;

class SightToolsTest {
    final ChatGPTIntegration plugin = mock(ChatGPTIntegration.class);
    final Player player = mock(Player.class);
    final World world = mock(World.class);
    final Block block = mock(Block.class);
    final UUID id = UUID.randomUUID();
    final ToolContext caller = new ToolContext(player, new AgentTurn(id, AgentTurn.Kind.CONVERSATION), "zh_CN");
    final Map<String, AgentTool> tools = new HashMap<>();
    final Location eye = new Location(world, 8, 64, 3);

    @BeforeEach
    void ready() {
        var settings = mock(Settings.class);
        var vision = mock(VisionSettings.class);
        when(settings.vision()).thenReturn(vision);
        when(plugin.settings()).thenReturn(settings);
        when(vision.enabled()).thenReturn(true);
        var controller = mock(VisionController.class);
        when(plugin.vision()).thenReturn(controller);
        when(player.getWorld()).thenReturn(world);
        when(player.getEyeLocation()).thenReturn(eye);
        when(player.getUniqueId()).thenReturn(id);
        when(player.isOnline()).thenReturn(true);
        when(player.hasPermission("pandagpt.use")).thenReturn(true);
        when(player.hasPermission("pandagpt.vision")).thenReturn(true);
        when(player.getSentChunkKeys()).thenReturn(Set.of(0L));
        when(world.isChunkLoaded(0, 0)).thenReturn(true);
        when(block.getWorld()).thenReturn(world);
        when(block.getType()).thenReturn(Material.STONE);
        var hit = mock(RayTraceResult.class);
        when(hit.getHitBlock()).thenReturn(block);
        when(player.rayTraceBlocks(eq(8d), any(FluidCollisionMode.class))).thenReturn(hit);
        var inv = mock(PlayerInventory.class);
        when(player.getInventory()).thenReturn(inv);
        var held = mock(ItemStack.class);
        when(inv.getItemInMainHand()).thenReturn(held);
        SightTools.create(plugin).forEach(tool -> assertNull(tools.put(tool.name(), tool)));
    }

    void target(Entity e) {
        when(player.getTargetEntity(8, false)).thenReturn(e);
        when(e.getLocation()).thenReturn(eye);
        when(e.isValid()).thenReturn(true);
        when(e.getWorld()).thenReturn(world);
        when(player.canSee(e)).thenReturn(true);
        when(e.isTrackedBy(player)).thenReturn(true);
        when(e.getType()).thenReturn(EntityType.COW);
        when(player.hasLineOfSight(e)).thenReturn(true);
    }

    ToolResult read(String id) {
        return tools.get(id).call(caller, new JsonObject()).join();
    }

    JsonObject info(String id) {
        var result = read(id);
        assertEquals(ToolResult.State.READ, result.state(), id + " " + result.content());
        return JsonParser.parseString(result.content()).getAsJsonObject().getAsJsonObject("observation");
    }

    @Test
    void eachProbeRejectsWrongTypesForeignTurnsAndArguments() {
        var other = new ToolContext(player, new AgentTurn(UUID.randomUUID(), AgentTurn.Kind.CONVERSATION), "en_US");
        var proactive = new ToolContext(player, new AgentTurn(id, AgentTurn.Kind.PROACTIVE), "en_US");
        var args = new JsonObject();
        args.addProperty("player", "someone");
        for (var probe : SightTools.probes()) {
            var tool = tools.get(probe.id());
            assertTrue(tool.available(player));
            assertFalse(tool.independentRead());
            assertEquals(ToolResult.State.ERROR, read(probe.id()).state(), probe.id());
            assertEquals(
                    ToolResult.State.ERROR,
                    tool.call(other, new JsonObject()).join().state());
            assertEquals(
                    ToolResult.State.ERROR,
                    tool.call(proactive, new JsonObject()).join().state());
            assertEquals(ToolResult.State.ERROR, tool.call(caller, args).join().state());
        }
        when(player.hasPermission("pandagpt.vision")).thenReturn(false);
        assertTrue(tools.values().stream().noneMatch(tool -> tool.available(player)));
    }

    @Test
    void refusesUnknownChunksBeforeTracing() {
        when(player.getSentChunkKeys()).thenReturn(Set.of());
        assertEquals(ToolResult.State.ERROR, read("leaf_decay").state());
        assertEquals(ToolResult.State.ERROR, read("mob_focus").state());
        verify(player, never()).rayTraceBlocks(anyDouble(), any(FluidCollisionMode.class));
        verify(player, never()).getTargetEntity(anyInt(), anyBoolean());
        assertFalse(SightTools.covers(world, Set.of(0L), eye, new Location(world, 8, 64, -1)));
        assertFalse(SightTools.covers(world, Set.of(0L), eye, new Location(world, 9, 64, 100)));
        when(world.isChunkLoaded(0, 0)).thenReturn(false);
        assertFalse(SightTools.covers(world, Set.of(0L), eye, eye));
    }

    @Test
    void rejectsInvisibleUntrackedObscuredAndPlayerTargets() {
        var e = mock(Creeper.class);
        target(e);
        when(e.getFuseTicks()).thenReturn(12);
        assertEquals(12, info("creeper_fuse").get("fuse_ticks").getAsInt());
        when(e.isInvisible()).thenReturn(true);
        assertEquals(ToolResult.State.ERROR, read("creeper_fuse").state());
        when(e.isInvisible()).thenReturn(false);
        when(player.canSee(e)).thenReturn(false);
        assertEquals(ToolResult.State.ERROR, read("mob_focus").state());
        when(player.canSee(e)).thenReturn(true);
        when(e.isTrackedBy(player)).thenReturn(false);
        assertEquals(ToolResult.State.ERROR, read("mob_vitals").state());
        when(e.isTrackedBy(player)).thenReturn(true);
        when(player.hasLineOfSight(e)).thenReturn(false);
        assertEquals(ToolResult.State.ERROR, read("mob_focus").state());
        target(mock(Player.class));
        assertEquals(ToolResult.State.ERROR, read("mob_vitals").state());
        assertEquals(ToolResult.State.ERROR, read("entity_opening").state());
    }

    @Test
    void typedObservationsNeverReadBlockEntityInventories() {
        var farmland = mock(Farmland.class);
        when(block.getBlockData()).thenReturn(farmland);
        when(farmland.getMoisture()).thenReturn(2);
        when(farmland.getMaximumMoisture()).thenReturn(7);
        assertEquals(5, info("soil_moisture").get("deficit").getAsInt());
        var hopper = mock(org.bukkit.block.data.type.Hopper.class);
        when(block.getBlockData()).thenReturn(hopper);
        when(hopper.getFacing()).thenReturn(BlockFace.NORTH);
        assertEquals("[0,0,-1]", info("hopper_flow").get("destination_cell").toString());
        var shelf = mock(org.bukkit.block.data.type.ChiseledBookshelf.class);
        when(block.getBlockData()).thenReturn(shelf);
        when(shelf.getMaximumOccupiedSlots()).thenReturn(6);
        when(shelf.getOccupiedSlots()).thenReturn(Set.of(0, 5));
        assertEquals("[2,3,4,5]", info("shelf_spaces").get("available").toString());
        var r = mock(Repeater.class);
        when(block.getBlockData()).thenReturn(r);
        when(r.getFacing()).thenReturn(BlockFace.NORTH);
        when(r.getDelay()).thenReturn(4);
        assertEquals(8, info("repeater_state").get("game_ticks").getAsInt());
        verify(block, never()).getState();
        verify(block, never()).getState(anyBoolean());
    }

    @Test
    void onlySourceFluidsGetSourceLabels() {
        var l = mock(Levelled.class);
        when(block.getBlockData()).thenReturn(l);
        when(block.getType()).thenReturn(Material.WATER);
        when(l.getLevel()).thenReturn(0, 3, 9);
        for (String state : List.of("source", "flowing", "falling"))
            assertEquals(state, info("water_state").get("state").getAsString());
        assertEquals(ToolResult.State.ERROR, read("compost_stage").state());
    }

    @Test
    void noThirdPartyIdentitiesAndNoInvalidConversionReads() {
        var animal = mock(Wolf.class);
        target(animal);
        UUID owner = UUID.randomUUID();
        when(animal.isTamed()).thenReturn(true);
        when(animal.getOwnerUniqueId()).thenReturn(owner);
        var info = info("pet_bond");
        assertFalse(info.get("bonded_to_caller").getAsBoolean());
        assertFalse(info.toString().contains(owner.toString()));
        var z = mock(ZombieVillager.class);
        target(z);
        assertFalse(info("zombie_cure").get("converting").getAsBoolean());
        verify(z, never()).getConversionTime();
    }
}
