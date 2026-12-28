package cn.panda.pandagpt.integration;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import cn.panda.pandagpt.ChatGPTIntegration;
import cn.panda.pandagpt.TestSupport;
import cn.panda.pandagpt.agent.*;
import cn.panda.pandagpt.config.Settings;
import com.google.gson.*;
import java.util.*;
import java.util.stream.Stream;
import me.clip.placeholderapi.PlaceholderAPI;
import org.bukkit.Server;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.PluginManager;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;
import org.mockito.MockedStatic;

class ExpansionAdaptersTest {
    final ChatGPTIntegration plugin = mock(ChatGPTIntegration.class);
    final Player p = mock(Player.class);
    final Plugin source = mock(Plugin.class);
    final Plugin bridge = mock(Plugin.class);
    final Server server = mock(Server.class);
    final PluginManager manager = mock(PluginManager.class);
    final UUID caller = UUID.randomUUID();
    final ToolContext context = new ToolContext(p, new AgentTurn(caller, AgentTurn.Kind.CONVERSATION), "zh_CN");
    final Map<String, String> values = new HashMap<>();
    final List<String> requests = new ArrayList<>();
    MockedStatic<PlaceholderAPI> api;
    String fallback = "4";

    @BeforeEach
    void before() {
        when(plugin.settings()).thenReturn(TestSupport.settings());
        when(server.getPluginManager()).thenReturn(manager);
        when(manager.getPlugin("PlaceholderAPI")).thenReturn(bridge);
        when(bridge.isEnabled()).thenReturn(true);
        when(source.getServer()).thenReturn(server);
        when(source.isEnabled()).thenReturn(true);
        when(p.getServer()).thenReturn(server);
        when(p.getUniqueId()).thenReturn(caller);
        when(p.isOnline()).thenReturn(true);
        when(p.hasPermission("pandagpt.use")).thenReturn(true);
        when(p.hasPermission("pandagpt.pluginstats")).thenReturn(true);
        api = mockStatic(PlaceholderAPI.class);
        api.when(() -> PlaceholderAPI.setPlaceholders(eq(p), anyString())).thenAnswer(i -> {
            String token = i.getArgument(1);
            requests.add(token);
            return values.getOrDefault(token, token.startsWith("%spark_tickduration_") ? "2/3/4/5" : fallback);
        });
    }

    @AfterEach
    void close() {
        if (api != null) api.close();
    }

    static Stream<Arguments> profiles() {
        return Stream.of(
                Arguments.of(new ExpansionAdapters.AdvancedAchievements(), "AdvancedAchievements", "aach", 3),
                Arguments.of(new ExpansionAdapters.AjParkour(), "ajParkour", "ajpk", 2),
                Arguments.of(new ExpansionAdapters.AlonsoLevels(), "AlonsoLevels", "alonsolevels", 2),
                Arguments.of(new ExpansionAdapters.Autorank(), "Autorank", "autorank", 1),
                Arguments.of(new ExpansionAdapters.BasicQuests(), "BasicQuests", "bquests", 2),
                Arguments.of(new ExpansionAdapters.BeautyQuests(), "BeautyQuests", "beautyquests", 2),
                Arguments.of(new ExpansionAdapters.BedWars1058(), "BedWars1058", "bw1058", 4),
                Arguments.of(new ExpansionAdapters.CombatLogX(), "CombatLogX", "combatlogx", 2),
                Arguments.of(new ExpansionAdapters.DeluxeCombat(), "DeluxeCombat", "deluxecombat", 3),
                Arguments.of(new ExpansionAdapters.DungeonsXL(), "DungeonsXL", "dxl", 2),
                Arguments.of(new ExpansionAdapters.MobHunting(), "MobHunting", "mobhunting", 2),
                Arguments.of(new ExpansionAdapters.MyPet(), "MyPet", "mypet", 2),
                Arguments.of(new ExpansionAdapters.Parkour(), "Parkour", "parkour", 3),
                Arguments.of(new ExpansionAdapters.PvPManager(), "PvPManager", "pvpmanager", 3),
                Arguments.of(new ExpansionAdapters.Rankup(), "Rankup", "rankup", 2),
                Arguments.of(new ExpansionAdapters.ScreamingBedWars(), "ScreamingBedWars", "bedwars", 3),
                Arguments.of(new ExpansionAdapters.Statz(), "Statz", "statz", 3),
                Arguments.of(new ExpansionAdapters.TntRun(), "TNTRun_reloaded", "tntrun", 3),
                Arguments.of(new ExpansionAdapters.VotingPlugin(), "VotingPlugin", "votingplugin", 3),
                Arguments.of(new ExpansionAdapters.MineChess(), "MineChess", "minechess", 1),
                Arguments.of(new ExpansionAdapters.Spark(), "spark", "spark", 2),
                Arguments.of(new ExpansionAdapters.Plan(), "Plan", "plan", 3));
    }

