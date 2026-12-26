package cn.panda.pandagpt.integration;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import cn.panda.pandagpt.agent.*;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.*;
import java.util.stream.IntStream;
import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.entity.*;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.PluginManager;
import org.junit.jupiter.api.*;

/** Public signature fixtures exercise reflection, per-player filtering and calls through the real tool wrappers. */
public class AtlasAdaptersTest {
    private static final UUID REQUESTER = UUID.fromString("863e5574-fb40-44ee-a923-3e24ef2c26b9");
    private final Player player = mock(Player.class);
    private final World world = mock(World.class);
    private final PluginManager plugins = mock(PluginManager.class);
    private final ToolContext context =
            new ToolContext(player, new AgentTurn(REQUESTER, AgentTurn.Kind.CONVERSATION), "en_US");

    @BeforeEach
    void setup() {
        var server = mock(Server.class);
        when(player.getUniqueId()).thenReturn(REQUESTER);
        when(player.getName()).thenReturn("Panda");
        when(player.isOnline()).thenReturn(true);
        when(player.hasPermission("pandagpt.use")).thenReturn(true);
        when(player.getServer()).thenReturn(server);
        when(server.getPluginManager()).thenReturn(plugins);
        when(player.getWorld()).thenReturn(world);
        when(world.getName()).thenReturn("survival");
    }

    private static Class<?> resolve(String name) throws ClassNotFoundException {
        return switch (name) {
            case "de.bluecolored.bluemap.api.BlueMapAPI",
                    "de.bluecolored.bluemap.api.BlueMapWorld",
                    "de.bluecolored.bluemap.api.BlueMapMap" -> Blue.class;
            case "org.dynmap.DynmapCommonAPI" -> Dyn.class;
            case "xyz.jpenilla.squaremap.api.Squaremap",
                    "xyz.jpenilla.squaremap.api.SquaremapProvider",
                    "xyz.jpenilla.squaremap.api.BukkitAdapter" -> Square.class;
            case "xyz.jpenilla.squaremap.api.WorldIdentifier" -> String.class;
            case "com.plotsquared.core.player.PlotPlayer" -> Plot.class;
            case "dev.geco.gsit.api.GSitAPI" -> Pose.class;
            case "me.libraryaddict.disguise.DisguiseAPI", "me.libraryaddict.disguise.disguisetypes.Disguise" ->
                Mask.class;
            default -> throw new ClassNotFoundException(name);
        };
    }

    private Plugin install(AtlasAdapters.Link adapter, String name) throws Exception {
        Plugin owner = adapter instanceof AtlasAdapters.Dynmap
                ? mock(Plugin.class, withSettings().extraInterfaces(Dyn.class))
                : mock(Plugin.class);
        when(owner.isEnabled()).thenReturn(true);
        when(plugins.getPlugin(name)).thenReturn(owner);
        adapter.install(owner, AtlasAdaptersTest::resolve);
        return owner;
    }

    private ToolResult run(AgentTool tool) {
        return tool.call(context, new JsonObject()).join();
    }

    private JsonObject read(AtlasAdapters.Link adapter, String name) {
        var tool = adapter.tools(null).stream()
                .filter(t -> t.name().equals(name))
                .findFirst()
                .orElseThrow();
        assertTrue(tool.independentRead());
        assertTrue(tool.available(player));
        assertEquals(0, tool.parameters().getAsJsonObject("properties").size());
        var args = new JsonObject();
        args.addProperty("player", "SomebodyElse");
        assertEquals(ToolResult.State.ERROR, tool.call(context, args).join().state());
        var result = run(tool);
        assertEquals(ToolResult.State.READ, result.state(), result.content());
        return JsonParser.parseString(result.content()).getAsJsonObject();
    }

    private void denied(AtlasAdapters.Link adapter) {
        for (var tool : adapter.tools(null)) {
            assertFalse(tool.available(player));
            assertEquals(ToolResult.State.ERROR, run(tool).state());
        }
    }

    public record Blue(String id) {
        public static Optional<Blue> getInstance() {
            return Optional.of(new Blue("api"));
        }

        public Optional<Blue> getWorld(Object value) {
            return value instanceof World w && "survival".equals(w.getName()) ? Optional.of(this) : Optional.empty();
        }

        public Collection<Blue> getMaps() {
            return IntStream.range(0, 13)
                    .mapToObj(i -> new Blue(i == 0 ? "a".repeat(130) : "layer-" + i))
                    .toList();
        }

        public String getId() {
            return id;
        }

        public Blue getWebApp() {
            return this;
        }

        public boolean getPlayerVisibility(UUID id) {
            return REQUESTER.equals(id);
        }
    }

