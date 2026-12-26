package cn.panda.pandagpt.integration;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import cn.panda.pandagpt.agent.*;
import com.google.gson.*;
import java.util.*;
import org.bukkit.Server;
import org.bukkit.entity.Player;
import org.bukkit.plugin.*;
import org.junit.jupiter.api.*;
import org.mockito.MockedStatic;

/** Public signature fixtures stand in for six optional plugin classloaders. */
class ClientInfoAdaptersTest {
    private static final UUID SELF = UUID.randomUUID();
    private final Server server = mock(Server.class);
    private final Plugin owner = mock(Plugin.class);
    private final PluginManager manager = mock(PluginManager.class);
    private final Player caller = mock(Player.class);
    private MockedStatic<ClientInfoAdapter> types;
    private final Map<String, Class<?>> classes = new HashMap<>();
    private final ToolContext context =
            new ToolContext(caller, new AgentTurn(SELF, AgentTurn.Kind.CONVERSATION), "zh_CN");

    @BeforeEach
    void setup() {
        when(server.getPluginManager()).thenReturn(manager);
        when(owner.getServer()).thenReturn(server);
        when(owner.isEnabled()).thenReturn(true);
        when(caller.getUniqueId()).thenReturn(SELF);
        when(caller.getServer()).thenReturn(server);
        when(caller.isOnline()).thenReturn(true);
        when(caller.hasPermission("pandagpt.use")).thenReturn(true);
        when(caller.hasPermission("pandagpt.clientinfo")).thenReturn(true);
        types = mockStatic(ClientInfoAdapter.class, invocation -> {
            if (!invocation.getMethod().getName().equals("type")) return invocation.callRealMethod();
            String path = invocation.getArgument(1);
            Class<?> type = classes.get(path);
            if (type == null) throw new ClassNotFoundException(path);
            return type;
        });
    }

    @AfterEach
    void closeTypes() {
        types.close();
    }

    private Map<String, AgentTool> activate(String plugin, Integration integration) throws Exception {
        when(manager.getPlugin(plugin)).thenReturn(owner);
        integration.validate(owner);
        Map<String, AgentTool> tools = new HashMap<>();
        for (AgentTool tool : integration.tools(null)) {
            assertTrue(tool.available(caller));
            assertFalse(tool.independentRead());
            tools.put(tool.name(), tool);
        }
        return tools;
    }

    private JsonObject read(AgentTool tool) throws Exception {
        return read(tool, "{}");
    }

    private JsonObject read(AgentTool tool, String args) throws Exception {
        var result = tool.call(context, JsonParser.parseString(args).getAsJsonObject())
                .get();
        assertEquals(ToolResult.State.READ, result.state(), result.content());
        assertFalse(result.content().contains(SELF.toString()));
        return JsonParser.parseString(result.content()).getAsJsonObject();
    }

    public record Version(String versionString, int protocolVersion) {
        public boolean isKnown() {
            return protocolVersion > 0;
        }

        public int getVersion() {
            return protocolVersion;
        }

        public String getName() {
            return versionString;
        }
    }

    public static class Via {
        public static Via getAPI() {
            return new Via();
        }

        public Version getPlayerProtocolVersion(UUID id) {
            assertEquals(SELF, id);
            return new Version("1.21", 767);
        }

        public Version lowestSupportedProtocolVersion() {
            return new Version("1.21.1", 767);
        }

        public Version highestSupportedProtocolVersion() {
            return new Version("1.21.2", 768);
        }

        public Via getServerVersion() {
            return this;
        }

        public SortedSet<Version> getSupportedProtocolVersions() {
            SortedSet<Version> entries = new TreeSet<>(Comparator.comparingInt(Version::getVersion));
            for (int i = 1; i <= 60; i++) entries.add(new Version("1." + i, i));
            return entries;
        }
    }

    @Test
    void viaUsesCurrentPlayerAndExactFilterBeforePaging() throws Exception {
        String api = "com.viaversion.viaversion.api.";
        classes.put(api + "Via", Via.class);
        classes.put(api + "ViaAPI", Via.class);
        classes.put(api + "protocol.version.ProtocolVersion", Version.class);
        classes.put(api + "protocol.version.ServerProtocolVersion", Via.class);
        var tools = activate("ViaVersion", new ViaVersionAdapter());
        assertEquals(
                767,
                read(tools.get("via_client"))
                        .getAsJsonObject("current")
                        .get("protocol")
                        .getAsInt());
        var list = tools.get("via_versions");
        var page = read(list);
        assertTrue(page.get("partial").getAsBoolean());
        assertEquals(32, page.getAsJsonArray("entries").size());
        assertEquals(1, read(list, "{\"protocol\":1}").getAsJsonArray("entries").size());
        assertEquals(
                0, read(list, "{\"protocol\":999}").getAsJsonArray("entries").size());
        for (String wrong : List.of(
                "{\"protocol\":0}",
                "{\"protocol\":2.5}",
                "{\"protocol\":[1,2]}",
                "{\"protocol\":\"1.21\"}",
                "{\"uuid\":\"Bob\"}"))
            assertEquals(
                    ToolResult.State.ERROR,
                    list.call(context, JsonParser.parseString(wrong).getAsJsonObject())
                            .get()
                            .state());
    }