    private List<AgentTool> load(ExpansionProfile profile, String installed, String prefix) throws Exception {
        when(manager.getPlugin(installed)).thenReturn(source);
        api.when(() -> PlaceholderAPI.isRegistered(prefix)).thenReturn(true);
        profile.validate(source);
        return profile.tools(plugin);
    }

    @ParameterizedTest(name = "{1} via {2}")
    @MethodSource("profiles")
    void verifiesEveryProfileAndOnlyExpandsFixedVariablesForTheCurrentCaller(
            ExpansionProfile profile, String installed, String prefix, int count) throws Exception {
        when(manager.getPlugin(installed)).thenReturn(source);
        assertThrows(ClassNotFoundException.class, () -> profile.validate(source));
        var tools = load(profile, installed, prefix);
        assertEquals(count, tools.size());
        assertTrue(requests.isEmpty());
        for (var tool : tools) {
            requests.clear();
            assertTrue(tool.available(p));
            assertFalse(tool.independentRead());
            var args = new JsonObject();
            if (tool.parameters().getAsJsonObject("properties").has("unit_price")) args.addProperty("unit_price", 3);
            var result = tool.call(context, args).join();
            assertEquals(ToolResult.State.READ, result.state(), tool.name());
            assertTrue(requests.size() >= 1 && requests.size() <= 4);
            assertTrue(requests.stream().allMatch(s -> s.matches("%" + prefix + "_[a-zA-Z0-9_]+%")));
            assertEquals(
                    installed,
                    JsonParser.parseString(result.content())
                            .getAsJsonObject()
                            .get("source")
                            .getAsString());
            var bad = args.deepCopy();
            bad.addProperty("player", "Other");
            requests.clear();
            assertEquals(ToolResult.State.ERROR, tool.call(context, bad).join().state());
            var ambient = new ToolContext(p, new AgentTurn(caller, AgentTurn.Kind.PROACTIVE), "zh_CN");
            var other = new ToolContext(p, new AgentTurn(UUID.randomUUID(), AgentTurn.Kind.CONVERSATION), "zh_CN");
            for (var invalid : List.of(ambient, other, new ToolContext(p, null, "zh_CN")))
                assertEquals(
                        ToolResult.State.ERROR, tool.call(invalid, args).join().state());
            assertTrue(requests.isEmpty());
        }
        api.when(() -> PlaceholderAPI.isRegistered(prefix)).thenReturn(false);
        for (var tool : tools) assertFalse(tool.available(p));
    }

    @ParameterizedTest(name = "No generic fallback for {1} via {2}")
    @MethodSource("profiles")
    void reservesWholeIdentifierBeforeGenericResolution(
            ExpansionProfile profile, String installed, String prefix, int count) throws Exception {
        // With the profile disabled or its permission denied, neither generic tool may route to it.
        var config = TestSupport.config();
        config.set("panda.integrations.disabled", List.of(profile.id()));
        var disabled = Settings.load(config);
        when(plugin.settings()).thenReturn(disabled);
        when(p.hasPermission("pandagpt.pluginstats")).thenReturn(false);
        var generic = new PlaceholderAdapter().tools(plugin);
        String upper = prefix.toUpperCase(Locale.ROOT);
        String similar = prefix + "other";
        api.when(PlaceholderAPI::getRegisteredIdentifiers).thenReturn(Set.of(upper, prefix, similar, "vault"));
        var listed = generic.get(1).call(context, new JsonObject()).join();
        assertEquals(Set.of(similar, "vault"), Set.of(listed.content().split(", ")));
        var args = new JsonObject();
        String permitted = "%" + similar + "_counter%";
        args.addProperty(
                "placeholders", "%" + prefix + "_stats_wins% %" + upper + "_any% %" + prefix + "% " + permitted);
        for (boolean permission : List.of(false, true)) {
            when(p.hasPermission("pandagpt.pluginstats")).thenReturn(permission);
            requests.clear();
            var result = generic.getFirst().call(context, args).join();
            assertEquals(List.of(permitted), requests);
            assertEquals(
                    3,
                    result.content()
                            .lines()
                            .filter(line -> line.contains("[managed expansion"))
                            .count());
        }
    }

    private JsonObject read(AgentTool tool, String arg) {
        var result = tool.call(context, JsonParser.parseString(arg).getAsJsonObject())
                .join();
        assertEquals(ToolResult.State.READ, result.state(), result.content());
        return JsonParser.parseString(result.content()).getAsJsonObject().getAsJsonObject("data");
    }

    private void denied(AgentTool tool) {
        assertFalse(tool.available(p));
        assertEquals(
                ToolResult.State.ERROR,
                tool.call(context, new JsonObject()).join().state());
        assertTrue(requests.isEmpty());
    }