    @Test
    void blueMapBoundsIdsAndHandlesUnmappedWorld() throws Exception {
        var adapter = new AtlasAdapters.BlueMap();
        install(adapter, "BlueMap");
        denied(adapter);
        when(player.hasPermission("pandagpt.maps")).thenReturn(true);
        var result = read(adapter, "bluemap_world");
        var maps = result.getAsJsonArray("maps");
        assertTrue(result.get("more").getAsBoolean());
        assertEquals(12, maps.size());
        assertEquals("a".repeat(128), maps.get(0).getAsString());
        assertEquals("layer-11", maps.get(11).getAsString());
        assertTrue(
                read(adapter, "bluemap_visibility").get("player_marker_enabled").getAsBoolean());
        when(world.getName()).thenReturn("dungeon");
        assertFalse(read(adapter, "bluemap_world")
                .get("current_world_loaded_by_bluemap")
                .getAsBoolean());
    }

    public interface Dyn {
        boolean getPlayerVisbility(String player);

        boolean testIfPlayerInfoProtected();
    }

    @Test
    void dynmapUsesCurrentNameAndHandlesRuntimeFailure() throws Exception {
        var adapter = new AtlasAdapters.Dynmap();
        var api = (Dyn) install(adapter, "dynmap");
        when(api.getPlayerVisbility("Panda")).thenReturn(true);
        when(api.testIfPlayerInfoProtected()).thenReturn(false);
        denied(adapter);
        when(player.hasPermission("pandagpt.maps")).thenReturn(true);
        var result = read(adapter, "dynmap_privacy");
        assertTrue(result.get("visible_flag").getAsBoolean());
        assertFalse(result.get("player_info_protected").getAsBoolean());
        verify(api).getPlayerVisbility("Panda");
        when(api.testIfPlayerInfoProtected()).thenThrow(new IllegalStateException("private provider detail"));
        var error = run(adapter.tools(null).getFirst());
        assertEquals(ToolResult.State.ERROR, error.state());
        assertFalse(error.content().contains("private provider detail"));
    }

    public static class Square {
        public static Square get() {
            return new Square();
        }

        public static String worldIdentifier(World world) {
            return world.getName();
        }

        public Optional<String> getWorldIfEnabled(String key) {
            return "survival".equals(key) ? Optional.of(key) : Optional.empty();
        }

        public Square playerManager() {
            return this;
        }

        public boolean hidden(UUID id) {
            return REQUESTER.equals(id);
        }
    }

    @Test
    void squaremapDistinguishesMapAvailabilityFromPersonalPrivacy() throws Exception {
        var adapter = new AtlasAdapters.Squaremap();
        install(adapter, "squaremap");
        denied(adapter);
        when(player.hasPermission("pandagpt.maps")).thenReturn(true);
        assertTrue(read(adapter, "squaremap_status").get("world_enabled").getAsBoolean());
        when(world.getName()).thenReturn("mines");
        var result = read(adapter, "squaremap_status");
        assertFalse(result.get("world_enabled").getAsBoolean());
        assertTrue(result.get("player_hidden").getAsBoolean());
        when(player.hasPermission("pandagpt.maps")).thenReturn(false);
        denied(adapter);
    }

    public record Plot(Player player) {
        public static Plot from(Object player) {
            return new Plot((Player) player);
        }

        public Plot getCurrentPlot() {
            return "survival".equals(player.getWorld().getName()) ? this : null;
        }

        public int getAllowedPlots() {
            return 9;
        }

        public String getId() {
            return "4,-2";
        }

        public boolean isMerged() {
            return true;
        }

        public boolean isOwner(UUID id) {
            return false;
        }

        public boolean isAdded(UUID id) {
            return REQUESTER.equals(id);
        }
    }

    @Test
    void plotsExposeOwnMembershipAndContextLimitEvenWhenMovingBetweenWorlds() throws Exception {
        var adapter = new AtlasAdapters.Plots();
        install(adapter, "PlotSquared");
        var here = read(adapter, "plotsquared_here");
        assertTrue(here.get("on_plot").getAsBoolean());
        assertEquals("4,-2", here.get("plot_id").getAsString());
        assertTrue(here.get("merged").getAsBoolean());
        assertFalse(here.get("owns").getAsBoolean());
        assertTrue(here.get("is_added_now").getAsBoolean());
        when(world.getName()).thenReturn("other");
        var empty = read(adapter, "plotsquared_here");
        assertFalse(empty.get("on_plot").getAsBoolean());
        assertFalse(empty.has("plot_id"));
        assertEquals(
                9,
                read(adapter, "plotsquared_limit").get("contextual_claim_limit").getAsInt());
    }

