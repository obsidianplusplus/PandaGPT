package cn.panda.pandagpt.perception;

import static cn.panda.pandagpt.perception.PerceptionFixtures.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import cn.panda.pandagpt.ChatGPTIntegration;
import cn.panda.pandagpt.TestSupport;
import cn.panda.pandagpt.agent.AgentTool;
import cn.panda.pandagpt.agent.ToolContext;
import cn.panda.pandagpt.agent.ToolResult;
import cn.panda.pandagpt.agent.tools.SceneTools;
import cn.panda.pandagpt.awareness.RecipeKnowledge;
import cn.panda.pandagpt.vision.BlockRaycaster;
import cn.panda.pandagpt.vision.VisionController;
import com.google.gson.JsonParser;
import java.time.Clock;
import java.util.*;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.*;

class SceneToolsTest {
    private final Player player = mock(Player.class);
    private final World world = mock(World.class);
    private final Clock clock = mock(Clock.class);
    private final ChatGPTIntegration plugin = mock(ChatGPTIntegration.class);
    private PerceptionController controller;
    private final SpatialMemory memory = mock(SpatialMemory.class);
    private Observation first;
    private List<AgentTool> tools;

    @BeforeEach
    void setup() {
        var server = mock(Server.class);
        var settings = TestSupport.settings();
        when(plugin.settings()).thenReturn(settings);
        when(plugin.getServer()).thenReturn(server);
        when(plugin.vision()).thenReturn(mock(VisionController.class));
        when(player.getUniqueId()).thenReturn(UUID.randomUUID());
        when(player.isOnline()).thenReturn(true);
        when(player.hasPermission(anyString())).thenReturn(true);
        when(player.getWorld()).thenReturn(world);
        when(world.getUID()).thenReturn(UUID.randomUUID());
        when(player.getEyeLocation()).thenReturn(new Location(world, .5, 1.6, 0));
        when(clock.millis()).thenReturn(2000L);
        var empty = SpatialMemory.Data.empty();
        when(memory.view(player.getUniqueId())).thenReturn(empty);
        controller =
                new PerceptionController(plugin, settings.perception(), memory, mock(RecipeKnowledge.class), clock);
        when(plugin.perception()).thenReturn(controller);
        tools = SceneTools.create(plugin);
        first = sample("CHEST", 1000);
        controller.accept(player, first, true);
    }

    private Observation sample(String material, long time) {
        return scene(
                world.getUID(),
                time,
                camera(2, 1),
                List.of(hit(0, 1, 4, material), hit(2, 1, 4, "FURNACE")),
                List.of());
    }

    @AfterEach
    void close() {
        controller.close();
    }

    private ToolResult call(String name, String json) {
        AgentTool tool =
                tools.stream().filter(t -> t.name().equals(name)).findFirst().orElseThrow();
        return tool.call(
                        new ToolContext(player, null, "zh_CN"),
                        JsonParser.parseString(json).getAsJsonObject())
                .join();
    }

    @Test
    void ambientAndCrosshairCannotReplaceLookAndItsIdsStillWorkForLiveFocus() {
        controller.accept(player, sample("STONE", 1200));
        controller.acceptTarget(player, sample("GLASS", 1400));
        var result = call("search_scene", "{}");
        assertEquals(ToolResult.State.READ, result.state());
        assertTrue(result.content().contains(first.captureId().toString()));
        assertTrue(result.content().contains("#1 CHEST"));
        assertFalse(result.content().contains("STONE"));
        assertEquals(ToolResult.State.ERROR, call("compare_scene", "{}").state());
        assertTrue(call("inspect_pixel", "{\"x\":1000,\"y\":500}").content().contains("minecraft:furnace"));
        assertTrue(call("measure_scene", "{\"capture_id\":\"" + first.captureId() + "\",\"from\":\"#1\",\"to\":\"#2\"}")
                .content()
                .contains("distance_3d=2.0"));
        verify(world, never()).getBlockAt(anyInt(), anyInt(), anyInt());
        when(player.getSentChunkKeys()).thenReturn(Set.of(BlockRaycaster.chunkKey(0, 0)));
        when(world.isChunkLoaded(0, 0)).thenReturn(true);
        Block block = mock(Block.class);
        BlockData data = mock(BlockData.class);
        when(world.getBlockAt(0, 1, 4)).thenReturn(block);
        when(block.getBlockData()).thenReturn(data);
        when(data.getAsString()).thenReturn("minecraft:chest");
        when(player.hasPermission("pandagpt.vision.debug")).thenReturn(false);
        assertTrue(controller.focus(player, first.captureId().toString(), 1).contains("Verified #1 CHEST"));
        controller.accept(player, sample("ANVIL", 1800), true);
        var changes = call("compare_scene", "{}").content();
        assertTrue(changes.contains("minecraft:chest -> minecraft:anvil"), changes);
        assertFalse(changes.contains("stone"));
    }