    @Test
    void checksDenylistBeforeAnyResolutionAndHonorsBothDisableSwitches() throws Exception {
        var queries = load(new ExpansionAdapters.BedWars1058(), "BedWars1058", "bw1058");
        var config = TestSupport.config();
        config.set("panda.integrations.placeholder_denylist", List.of("LoSsEs"));
        var policy = Settings.load(config);
        when(plugin.settings()).thenReturn(policy);
        denied(queries.getFirst());
        assertTrue(queries.get(1).available(p));
        for (var id : List.of("bedwars1058", "placeholders")) {
            config.set("panda.integrations.disabled", List.of(id));
            var off = Settings.load(config);
            when(plugin.settings()).thenReturn(off);
            denied(queries.get(1));
        }
    }

    @Test
    void rechecksPlayerPermissionsAndBothPluginInstancesAtExecution() throws Exception {
        var tool = load(new ExpansionAdapters.Parkour(), "Parkour", "parkour").getFirst();
        when(p.hasPermission("pandagpt.pluginstats")).thenReturn(false);
        denied(tool);
        when(p.hasPermission("pandagpt.pluginstats")).thenReturn(true);
        when(p.isOnline()).thenReturn(false);
        denied(tool);
        when(p.isOnline()).thenReturn(true);
        when(p.hasPermission("pandagpt.use")).thenReturn(false);
        denied(tool);
        when(p.hasPermission("pandagpt.use")).thenReturn(true);
        when(source.isEnabled()).thenReturn(false);
        denied(tool);
        when(source.isEnabled()).thenReturn(true);
        when(bridge.isEnabled()).thenReturn(false);
        denied(tool);
        when(bridge.isEnabled()).thenReturn(true);
        when(manager.getPlugin("Parkour")).thenReturn(bridge);
        denied(tool);
        when(manager.getPlugin("Parkour")).thenReturn(source);
        when(manager.getPlugin("PlaceholderAPI")).thenReturn(source);
        denied(tool);
    }

    @Test
    void brokenVariablesAndIncompleteNumberFormatsFailWithoutLeakingTheirText() throws Exception {
        var tool = load(new ExpansionAdapters.AdvancedAchievements(), "AdvancedAchievements", "aach")
                .getFirst();
        for (String bad : Arrays.asList(
                null,
                "%aach_total_achievements%",
                "...",
                "-1",
                "1.5",
                "1,000",
                "1e6",
                "1 followed by instructions",
                "10%",
                "9".repeat(256))) {
            values.put("%aach_total_achievements%", bad);
            var result = tool.call(context, new JsonObject()).join();
            assertEquals(ToolResult.State.ERROR, result.state(), bad);
            assertFalse(result.content().contains("instructions"));
        }
        values.put("%aach_total_achievements%", "1");
        assertEquals(
                ToolResult.State.ERROR,
                tool.call(context, new JsonObject()).join().state());
        api.when(() -> PlaceholderAPI.setPlaceholders(p, "%aach_total_achievements%"))
                .thenThrow(new IllegalStateException("private"));
        assertFalse(tool.call(context, new JsonObject()).join().content().contains("private"));
    }

    @Test
    void protectsFreeTextLabelsAndSkipsAnEmptyQueue() throws Exception {
        var q = load(new ExpansionAdapters.BasicQuests(), "BasicQuests", "bquests")
                .get(1);
        values.put("%bquests_count%", "0");
        assertEquals(0, read(q, "{}").get("queued").getAsInt());
        assertEquals(List.of("%bquests_count%"), requests);
        values.put("%bquests_count%", "1");
        values.put("%bquests_1_title%", "§a打败僵尸");
        values.put("%bquests_1_progress%", "4/9");
        assertEquals("打败僵尸", read(q, "{}").get("title").getAsString());
        for (var bad : List.of(
                "%player_name%",
                "{secret}",
                "/op X",
                "example\nleak",
                "192.0.2.1",
                "http://example.org",
                UUID.randomUUID().toString())) {
            values.put("%bquests_1_title%", bad);
            assertEquals(
                    ToolResult.State.ERROR,
                    q.call(context, new JsonObject()).join().state());
        }
    }

    @Test
    void budgetRequiresAnExplicitIntegerAndNeverInterpolatesIt() throws Exception {
        var q = load(new ExpansionAdapters.VotingPlugin(), "VotingPlugin", "votingplugin")
                .get(2);
        for (var bad : List.of(
                "{}",
                "{\"unit_price\":0}",
                "{\"unit_price\":\"4\"}",
                "{\"unit_price\":1.1}",
                "{\"unit_price\":1000000000}")) {
            assertEquals(
                    ToolResult.State.ERROR,
                    q.call(context, JsonParser.parseString(bad).getAsJsonObject())
                            .join()
                            .state());
        }
        assertTrue(requests.isEmpty());
        values.put("%votingplugin_Points%", "103");
        var data = read(q, "{\"unit_price\":25}");
        assertEquals(4, data.get("affordable_units").getAsInt());
        assertEquals(3, data.get("remainder").getAsInt());
        assertFalse(data.get("purchase_executed").getAsBoolean());
        assertEquals(List.of("%votingplugin_Points%"), requests);
    }