    public static class Pose {
        public static boolean isEntitySitting(LivingEntity player) {
            return REQUESTER.equals(player.getUniqueId());
        }

        public static boolean isPlayerPosing(Player p) {
            return false;
        }

        public static boolean isPlayerCrawling(Player p) {
            return false;
        }
    }

    @Test
    void existingToolRejectsRevocationLogoutPluginDisableAndReplacement() throws Exception {
        var adapter = new AtlasAdapters.GSit();
        var old = adapter.tools(null).getFirst();
        assertFalse(old.available(player));
        var owner = install(adapter, "GSit");
        var pose = read(adapter, "gsit_pose");
        assertTrue(pose.get("sitting").getAsBoolean());
        assertFalse(pose.get("posing").getAsBoolean());
        assertFalse(pose.get("crawling").getAsBoolean());
        when(player.hasPermission("pandagpt.use")).thenReturn(false);
        denied(adapter);
        when(player.hasPermission("pandagpt.use")).thenReturn(true);
        when(player.isOnline()).thenReturn(false);
        denied(adapter);
        when(player.isOnline()).thenReturn(true);
        when(owner.isEnabled()).thenReturn(false);
        denied(adapter);
        when(owner.isEnabled()).thenReturn(true);
        assertTrue(old.available(player));
        var replacement = mock(Plugin.class);
        when(replacement.isEnabled()).thenReturn(true);
        when(plugins.getPlugin("GSit")).thenReturn(replacement);
        assertFalse(old.available(player));
        assertEquals(ToolResult.State.ERROR, run(old).state());
    }

    public enum Form {
        WOLF
    }

    public static class Mask {
        public static Mask getDisguise(Entity e) {
            return "Panda".equals(e.getName()) ? new Mask() : null;
        }

        public Form getType() {
            return Form.WOLF;
        }

        public static boolean isSelfDisguised(Player player) {
            return REQUESTER.equals(player.getUniqueId());
        }
    }

    @Test
    void disguiseReportsOwnTypeAndClearsItAfterDisguiseEnds() throws Exception {
        var adapter = new AtlasAdapters.Disguise();
        install(adapter, "LibsDisguises");
        var status = read(adapter, "disguise_status");
        assertEquals("WOLF", status.get("type").getAsString());
        assertTrue(status.get("self_view").getAsBoolean());
        when(player.getName()).thenReturn("Other");
        var empty = read(adapter, "disguise_status");
        assertFalse(empty.get("main_disguise").getAsBoolean());
        assertFalse(empty.has("type"));
    }

    @Test
    void absentAndIncompatibleApisCannotEnableTools() {
        var owner = mock(Plugin.class);
        for (var adapter : List.of(
                new AtlasAdapters.BlueMap(),
                new AtlasAdapters.Dynmap(),
                new AtlasAdapters.Squaremap(),
                new AtlasAdapters.Plots(),
                new AtlasAdapters.Disguise(),
                new AtlasAdapters.GSit(),
                new WorldEditAdapter())) {
            assertThrows(ClassNotFoundException.class, () -> adapter.validate(null));
            assertThrows(NoSuchMethodException.class, () -> adapter.install(owner, n -> Object.class));
            denied(adapter);
        }
    }

    @Test
    void worldEditCountsDoNotDoubleCountEdgesOrCollapseThinSelections() {
        assertEquals(new WorldEditAdapter.Costs(20, 42, 54, 60), WorldEditAdapter.costs(4, 3, 5));
        assertEquals(new WorldEditAdapter.Costs(1, 1, 1, 1), WorldEditAdapter.costs(1, 1, 1));
        assertEquals(new WorldEditAdapter.Costs(9, 8, 9, 9), WorldEditAdapter.costs(3, 1, 3));
        assertEquals(new WorldEditAdapter.Costs(6, 24, 24, 24), WorldEditAdapter.costs(2, 4, 3));
        assertEquals(5_000_000_000L, WorldEditAdapter.costs(50_000, 2, 50_000).solid());
        assertEquals(
                Long.MAX_VALUE, WorldEditAdapter.costs(Long.MAX_VALUE, 1, 1).shell());
    }

    @Test
    void worldEditRejectsEmptyNegativeAndOverflowingSelections() {
        assertThrows(IllegalArgumentException.class, () -> WorldEditAdapter.costs(0, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> WorldEditAdapter.costs(1, -1, 1));
        assertThrows(IllegalArgumentException.class, () -> WorldEditAdapter.costs(1, 1, 0));
        assertThrows(ArithmeticException.class, () -> WorldEditAdapter.costs(Long.MAX_VALUE, 1, 2));
        assertThrows(ArithmeticException.class, () -> WorldEditAdapter.costs(1, Long.MAX_VALUE, 2));
    }
}