    @Test
    void localScanCanBeFocusedWithoutMemoryOrAmbientEffects() {
        var scan = sample("BARREL", 1600);
        clearInvocations(memory);
        controller.acceptScan(player, scan);
        assertSame(first, controller.latest(player));
        assertTrue(call("search_scene", "{}").content().contains("#1 BARREL"));
        assertEquals(
                scan.captureId(), controller.sceneView(player, "").observation().captureId());
        when(player.getSentChunkKeys()).thenReturn(Set.of(BlockRaycaster.chunkKey(0, 0)));
        when(world.isChunkLoaded(0, 0)).thenReturn(true);
        Block block = mock(Block.class);
        BlockData data = mock(BlockData.class);
        when(world.getBlockAt(0, 1, 4)).thenReturn(block);
        when(block.getBlockData()).thenReturn(data);
        when(data.getAsString()).thenReturn("minecraft:barrel");
        when(player.hasPermission("pandagpt.vision.debug")).thenReturn(false);
        assertTrue(controller.focus(player, scan.captureId().toString(), 1).contains("Verified #1 BARREL"));
        verifyNoInteractions(memory);
    }

    @Test
    void malformedOrStaleReferencesAreRejectedWithoutWorldReads() {
        assertEquals(4, tools.size());
        assertTrue(tools.stream().allMatch(t -> t.independentRead() && t.available(player)));
        assertEquals(
                ToolResult.State.ERROR, call("inspect_pixel", "{\"x\":0.5}").state());
        assertEquals(
                ToolResult.State.ERROR,
                call("inspect_pixel", "{\"x\":[] ,\"y\":20}").state());
        assertEquals(
                ToolResult.State.ERROR,
                call("search_scene", "{\"capture_id\":\"wrong\"}").state());
        assertEquals(
                ToolResult.State.ERROR,
                call("search_scene", "{\"max_distance\":-1}").state());
        assertEquals(
                ToolResult.State.ERROR,
                call("measure_scene", "{\"from\":\"#1\",\"to\":\"#2\"}").state());
        when(player.hasPermission("pandagpt.vision")).thenReturn(false);
        assertTrue(tools.stream().noneMatch(t -> t.available(player)));
        assertEquals(ToolResult.State.ERROR, call("search_scene", "{}").state());
        when(player.hasPermission("pandagpt.vision")).thenReturn(true);
        when(player.getEyeLocation()).thenReturn(new Location(world, .5, 1.6, 0, 45, 0));
        assertEquals(ToolResult.State.ERROR, call("search_scene", "{}").state());
        when(player.getEyeLocation()).thenReturn(new Location(world, .5, 1.6, 0));
        assertEquals(ToolResult.State.READ, call("search_scene", "{}").state());
        controller.changed(world.getUID(), new SceneObjects.Pos(0, 1, 4));
        assertEquals(ToolResult.State.ERROR, call("search_scene", "{}").state());
        controller.accept(player, sample("GOLD_BLOCK", 1500), true);
        controller.clearTransient();
        assertEquals(ToolResult.State.ERROR, call("search_scene", "{}").state());
        verify(world, never()).getBlockAt(anyInt(), anyInt(), anyInt());
    }
}