    public static class Geyser {
        public static Geyser api() {
            return new Geyser();
        }

        public Geyser connectionByUuid(UUID id) {
            assertEquals(SELF, id);
            return this;
        }

        public int protocolVersion() {
            return 893;
        }

        public int ping() {
            return 42;
        }

        public boolean hasFormOpen() {
            return true;
        }

        public Version supportedJavaVersion() {
            return new Version("1.21.2", 768);
        }

        public List<Version> supportedBedrockVersions() {
            return List.of(new Version("1.21.111", 893));
        }

        public String joinAddress() {
            throw new AssertionError("Never query the address");
        }
    }

    private void geyserTypes() {
        String prefix = "org.geysermc.geyser.api.";
        classes.put(prefix + "GeyserApi", Geyser.class);
        classes.put(prefix + "connection.GeyserConnection", Geyser.class);
        classes.put(prefix + "util.MinecraftVersion", Version.class);
    }

    @Test
    void geyserKeepsJavaAndBedrockSeparate() throws Exception {
        geyserTypes();
        var tools = activate("Geyser-Spigot", new GeyserAdapter());
        var current = read(tools.get("geyser_session"));
        assertTrue(current.get("form_open").getAsBoolean());
        assertEquals(42, current.get("ping_ms").getAsInt());
        assertEquals(893, current.get("bedrock_protocol").getAsInt());
        var both = read(tools.get("geyser_versions"), "{\"protocol\":768}");
        assertEquals(768, both.getAsJsonObject("java_target").get("protocol").getAsInt());
        assertTrue(both.getAsJsonObject("bedrock").getAsJsonArray("entries").isEmpty());
        try (var missing = mockStatic(Geyser.class)) {
            missing.when(Geyser::api).thenReturn(mock(Geyser.class));
            assertFalse(read(tools.get("geyser_session"))
                    .get("local_geyser_session")
                    .getAsBoolean());
        }
    }

    enum Mode {
        TOUCH,
        POCKET
    }

    public static class Flood {
        public static Flood getInstance() {
            return new Flood();
        }

        public Flood getPlayer(UUID id) {
            assertEquals(SELF, id);
            return this;
        }

        public Mode getUiProfile() {
            return Mode.POCKET;
        }

        public Mode getInputMode() {
            return Mode.TOUCH;
        }

        public boolean isLinked() {
            return true;
        }

        public boolean isFromProxy() {
            return false;
        }

        public String getXuid() {
            throw new AssertionError("Never query XUID");
        }
    }

    @Test
    void floodgateOnlySharesSeparateMinimalFields() throws Exception {
        classes.put("org.geysermc.floodgate.api.FloodgateApi", Flood.class);
        classes.put("org.geysermc.floodgate.api.player.FloodgatePlayer", Flood.class);
        var tools = activate("floodgate", new FloodgateAdapter());
        var controls = read(tools.get("floodgate_controls"));
        assertEquals("TOUCH", controls.get("input_mode").getAsString());
        assertEquals("POCKET", controls.get("ui_profile").getAsString());
        assertFalse(controls.has("linked"));
        var link = read(tools.get("floodgate_link"));
        assertTrue(link.get("linked").getAsBoolean());
        assertEquals(Set.of("local_floodgate_session", "linked", "from_proxy"), link.keySet());
    }

    public static class Tab {
        public static Tab getInstance() {
            return new Tab();
        }

        public Tab getPlayer(UUID id) {
            assertEquals(SELF, id);
            return this;
        }

        public boolean isLoaded() {
            return true;
        }

        public String getGroup() {
            return "Builder";
        }

        public boolean hasTemporaryGroup() {
            return true;
        }

        public Tab getScoreboardManager() {
            return this;
        }

        public Tab getBossBarManager() {
            return null;
        }

        public boolean hasScoreboardVisible(Tab p) {
            return false;
        }

        public boolean hasBossBarVisible(Tab p) {
            throw new AssertionError();
        }

        public Tab getActiveScoreboard(Tab p) {
            return null;
        }
    }

