package cn.panda.pandagpt.agent;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import cn.panda.pandagpt.ChatGPTIntegration;
import cn.panda.pandagpt.agent.tools.*;
import cn.panda.pandagpt.i18n.LocalizedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SkillLibraryTest {
    @TempDir
    Path folder;

    @Test
    void everyBuiltInSkillParsesAndEveryToolItNamesExists() throws Exception {
        var plugin = mock(ChatGPTIntegration.class);
        var registry = new ToolRegistry()
                .register(AssistantTools.create(plugin))
                .register(RuntimeTools.create(plugin))
                .register(PlaceTools.create(plugin))
                .register(GoalTools.create(plugin))
                .register(WorldTools.create(plugin))
                .register(VisionTools.create(plugin))
                .register(SceneTools.create(plugin))
                .register(CommandTools.create(plugin))
                .register(BuildTools.create(plugin))
                .register(NavigationTools.create(plugin))
                .register(ReminderTools.create(plugin))
                .register(JournalTools.create(plugin))
                .register(MemoryTools.create(plugin))
                .register(InspectTools.create(plugin))
                .register(ExpeditionTools.create(plugin))
                .register(PlanningTools.create(plugin))
                .register(FieldTools.create(plugin))
                .register(EngineeringTools.create())
                .register(PlayerWorkbenchTools.create(plugin))
                .register(InsightTools.create(plugin))
                .register(SightTools.create(plugin))
                .register(ProjectTools.create());
        // 外部插件的 API 在测试类路径上，可以实例化全部适配器检查技能与工具的对应关系。
        Set<String> integrationIds = new HashSet<>();
        for (var spec : cn.panda.pandagpt.integration.Integrations.SPECS) {
            var integration = cn.panda.pandagpt.integration.Integrations.load(spec);
            assertEquals(spec.id(), integration.id());
            integrationIds.add(spec.id());
            registry.register(integration.tools(plugin));
        }
        var skills = SkillLibrary.load(null, Set.of());
        for (Skill skill : skills.all()) {
            for (String requirement : skill.requires()) {
                assertTrue(integrationIds.contains(requirement), skill.name() + " requires unknown " + requirement);
            }
        }
        var withoutPlugins = SkillLibrary.load(null, Set.of(), requirement -> false);
        assertNull(withoutPlugins.get("economy"));
        assertNull(withoutPlugins.get("quests-and-jobs"));
        assertNotNull(withoutPlugins.get("building"));
        assertEquals(SkillLibrary.BUILT_IN.size(), skills.all().size());
        Set<String> owned = new HashSet<>();
        for (Skill skill : skills.all()) {
            assertFalse(skill.instructions().isBlank(), skill.name());
            for (String tool : skill.tools()) {
                assertNotNull(registry.get(tool), skill.name() + " names missing tool " + tool);
                assertTrue(owned.add(tool), tool + " belongs to two skills");
            }
        }
        // 每个工具都必须由某个技能启用，否则模型永远看不到它。
        registry.all().forEach(tool -> assertTrue(owned.contains(tool.name()), tool.name() + " has no skill"));
        assertEquals(426, owned.size());
        assertEquals(73, integrationIds.size());
        assertEquals(135, skills.all().size());
        assertEquals(
                260,
                skills.all().stream()
                        .filter(s -> SkillLibrary.RELEASE_SKILLS.contains(s.name()))
                        .flatMap(s -> s.tools().stream())
                        .distinct()
                        .count());
        assertEquals(owned, ToolExamples.all().keySet());
        var config = new org.bukkit.configuration.file.YamlConfiguration();
        try (var input = getClass().getResourceAsStream("/plugin.yml")) {
            assertNotNull(input);
            config.load(new java.io.InputStreamReader(input, java.nio.charset.StandardCharsets.UTF_8));
        }
        for (var spec : cn.panda.pandagpt.integration.Integrations.SPECS) {
            assertTrue(config.getStringList("softdepend").contains(spec.plugin()), spec.plugin());
            assertTrue(skills.all().stream().anyMatch(s -> s.requires().contains(spec.id())), spec.id());
        }
        var real = new java.util.LinkedHashMap<String, AgentTool>();
        registry.all().forEach(tool -> real.put(tool.name(), tool));
        for (var row : ToolExamples.all().values())
            for (var prompt : java.util.List.of(row.zh(), row.en())) {
                var router =
                        new ToolRouter(skills, real, java.util.List.of(cn.panda.pandagpt.ai.Message.user(prompt)), "");
                var initial = router.declarations();
                assertTrue(
                        initial.stream()
                                .anyMatch(d -> d.get("name").getAsString().equals(row.name())),
                        prompt);
                assertTrue(initial.size() <= 14);
            }
        if (Boolean.getBoolean("pandagpt.exportTools")) {
            var declarations =
                    registry.all().stream().map(AgentTool::declaration).toList();
            Files.writeString(
                    Path.of("target/tool-declarations.json"),
                    new com.google.gson.GsonBuilder()
                            .disableHtmlEscaping()
                            .setPrettyPrinting()
                            .create()
                            .toJson(declarations));
        }
        var brief = skills.catalog(real.keySet(), "这个漏斗被锁了吗，物品往哪里走？", 150);
        assertTrue(brief.contains("## Skill: panda"));
        assertTrue(brief.contains("- sight-wiring:"), brief);
        assertTrue(brief.contains("find_tools"));
        assertFalse(
                skills.catalog(Set.of("inspect_target"), "sight-wiring", 150).contains("- sight-wiring:"));
        String catalogue = skills.catalog();
        assertTrue(brief.length() < catalogue.length());
        assertTrue(catalogue.contains("## Skill: panda"));
        assertTrue(catalogue.contains("- vision:"));
        assertFalse(catalogue.contains("## Skill: vision"));
    }

    @Test
    void customSkillsOverrideOrExtendAndDisabledSkillsDisappear() throws Exception {
        Files.writeString(folder.resolve("events.md"), """
                ---
                name: events
                description: 本周服务器活动
                ---
                周六晚上八点在主城举行建筑比赛。
                """);
        Files.writeString(folder.resolve("vision.md"), """
                ---
                name: vision
                description: 自定义视觉
                tools: look
                ---
                只在玩家要求时使用 look。
                """);
        var skills = SkillLibrary.load(folder, Set.of("commands"));
        assertTrue(skills.get("events").instructions().contains("建筑比赛"));
        assertEquals(java.util.List.of("look"), skills.get("vision").tools());
        assertNull(skills.get("commands"));
        assertFalse(skills.enabledTools().contains("propose_command"));
        assertFalse(skills.enabledTools().contains("focus_object"));
    }

    @Test
    void malformedSkillFilesAreRejectedWithTheirName() throws Exception {
        Files.writeString(folder.resolve("broken.md"), "no header");
        var error = assertThrows(LocalizedIOException.class, () -> SkillLibrary.load(folder, Set.of()));
        assertTrue(error.getMessage().contains("broken.md"));
        Files.writeString(folder.resolve("broken.md"), "---\nname: Bad Name\ndescription: x\n---\nbody");
        assertThrows(LocalizedIOException.class, () -> SkillLibrary.load(folder, Set.of()));
    }

    @Test
    void promptsRenderVariablesAndCanBeOverridden() throws Exception {
        var bundled = PromptLibrary.load(null);
        String system =
                bundled.render("system", Map.of("personality", "我是熊猫", "skills", "SKILLS", "language", "ja_JP"));
        assertTrue(system.startsWith("我是熊猫"));
        assertTrue(system.contains("SKILLS"));
        assertTrue(system.contains("ja_JP"));
        assertTrue(system.contains("{{snapshot}}"), "unknown variables stay visible");
        Files.writeString(folder.resolve("proactive.md"), "信号：{{signal}}");
        assertEquals("信号：低血量", PromptLibrary.load(folder).render("proactive", Map.of("signal", "低血量")));
    }
}
