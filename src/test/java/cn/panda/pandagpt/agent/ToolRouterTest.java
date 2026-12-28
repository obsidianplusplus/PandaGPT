package cn.panda.pandagpt.agent;

import static org.junit.jupiter.api.Assertions.*;

import cn.panda.pandagpt.ai.Message;
import com.google.gson.JsonObject;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ToolRouterTest {
    SkillLibrary skills;
    Map<String, AgentTool> tools;

    private static AgentTool named(String name) {
        return AgentTool.of(name, name, Schema.object(), p -> true, null, (c, a) -> ToolResult.ok("test"));
    }

    @BeforeEach
    void setup() throws Exception {
        skills = SkillLibrary.load(null, Set.of());
        tools = new LinkedHashMap<>();
        skills.enabledTools().forEach(k -> tools.put(k, named(k)));
        tools.remove("respond_to_pending_action");
        tools.remove("stay_silent");
    }

    private ToolRouter route(String text) {
        return new ToolRouter(skills, tools, List.of(Message.user(text)), "");
    }

    private static Set<String> names(ToolRouter router) {
        return router.declarations().stream()
                .map(t -> t.get("name").getAsString())
                .collect(Collectors.toSet());
    }

    private static JsonObject arg(String key, String value) {
        var args = new JsonObject();
        args.addProperty(key, value);
        return args;
    }

    @Test
    void aGuideWithoutKeywordsRemainsDiscoverableByName() {
        var result = route("你好").route("find_tools", arg("query", "redstone"));
        assertTrue(result.content().contains("load_skill: redstone"), result.content());
    }

    @Test
    void materialVariantsOfferSpecificInstructionsWithoutAnExtraSearch() {
        var expected = Map.of(
                "OAK_SAPLING", "sapling_stage",
                "WAXED_OXIDIZED_COPPER_BULB", "bulb_latch",
                "PINK_CANDLE", "candle_cluster",
                "DETECTOR_RAIL", "rail_junction",
                "SUSPICIOUS_GRAVEL", "brush_progress",
                "END_PORTAL_FRAME", "frame_eye",
                "BEACON", "beacon_base");
        expected.forEach((material, tool) -> {
            var router = route("你好");
            assertFalse(names(router).contains(tool), material);
            router.afterRead("inspect_target", material);
            assertTrue(names(router).contains(tool), material);
        });
    }

    @Test
    void closeInspectionPromotesPermittedToolsOnlyAfterAnActualRead() {
        tools.remove("sorter_threshold");
        var router = route("你好");
        var original = names(router);
        router.afterRead("inspect_target", "");
        assertEquals(original, names(router));
        router.afterRead("inspect_target", "HOPPER");
        assertTrue(names(router).contains("hopper_flow"));
        assertFalse(names(router).contains("sorter_threshold"));
        assertFalse(names(router).contains("crop_stage"));
        router.afterRead("inspect_target", "WHEAT");
        assertTrue(names(router).contains("crop_stage"));
    }

    @Test
    void paraphrasesDiscoveryAndRelatedReadsRespectAuthorization() {
        assertTrue(names(route("我现在还能装多少组石头啊")).contains("pickup_capacity"));
        assertTrue(names(route("离世界边界多远")).contains("border_clearance"));
        var plot = names(route("does my current plot belong to me"));
        assertTrue(plot.contains("plotsquared_here"), plot.toString());
        var allowed = Set.of("worldedit_selection", "locate_stack");
        assertEquals(
                "worldedit_selection",
                ToolExamples.find("worldedit", allowed, skills).getFirst().name());
        assertTrue(
                ToolExamples.find("excellent_exchange_quote", allowed, skills).isEmpty());
        assertTrue(ToolExamples.find("", Set.of(), skills).isEmpty());
        tools.remove("merge_stacks");
        var router = route("你好");
        var base = names(router);
        router.afterRead("locate_stack");
        assertTrue(names(router).containsAll(Set.of("pickup_capacity", "supply_checklist")));
        assertFalse(names(router).contains("merge_stacks"));
        for (String tool :
                List.of("via_client", "dimension_traits", "worldedit_selection", "compare_gear", "route_vector"))
            router.afterRead(tool);
        assertEquals(base.size() + 6, names(router).size());
    }

    @Test
    void initialToolsAreBoundedAndMatchDifferentPurposes() {
        var hello = names(route("你好"));
        var trip = names(route("迷路了，带我回家"));
        var reminder = names(route("十分钟后提醒我收麦子"));
        assertTrue(hello.size() <= 14 && trip.size() <= 14 && reminder.size() <= 14);
        assertFalse(hello.contains("set_reminder"));
        assertFalse(hello.contains("guide_to"));
        assertTrue(hello.containsAll(Set.of("load_skill", "find_tools", "get_player_status")));
        assertTrue(trip.containsAll(Set.of("guide_to", "list_places", "locate_place")));
        assertTrue(reminder.containsAll(Set.of("set_reminder", "list_reminders")));
        assertTrue(names(route("我这身装备下界还差啥，缺的能做吗？"))
                .containsAll(Set.of("get_player_status", "inspect_item", "find_recipes", "craftable_now")));
        assertTrue(names(route("记住我指着的那个箱子")).containsAll(Set.of("inspect_target", "remember_place")));
        for (String query : List.of("I am lost", "me perdí, a casa", "как вернуться домой", "家に帰りたい")) {
            assertTrue(names(route(query)).contains("guide_to"), query);
        }
    }

    @Test
    void visualQuestionsExposeAnAppropriateReadAndOpenOnlyPermittedFollowups() {
        assertTrue(names(route("放大准星附近，远处是什么？")).contains("look"));
        assertTrue(names(route("画面左上角的是什么？")).containsAll(Set.of("look", "inspect_pixel")));
        assertTrue(names(route("画面左边和右边的两个目标相距几格？")).containsAll(Set.of("look", "measure_scene")));
        assertTrue(names(route("再看一次，和刚才的画面比有什么变化？")).containsAll(Set.of("look", "compare_scene")));
        assertTrue(names(route("刚才扫视里的箱子呢")).contains("search_scene"));
        tools.remove("measure_scene");
        var router = route("你好");
        router.openScene();
        assertFalse(names(router).contains("measure_scene"));
        assertTrue(names(router).containsAll(Set.of("search_scene", "inspect_pixel", "compare_scene", "focus_object")));
    }

    @Test
    void everydayExpressionsPrioritizeTheirOwnDomain() {
        assertTrue(names(route("把这里记成营地")).contains("remember_place"));
        assertTrue(names(route("这事不用盯了")).containsAll(Set.of("stop_plan", "clear_goal")));
        assertFalse(names(route("我迷路了，带我回家")).contains("set_reminder"));
        assertTrue(names(route("铁镐咋做")).contains("find_recipes"));
        assertFalse(names(route("铁镐咋做")).contains("set_goal"));
        assertTrue(names(route("够做铁镐就叫我，先帮我盯着")).contains("set_goal"));
        var ordered = route("左边那个箱子，记一下").declarations().stream()
                .map(x -> x.get("name").getAsString())
                .toList();
        assertTrue(ordered.contains("look") && ordered.indexOf("look") < ordered.indexOf("inspect_target"));
    }

    @Test
    void followupsAndPendingActionsReceiveContext() {
        tools.put("respond_to_pending_action", named("respond_to_pending_action"));
        var router = new ToolRouter(
                skills,
                tools,
                List.of(Message.user("提醒我收菜"), new Message("assistant", "明天？"), Message.user("第二个呢？")),
                "goal_status update_plan");
        var names = names(router);
        assertTrue(
                names.containsAll(Set.of("respond_to_pending_action", "list_reminders", "goal_status", "update_plan")),
                names.toString());
        tools.remove("respond_to_pending_action");
        tools.put("stay_silent", named("stay_silent"));
        assertTrue(names(route("ambient")).contains("stay_silent"));
        assertFalse(names(route("ambient")).contains("respond_to_pending_action"));
    }

    @Test
    void discoveryExpandsWithinTheAuthorizedSetAndPinsHistory() {
        tools.remove("propose_command");
        var router = route("你好");
        var initial = names(router);
        assertFalse(initial.contains("set_reminder"));
        assertFalse(
                router.route("load_skill", arg("name", "reminders")).content().startsWith("ERROR"));
        assertTrue(names(router).containsAll(Set.of("set_reminder", "cancel_reminder", "list_reminders")));
        assertTrue(names(router).containsAll(initial));
        assertNull(router.route("preview_structure", new JsonObject()));
        assertTrue(names(router).contains("preview_structure"));
        assertTrue(router.route("find_tools", arg("query", "block_history"))
                .content()
                .contains("block_history"));
        assertTrue(names(router).contains("block_history"));
        assertTrue(router.route("find_tools", arg("query", " ")).content().startsWith("ERROR"));
        assertTrue(router.route("load_skill", arg("name", "no_such_skill"))
                .content()
                .startsWith("ERROR"));
        router.route("find_tools", arg("query", "propose_command"));
        assertNull(router.route("propose_command", new JsonObject()));
        assertFalse(names(router).contains("propose_command"));
    }

    @Test
    void catalogAndSkillTextNeverAdvertiseRestrictedExamples() {
        Set<String> restricted = Set.of("get_player_status", "list_server_commands", "recall_surroundings");
        var catalog = skills.catalog(restricted);
        assertTrue(catalog.contains("list_server_commands") || catalog.contains("只可查询命令"));
        assertTrue(catalog.contains("无法获取新画面"));
        assertFalse(catalog.contains("propose_command"));
        assertFalse(catalog.contains("先 look"));
        assertFalse(catalog.contains("- places:"));
        assertFalse(catalog.contains("respond_to_pending_action"));
        assertFalse(skills.instructions(skills.get("vision"), restricted).contains("inspect_target"));
        assertFalse(skills.instructions(skills.get("commands"), restricted).contains("propose_command"));
        assertTrue(skills.catalog(Set.of()).contains("- combat:"));
    }

    @Test
    void customSkillsCanBeFoundWithoutBuiltInKeywords(@TempDir Path folder) throws Exception {
        Files.writeString(folder.resolve("fest.md"), """
                ---
                name: fest
                description: 元宵灯会的谜题和彩蛋
                tools: festival_index
                keywords: [金兔集市， Paper Moon]
                ---
                A server event.
                """);
        skills = SkillLibrary.load(folder, Set.of());
        tools.put("festival_index", named("festival_index"));
        assertTrue(names(route("灯会在哪")).contains("festival_index"));
        assertEquals(List.of("金兔集市", "Paper Moon"), skills.get("fest").keywords());
        assertTrue(names(route("还有金兔集市吗")).contains("festival_index"));
        assertTrue(names(route("when is PAPER MOON?")).contains("festival_index"));
        assertFalse(skills.catalog().contains("Paper Moon"));
        assertThrows(
                java.io.IOException.class,
                () -> SkillLibrary.parse(
                        "---\nname: x\ndescription: test\nkeywords: " + "x".repeat(65) + "\n---\nbody", "x.md"));
        var small = new ToolRouter(skills, Map.of("custom", named("custom")), List.of(), "");
        assertTrue(names(small).contains("custom"));
        assertTrue(small.route("load_skill", arg("name", "fest")).content().startsWith("ERROR"));
        assertFalse(names(small).contains("festival_index"));
    }

    @Test
    void expeditionAndPlannerQuestionsExposeSpecificTools() {
        var examples = Map.of(
                "我这身能去下界吗",
                "expedition_check",
                "哪件装备快坏了",
                "gear_durability",
                "口粮够吗",
                "food_supply",
                "算一下下界门坐标",
                "portal_coordinates",
                "两点间的高差",
                "route_vector",
                "方块足够铺地板吗",
                "building_materials",
                "每批出三个",
                "batch_budget",
                "跑几趟",
                "gathering_budget",
                "需要几个箱子",
                "storage_capacity",
                "要多少煤炭",
                "smelting_budget");
        examples.forEach((q, tool) -> {
            var selected = names(route(q));
            assertTrue(selected.contains(tool), q + " " + selected);
            assertTrue(selected.size() <= 14);
        });
    }

    @Test
    void scenarioGuidesAreSearchableAndExposeOnlyEligibleFunctions() {
        tools.remove("shopkeepers_trades");
        var router = route("你好");
        assertTrue(router.route("find_tools", arg("query", "比较报价")).content().contains("barter"));
        String guide = router.route("load_skill", arg("name", "barter")).content();
        assertTrue(guide.contains("batch_budget"));
        assertFalse(guide.contains("shopkeepers_trades"));
        assertTrue(names(router).contains("batch_budget"));
        assertFalse(names(router).contains("shopkeepers_trades"));
        assertTrue(names(route("我想捡回装备")).contains("last_death"));
    }

    @Test
    void aSuccessfulLiveCheckCountsForItsOwnDomainAndRetainsBriefCandidates() {
        var turn = new TurnEvidence();
        var available = Set.of("locate_stack", "worldedit_materials", "playerpoints_budget", "economy_balance");
        turn.record("worldedit_materials", ToolResult.ok("{\"estimate_available\":false}"), 1);
        turn.record("locate_stack", ToolResult.error("read failed"), 1);
        assertTrue(turn.missingRead("我的背包里有金锭吗", available));
        turn.record("locate_stack", ToolResult.ok("slots=[2,4]"), 1);
        assertFalse(turn.missingRead("我的背包里有金锭吗", available));
        assertEquals("slots=[2,4]", turn.references().get("locate_stack"));
        turn.record("economy_balance", ToolResult.ok("cash=300"), 1);
        assertTrue(turn.missingRead("我现在有多少点券", available));
        turn.record("playerpoints_budget", ToolResult.ok("current_balance=40"), 1);
        assertFalse(turn.missingRead("我现在有多少点券", available));
        assertFalse(turn.references().containsKey("playerpoints_budget"));
    }

    @Test
    void geometryAloneDoesNotCountAsCheckingCarriedMaterials() {
        var turn = new TurnEvidence();
        turn.record("building_materials", ToolResult.ok("Required 40. No material or inventory evaluated."), 1);
        assertTrue(turn.missingRead("我包里够吗", Set.of("building_materials")));
        turn.record("building_materials", ToolResult.ok("Material=STONE carried=5 missing=35"), 1);
        assertFalse(turn.missingRead("我包里够吗", Set.of("building_materials")));
    }
}