    @Test
    void tabDistinguishesDisabledFeaturesAndPersonalToggles() throws Exception {
        for (String name : List.of(
                "TabAPI",
                "TabPlayer",
                "scoreboard.ScoreboardManager",
                "scoreboard.Scoreboard",
                "bossbar.BossBarManager")) classes.put("me.neznamy.tab.api." + name, Tab.class);
        var tools = activate("TAB", new TabAdapter());
        var status = read(tools.get("tab_visibility"));
        assertFalse(status.get("scoreboard_visible").getAsBoolean());
        assertFalse(status.get("bossbar_manager").getAsBoolean());
        assertFalse(status.has("bossbar_visible"));
        assertEquals(
                "Builder", read(tools.get("tab_group")).get("display_group").getAsString());
    }

    public static class Protocol {
        public static Protocol getProtocolManager() {
            return new Protocol();
        }

        public int getProtocolVersion(Player player) {
            assertEquals(SELF, player.getUniqueId());
            return Integer.MIN_VALUE;
        }

        public Protocol getMinecraftVersion() {
            return this;
        }

        public String getVersion() {
            return "1.21.1";
        }
    }

    @Test
    void protocolLibUnknownSentinelNeverBecomesAClientVersion() throws Exception {
        for (String name : List.of("ProtocolManager", "ProtocolLibrary", "utility.MinecraftVersion"))
            classes.put("com.comphenix.protocol." + name, Protocol.class);
        var result = read(activate("ProtocolLib", new ProtocolLibAdapter()).get("protocol_diagnostics"));
        assertFalse(result.has("current_protocol"));
        assertFalse(result.get("protocol_known").getAsBoolean());
        assertEquals("1.21.1", result.get("server_minecraft").getAsString());
    }

    interface VoiceService {
        void registerPlugin(VoiceService plugin);
    }

    @Test
    void voiceServiceMustBePresentAndRegistrationIsNeverCalled() throws Exception {
        classes.put("de.maxhenkel.voicechat.api.BukkitVoicechatService", VoiceService.class);
        classes.put("de.maxhenkel.voicechat.api.VoicechatPlugin", VoiceService.class);
        var services = mock(ServicesManager.class);
        var provider = mock(VoiceService.class);
        when(server.getServicesManager()).thenReturn(services);
        when(caller.hasPermission("voicechat.listen")).thenReturn(true);
        var integration = new VoicechatAdapter();
        assertThrows(IllegalStateException.class, () -> integration.validate(owner));
        when(services.getRegistration(VoiceService.class))
                .thenReturn(
                        new RegisteredServiceProvider<>(VoiceService.class, provider, ServicePriority.Normal, owner));
        var tool = activate("voicechat", integration).get("voicechat_access");
        var result = read(tool);
        assertTrue(result.get("listen_permission").getAsBoolean());
        assertFalse(result.get("speak_permission").getAsBoolean());
        assertFalse(result.get("connection_tested").getAsBoolean());
        verifyNoInteractions(provider);
        when(services.getRegistration(VoiceService.class)).thenReturn(null);
        assertEquals(
                ToolResult.State.ERROR,
                tool.call(context, new JsonObject()).get().state());
    }

    @Test
    void checksRequesterPermissionsActivePluginAndInteractiveTurnAtExecution() throws Exception {
        geyserTypes();
        var adapter = new GeyserAdapter();
        var tool = activate("Geyser-Spigot", adapter).get("geyser_session");
        for (var turn : List.of(
                new AgentTurn(SELF, AgentTurn.Kind.PROACTIVE),
                new AgentTurn(UUID.randomUUID(), AgentTurn.Kind.CONVERSATION)))
            assertEquals(
                    ToolResult.State.ERROR,
                    tool.call(new ToolContext(caller, turn, "en_US"), new JsonObject())
                            .get()
                            .state());
        when(caller.hasPermission("pandagpt.clientinfo")).thenReturn(false);
        assertFalse(tool.available(caller));
        assertEquals(
                ToolResult.State.ERROR,
                tool.call(context, new JsonObject()).get().state());
        when(caller.hasPermission("pandagpt.clientinfo")).thenReturn(true);
        when(owner.isEnabled()).thenReturn(false);
        assertFalse(tool.available(caller));
        when(owner.isEnabled()).thenReturn(true);
        when(manager.getPlugin("Geyser-Spigot")).thenReturn(mock(Plugin.class));
        assertFalse(tool.available(caller));
        assertEquals(
                ToolResult.State.ERROR,
                tool.call(context, new JsonObject()).get().state());
    }

    @Test
    void incompatibleSignaturesFailClosedEvenAfterPreviousSuccess() throws Exception {
        geyserTypes();
        var adapter = new GeyserAdapter();
        var tool = activate("Geyser-Spigot", adapter).get("geyser_versions");
        classes.put("org.geysermc.geyser.api.util.MinecraftVersion", String.class);
        assertThrows(NoSuchMethodException.class, () -> adapter.validate(owner));
        assertFalse(tool.available(caller));
    }
}