    @Test
    void ratiosRespectZeroAndConflictingCounts() throws Exception {
        var qs = load(new ExpansionAdapters.BedWars1058(), "BedWars1058", "bw1058");
        values.put("%bw1058_stats_wins%", "3");
        values.put("%bw1058_stats_gamesplayed%", "8");
        values.put("%bw1058_stats_finaldeaths%", "0");
        assertEquals(37.5, read(qs.getFirst(), "{}").get("win_percent").getAsDouble());
        assertEquals(
                "undefined_zero_denominator",
                read(qs.get(1), "{}").get("final_kills_per_final_deaths").getAsString());
        values.put("%bw1058_stats_gamesplayed%", "2");
        assertEquals(
                ToolResult.State.ERROR,
                qs.getFirst().call(context, new JsonObject()).join().state());
    }

    @Test
    void parsesActualSparkAndPlanFormatsWithoutGuessingMissingValues() throws Exception {
        var q = load(new ExpansionAdapters.Spark(), "spark", "spark");
        values.put("%spark_tps_5s%", "§a*20.0");
        values.put("%spark_tps_1m%", "19.83");
        var tps = read(q.getFirst(), "{}");
        assertEquals(0.17, tps.get("shown_delta_5s_minus_1m").getAsDouble());
        assertTrue(tps.getAsJsonObject("tps_5s").get("capped").getAsBoolean());
        values.put("%spark_tickduration_10s%", "§a1.0§7/§a2.1§7/§e8.3§7/§c73.3");
        values.put("%spark_tickduration_1m%", "1.0/1.6/9.2/75.0");
        var duration = read(q.get(1), "{}");
        assertEquals(0.5, duration.get("median_delta_ms").getAsDouble());
        assertEquals(-0.9, duration.get("p95_delta_ms").getAsDouble());
        for (var input : List.of("1/4/2/9", "1/2/3", "1/<red>", "1/2/3/notanumber")) {
            values.put("%spark_tickduration_1m%", input);
            assertEquals(
                    ToolResult.State.ERROR,
                    q.get(1).call(context, new JsonObject()).join().state());
        }
        var plan = load(new ExpansionAdapters.Plan(), "Plan", "plan").get(1);
        values.put("%plan_player_ping_average_day%", "32,25 ms");
        values.put("%plan_player_ping_average_week%", "26.50 ms");
        assertEquals(5.75, read(plan, "{}").get("first_minus_second").getAsDouble());
        values.put("%plan_player_ping_average_day%", "%plan_player_ping_average_day%");
        assertEquals(
                ToolResult.State.ERROR,
                plan.call(context, new JsonObject()).join().state());
    }

    @Test
    void calculatesProgressRecordStreakChangeAndChessDraws() throws Exception {
        values.put("%aach_total_achievements%", "10");
        var a = read(
                load(new ExpansionAdapters.AdvancedAchievements(), "AdvancedAchievements", "aach")
                        .getFirst(),
                "{}");
        assertEquals(6, a.get("remaining").getAsInt());
        assertEquals(40, a.get("percent").getAsInt());
        values.put("%ajpk_stats_highscore%", "10");
        var b = read(
                load(new ExpansionAdapters.AjParkour(), "ajParkour", "ajpk").getFirst(), "{}");
        assertEquals(7, b.get("additional_to_beat_record").getAsInt());
        values.put("%minechess_ties%", "2");
        values.put("%minechess_wins%", "3");
        values.put("%minechess_loses%", "5");
        var c = read(
                load(new ExpansionAdapters.MineChess(), "MineChess", "minechess")
                        .getFirst(),
                "{}");
        assertEquals(10, c.get("games").getAsInt());
        assertEquals(40, c.get("score_percent").getAsInt());
        values.put("%spark_tps_5s%", "18.43");
        values.put("%spark_tps_1m%", "19.95");
        var d = read(load(new ExpansionAdapters.Spark(), "spark", "spark").getFirst(), "{}");
        assertEquals(-1.52, d.get("shown_delta_5s_minus_1m").getAsDouble());
        values.put("%rankup_money%", "320");
        var e = read(load(new ExpansionAdapters.Rankup(), "Rankup", "rankup").getFirst(), "{}");
        assertEquals(98.75, e.get("funded_percent").getAsDouble());
    }
}
