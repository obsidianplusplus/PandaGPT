package cn.panda.pandagpt.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import cn.panda.pandagpt.*;
import cn.panda.pandagpt.actions.ProposedCommand;
import cn.panda.pandagpt.agent.*;
import cn.panda.pandagpt.agent.tools.*;
import cn.panda.pandagpt.ai.*;
import cn.panda.pandagpt.awareness.*;
import cn.panda.pandagpt.config.Settings;
import cn.panda.pandagpt.features.FeatureService;
import cn.panda.pandagpt.listeners.ChatListener;
import cn.panda.pandagpt.perception.*;
import cn.panda.pandagpt.util.PandaLogger;
import cn.panda.pandagpt.vision.RaySample;
import cn.panda.pandagpt.vision.VisionController;
import cn.panda.pandagpt.vision.VisionRequest;
import com.google.gson.*;
import io.papermc.paper.event.player.AsyncChatEvent;
import java.io.IOException;
import java.nio.file.*;
import java.time.Clock;
import java.util.*;
import java.util.concurrent.*;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.scheduler.BukkitScheduler;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;

/** Offline regressions spanning the chat event, provider, live tool calls and server callback. */
class AgentExperienceTest {
    @TempDir
    Path data;

    final ChatGPTIntegration plugin = mock(ChatGPTIntegration.class);
    final Server server = mock(Server.class);
    final Player p = mock(Player.class);
    final World world = mock(World.class);
    final UUID id = UUID.randomUUID();
    final Clock clock = mock(Clock.class);
    final BlockingQueue<Runnable> jobs = new LinkedBlockingQueue<>();
    final List<AiRequest> requests = new CopyOnWriteArrayList<>();
    final ToolRegistry registry = new ToolRegistry();
    AssistantService service;
    SpatialMemory memory;
    FeatureService features;
    Settings settings;
    SkillLibrary skills;
    PerceptionController senses;

    @BeforeEach
    void setUp() {
        var queue = mock(BukkitScheduler.class);
        when(plugin.getServer()).thenReturn(server);
        when(server.getScheduler()).thenReturn(queue);
        when(queue.runTask(eq(plugin), any(Runnable.class))).thenAnswer(i -> {
            jobs.add(i.getArgument(1));
            return null;
        });
        when(p.getServer()).thenReturn(server);
        when(p.isOnline()).thenReturn(true);
        when(p.hasPermission("pandagpt.use")).thenReturn(true);
        when(p.getUniqueId()).thenReturn(id);
        when(p.getWorld()).thenReturn(world);
        when(world.getUID()).thenReturn(UUID.randomUUID());
        when(world.getEnvironment()).thenReturn(World.Environment.NORMAL);
        when(p.getLocation()).thenReturn(new Location(world, 10, 64, 20));
        when(p.getInventory()).thenReturn(mock(PlayerInventory.class));
        when(p.getName()).thenReturn("Alex");
        when(server.getPlayer(id)).thenReturn(p);
        doReturn(List.of(p)).when(server).getOnlinePlayers();
        when(clock.millis()).thenReturn(10000L);
    }

    void start(AiProvider model, boolean commands) throws Exception {
        var config = TestSupport.config();
        config.set("panda.model_selection.gemini.api_key", "offline-test");
        if (commands) {
            config.set("panda.command_awareness.allow_execution", true);
            when(p.hasPermission("pandagpt.actions")).thenReturn(true);
        }
        settings = Settings.load(config);
        when(plugin.settings()).thenReturn(settings);
        features = new FeatureService(settings.features(), ignored -> p, clock);
        when(plugin.features()).thenReturn(features);
        memory = new SpatialMemory(data, 4, error -> fail(error));
        memory.configure(settings.memory());
        memory.view(id);
        assertTrue(memory.drain(5000));
        when(plugin.memory()).thenReturn(memory);
        var vision = mock(VisionController.class);
        when(plugin.vision()).thenReturn(vision);
        var recipes = mock(RecipeKnowledge.class);
        when(plugin.recipes()).thenReturn(recipes);
        senses = new PerceptionController(plugin, settings.perception(), memory, recipes);
        senses.attach(vision);
        when(plugin.perception()).thenReturn(senses);
        when(plugin.knowledge()).thenReturn(new KnowledgeBase(""));
        skills = SkillLibrary.load(null, Set.of(), name -> false);
        registry.register(AssistantTools.create(plugin))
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
        service = new AssistantService(
                plugin,
                settings,
                request -> {
                    requests.add(request);
                    return model.generate(request);
                },
                mock(PandaLogger.class),
                PromptLibrary.load(null),
                skills,
                registry,
                clock,
                (onClick, ttl) -> ClickEvent.suggestCommand("offline"),
                ignored -> "{\"name\":\"Alex\"}");
        when(plugin.service()).thenReturn(service);
    }

    @AfterEach
    void tearDown() {
        if (service != null) service.close();
        if (senses != null) senses.close();
        if (memory != null) memory.close();
        if (features != null) features.close();
    }

    void ask(String q) throws Exception {
        service.ask(p, q);
        drain();
    }

    void drain() throws Exception {
        while (service.busy(id)) {
            var job = jobs.poll(5, TimeUnit.SECONDS);
            assertNotNull(job, "No scheduled callback");
            job.run();
        }
    }

    String said() {
        var c = ArgumentCaptor.forClass(Component.class);
        verify(p, atLeast(0)).sendMessage(c.capture());
        return c.getAllValues().stream()
                .map(PlainTextComponentSerializer.plainText()::serialize)
                .toList()
                .toString();
    }

    static AiResponse call(String name, String args) {
        return new AiResponse("", List.of(new ToolCall("a", name, args, null)), null);
    }

    String invoke(String name, String evidence, String args) throws Exception {
        var turn = new AgentTurn(id, AgentTurn.Kind.CONVERSATION, evidence);
        turn.bindPending(service.actions().pendingCode(id));
        var t = registry.get(name);
        assertTrue(t.available(p));
        return t.call(
                        new ToolContext(p, turn, "zh_CN"),
                        JsonParser.parseString(args).getAsJsonObject())
                .get(5, TimeUnit.SECONDS)
                .content();
    }

    @Test
    void chatBoundaries() throws Exception {
        Settings next = TestSupport.settings();
        when(plugin.settings()).thenReturn(next);
        when(plugin.isEnabled()).thenReturn(true);
        when(plugin.service()).thenReturn(mock(AssistantService.class));
        when(plugin.triggerPattern()).thenReturn(ChatListener.trigger(next.trigger(), List.of("熊猫")));
        var listener = new ChatListener(plugin);
        for (String s : List.of(
                "panda 帮我回家",
                "@Panda，帮我回家",
                "panda帮我回家",
                "Panda！看看这个",
                "熊猫，回家",
                "执行吧",
                "确认遗忘 1234",
                "panda 执行吧",
                "pandastore",
                "确认遗忘 " + id,
                "panda 连续对话",
                "好",
                "退出对话",
                "再来")) {
            var event = mock(AsyncChatEvent.class);
            when(event.message()).thenReturn(Component.text(s));
            when(event.getPlayer()).thenReturn(p);
            listener.onChat(event);
            boolean captured = !jobs.isEmpty();
            assertEquals(!List.of("执行吧", "确认遗忘 1234", "pandastore", "再来").contains(s), captured, s);
            if (captured) jobs.remove().run();
            else verify(event, never()).setCancelled(true);
            if (s.equals("好") || s.startsWith("确认遗忘 " + id)) verify(event).setCancelled(true);
        }
        verify(plugin).ask(p, "好");
        verify(plugin, never()).ask(p, "再来");
    }

    List<String> declarations(AiRequest request) {
        return request.tools().stream().map(t -> t.get("name").getAsString()).toList();
    }

    @Test
    void toolsReflectThePlayerAndTheRequest() throws Exception {
        start(r -> new AiResponse("好"), false);
        ask("你好");
        when(clock.millis()).thenReturn(16000L);
        ask("帮我带路");
        var request = requests.getFirst();
        var names = declarations(request);
        assertTrue(names.size() <= 14);
        assertNotEquals(request.tools(), requests.get(1).tools());
        assertFalse(request.systemPrompt().contains("先 look"));
        assertFalse(request.systemPrompt().contains("propose_command"));
        assertFalse(names.contains("look"));
        assertFalse(names.contains("propose_command"));
        assertTrue(declarations(requests.get(1)).contains("guide_to"));
        when(p.hasPermission("pandagpt.vision")).thenReturn(true);
        when(clock.millis()).thenReturn(22000L);
        ask("我指着那个方块是什么");
        assertTrue(declarations(requests.getLast()).contains("inspect_target"));
    }

    @Test
    void cooldownKeepsOneCorrectionInOrder() throws Exception {
        start(r -> new AiResponse("你好"), false);
        ask("你好");
        ask("是左边那个");
        service.chatTick();
        assertEquals(1, requests.size());
        when(clock.millis()).thenReturn(12000L);
        service.chatTick();
        drain();
        assertEquals("是左边那个", requests.get(1).messages().getLast().content());
    }

    @Test
    void queuedConfirmationNeverAppliesToANewProposal() throws Exception {
        start(r -> new AiResponse("好"), true);
        ask("你好");
        ask("执行吧");
        service.actions().propose(p, List.of(new ProposedCommand("help", "查看帮助")));
        when(clock.millis()).thenReturn(12000L);
        service.chatTick();
        assertEquals(1, requests.size());
        assertTrue(said().contains("发生了变化"));
        verify(p, never()).performCommand(anyString());
    }

    @Test
    void pureTextClaimNeedsAReceipt() throws Exception {
        start(r -> new AiResponse("已经设置提醒。"), false);
        ask("十分钟后提醒我回家");

        assertFalse(said().contains("已经设置提醒"));
        assertTrue(said().contains("回执"), said());
        assertEquals(0, features.reminders().active());
        assertEquals(2, requests.size());
    }

    @Test
    void failedSecondModelCallDoesNotRollbackReminder() throws Exception {
        start(
                r -> {
                    if (r.messages().getLast().role().equals("user"))
                        return call("set_reminder", "{\"text\":\"回家\",\"when\":\"minutes\",\"minutes\":10}");
                    throw new IOException("simulated second model failure");
                },
                false);
        ask("十分钟后提醒我回家");
        assertEquals(1, features.reminders().active());

        assertTrue(said().contains("#1"), said());
        when(clock.millis()).thenReturn(20000L);
        ask("十分钟后提醒我回家");
        assertEquals(1, features.reminders().active());
    }

    @Test
    void clarifyingQuestionKeepsProposal() throws Exception {
        start(r -> new AiResponse("帮助命令不收费。"), true);
        service.actions().propose(p, List.of(new ProposedCommand("help", "查看帮助")));
        assertTrue(service.actions().hasPending(id));
        ask("这个命令收费吗？");
        assertTrue(requests.getFirst().systemPrompt().contains("[help]"));

        assertTrue(service.actions().hasPending(id));
        verify(p, never()).performCommand(anyString());
    }

    @Test
    void commandDispatchFailureIsReportedToBothSides() throws Exception {
        start(r -> new AiResponse(""), true);
        service.actions().propose(p, List.of(new ProposedCommand("help", "查看帮助")));
        when(p.performCommand("help")).thenReturn(false);
        var result = invoke("respond_to_pending_action", "执行吧", "{\"decision\":\"confirm\"}");

        assertTrue(said().contains("未被接受"));
        assertTrue(result.startsWith("ERROR"));
    }

    @Test
    void smallTalkPreservesBothWakeAndReminder() throws Exception {
        start(r -> new AiResponse("好的"), false);
        ask("帮我跟进采矿准备");
        var runtime = service.runtime(id);
        runtime.update(
                "采矿", "准备", List.of(new AgentRuntime.Step("查材料", AgentRuntime.Status.in_progress)), "帮我跟进采矿准备", true);
        assertFalse(service.scheduleFollowUp(p, 60, AgentRuntime.Trigger.timer, "核对材料")
                .content()
                .startsWith("ERROR"));
        invoke("set_reminder", "十分钟后提醒我回家", "{\"text\":\"回家\",\"when\":\"minutes\",\"minutes\":10}");
        assertTrue(runtime.waiting());
        when(clock.millis()).thenReturn(17000L);
        ask("谢谢");

        assertTrue(runtime.waiting());

        assertEquals(1, features.reminders().active());
    }

    @Test
    void invisibleTargetCannotBeRecordedAsFeet() throws Exception {
        start(r -> new AiResponse(""), false);
        assertFalse(registry.get("look").available(p));
        String reply = invoke("remember_place", "记住我指着的那个箱子", "{\"name\":\"箱子\",\"target\":\"looking_at\"}");
        assertTrue(memory.drain(5000));
        assertTrue(invoke("remember_place", "记住我指着的那个箱子", "{\"name\":\"箱子\",\"target\":\"here\"}")
                .startsWith("ERROR"));
        assertTrue(memory.view(id).landmarks().isEmpty());
        assertTrue(reply.startsWith("ERROR"));
    }

    @Test
    void evidenceIsBoundOnServerAndUnknownValuesAreRejected() throws Exception {
        start(r -> new AiResponse(""), false);
        String memoryResult = invoke("remember_game_memory", "记住我喜欢中式建筑。", "{\"topic\":\"建筑风格\",\"kind\":\"fact\"}");
        assertFalse(memoryResult.startsWith("ERROR"), memoryResult);
        assertTrue(invoke("forget_conversation", "不要清空对话", "{}").startsWith("ERROR"));
        assertFalse(invoke("forget_conversation", "帮我清空对话", "{}").startsWith("ERROR"));
        String bad = invoke("set_reminder", "日落提醒我回家", "{\"text\":\"回家\",\"when\":\"dusk\"}");

        assertTrue(bad.startsWith("ERROR"));
        assertEquals(0, features.reminders().active());
        assertEquals("DIAMOND_PICKAXE", GoalProgress.normalize("钻石镐"));
        assertEquals("DIAMOND_PICKAXE", GoalProgress.normalize("diamond pickaxe"));
        assertEquals("DIAMOND_PICKAXE", GoalProgress.normalize("minecraft:diamond_pickaxe"));
    }

    @Test
    void depletedContextKeepsShortReceipt() throws Exception {
        start(r -> new AiResponse(""), false);
        String question = "十分钟后提醒我回家";
        var turn = new AgentTurn(id, AgentTurn.Kind.CONVERSATION, question);
        var tool = registry.get("set_reminder");
        var runner = new AgentRunner(
                r -> {
                    requests.add(r);
                    return r.messages().size() == 1
                            ? call("set_reminder", "{\"text\":\"回家\",\"minutes\":10}")
                            : new AiResponse("完成");
                },
                settings.agent(),
                skills,
                new AgentRunner.MainThread() {
                    public <T> CompletableFuture<T> submit(java.util.function.Supplier<CompletableFuture<T>> task) {
                        return task.get();
                    }
                },
                uuid -> p,
                settings.contextBudget());
        // Construct a nearly full request, with 300 characters left before the tool call.
        var plan = new AgentRunner.Plan(
                turn,
                "zh_CN",
                "X".repeat(settings.contextBudget() - question.length() - 300),
                List.of(new Message("user", question)),
                Map.of(tool.name(), tool),
                () -> false);
        runner.run(plan);
        var result = requests.getLast().messages().getLast().content();
        assertEquals(1, features.reminders().active());

        assertTrue(result.contains("#1"), result);
    }

    @Test
    void losingUseDuringCallFreesSession() throws Exception {
        start(r -> requests.size() == 1 ? call("list_reminders", "{}") : new AiResponse("好"), false);
        service.ask(p, "我有哪些提醒？");
        var job = jobs.poll(5, TimeUnit.SECONDS);
        assertNotNull(job);
        when(p.hasPermission("pandagpt.use")).thenReturn(false);
        job.run();
        drain();
        assertFalse(service.busy(id));
        when(p.hasPermission("pandagpt.use")).thenReturn(true);
        when(clock.millis()).thenReturn(12000L);
        ask("现在呢");
        assertEquals(2, requests.size());
    }

    @Test
    void recallWithParaphraseAndNoGeneratedCues() throws Exception {
        start(r -> new AiResponse(""), false);
        String result = invoke(
                "remember_game_memory",
                "我喜欢中式建筑",
                "{\"text\":\"我喜欢中式建筑\",\"topic\":\"建筑风格\",\"kind\":\"fact\",\"scope\":\"global\"}");
        assertTrue(result.contains("persisted"));
        String keyword = memory.gameContext(id, world.getUID(), "建筑风格", 10000L);
        String paraphrase = memory.gameContext(id, world.getUID(), "我偏爱哪种房子造型？", 10000L);

        assertTrue(keyword.contains("我喜欢中式建筑"));
        assertTrue(paraphrase.contains("我喜欢中式建筑"), paraphrase);
    }

    @Test
    void workbenchReadAnswersAnInventoryQuestionWithoutAnExtraRetry() throws Exception {
        when(p.getInventory().getStorageContents()).thenReturn(new org.bukkit.inventory.ItemStack[36]);
        start(r -> requests.size() == 1 ? call("merge_stacks", "{}") : new AiResponse("没有可合并的堆叠"), false);
        ask("我的背包里哪些堆叠可以合并？");
        assertTrue(declarations(requests.getFirst()).contains("merge_stacks"));
        assertTrue(said().contains("没有可合并"), said());
        assertEquals(2, requests.size());
    }

    @Test
    void readingSkillAddsOnlyAuthorizedTools() throws Exception {
        start(
                r -> r.messages().size() == 1 ? call("load_skill", "{\"name\":\"building\"}") : new AiResponse("好"),
                false);
        ask("你好");
        assertEquals(2, requests.size());
        assertFalse(declarations(requests.getFirst()).contains("preview_structure"));
        assertTrue(declarations(requests.getLast()).contains("preview_structure"));
        assertFalse(declarations(requests.getLast()).contains("look"));
    }

    @Test
    void referencesRemainBrieflyAvailableAcrossTurns() throws Exception {
        start(r -> requests.size() == 1 ? call("list_reminders", "{}") : new AiResponse("找到两个"), false);
        invoke("set_reminder", "十分钟后提醒我回家", "{\"text\":\"回家\",\"minutes\":10}");
        invoke("set_reminder", "五分钟后提醒我买东西", "{\"text\":\"买东西\",\"minutes\":5}");
        ask("我有哪些提醒？");
        when(clock.millis()).thenReturn(12000L);
        ask("第二个呢");
        assertFalse(requests.getLast().systemPrompt().contains("#2 买东西"));
        assertTrue(requests.getLast().messages().stream()
                .anyMatch(m -> m.role().equals("assistant") && m.content().contains("#2 买东西")));
        when(clock.millis()).thenReturn(140000L);
        ask("还有吗");
        assertTrue(requests.getLast().messages().stream()
                .noneMatch(m -> m.content().contains("#2 买东西")));
        assertFalse(requests.getLast().systemPrompt().contains("#2 买东西"));
    }

    @Test
    void diagnoseDoesNotLeakDetailsAndLegacyStepLimitStillAllowsTools() throws Exception {
        var config = TestSupport.config();
        config.set("panda.agent.max_steps", 1);
        assertEquals(2, Settings.load(config).agent().maxSteps());
        start(r -> new AiResponse("好"), false);
        String details = service.diagnose(p);
        assertTrue(details.contains("pandagpt.vision"));
        assertTrue(details.contains("allow_execution=false"), details);
        assertFalse(details.contains("offline-test"));
    }

    @Test
    void liveQuestionGetsOneChanceToCheckAndErrorsAreNotEvidence() throws Exception {
        start(r -> requests.size() == 1 ? call("list_reminders", "bad json") : new AiResponse("你有八个提醒"), false);
        ask("我有哪些提醒");
        assertFalse(said().contains("八个提醒"));
        assertTrue(said().contains("没有查到"), said());
        assertEquals(3, requests.size());
    }

    @Test
    void liveQuestionCanBeRepairedWithATool() throws Exception {
        start(
                r -> switch (requests.size()) {
                    case 1 -> new AiResponse("八条提醒");
                    case 2 -> call("list_reminders", "{}");
                    default -> new AiResponse("目前没有提醒");
                },
                false);
        ask("我有哪些提醒？");
        assertTrue(said().contains("目前没有提醒"), said());
        assertFalse(said().contains("八条提醒"));
        assertEquals(3, requests.size());
    }

    @Test
    void explicitStopReleasesQueueWithoutDroppingAPlan() throws Exception {
        start(r -> new AiResponse("旧回复"), false);
        service.ask(p, "你好");
        service.ask(p, "再看一眼");
        var runtime = service.runtime(id);
        runtime.update(
                "采矿", "准备", List.of(new AgentRuntime.Step("查材料", AgentRuntime.Status.in_progress)), "跟进采矿准备", true);
        service.scheduleFollowUp(p, 60, AgentRuntime.Trigger.timer, "核对材料");
        var oldCallback = jobs.poll(5, TimeUnit.SECONDS);
        assertNotNull(oldCallback);
        service.ask(p, "停止回答");
        when(clock.millis()).thenReturn(12000L);
        oldCallback.run();
        service.chatTick();
        assertFalse(service.busy(id));
        assertFalse(said().contains("旧回复"));
        assertTrue(runtime.waiting());
        assertEquals(1, requests.size());
    }

    @Test
    void standingLocationMustBeExplicit() throws Exception {
        start(r -> new AiResponse(""), false);
        assertFalse(invoke("remember_place", "把这里记成营地", "{\"name\":\"营地\",\"target\":\"here\"}")
                .startsWith("ERROR"));
        assertEquals(
                new SceneObjects.Pos(10, 64, 20),
                memory.view(id).landmarks().getFirst().position());
    }

    @Test
    void oldDefaultSkillsUpgradeInMemoryAndCustomizedCopiesWin() throws Exception {
        var folder = Files.createDirectories(data.resolve("skills"));
        var file = folder.resolve("goals.md");
        var old = """
            ---
            name: goals
            description: 跟踪玩家想获得的物品或采矿准备，用进度条显示并在合适时机提醒。
            tools: set_goal, clear_goal, goal_status
            ---
            # 目标

            目标是“背包里持有某物品达到某数量”，或特殊目标 mine（采矿准备：火把、镐、食物）。完成只核对数量，不推断获得方式。

            ## 何时设定

            只在玩家表达自己的打算时：“我想做一把铁镐”“我要去挖矿”“帮我盯着，凑 32 个铁锭”。“铁镐怎么做”只是提问，不要设定。

            - item 用 Minecraft 物品 ID（IRON_PICKAXE、TORCH、BREAD……），玩家说中文名时自行换算。
            - 数量 1 到 64，默认 1。
            - 设定后顺手用 crafting 技能看看材料够不够，给出第一步行动。

            ## 之后

            - 插件会在材料齐全、路过工作台、离家采矿准备不足时主动提醒，你不需要额外承诺。
            - “进度怎么样”→ goal_status；“不用管了”→ clear_goal。
            - 玩家的长期计划（例如“这周要建一座城堡”）更适合用 notes 技能记成待办。
            """.replace("\n", "\r\n");
        Files.writeString(file, old);
        assertTrue(BundledDefaults.legacy("skills/goals.md", old));
        assertEquals(
                SkillLibrary.load(null, Set.of()).get("goals"),
                SkillLibrary.load(folder, Set.of()).get("goals"));
        assertTrue(BundledDefaults.compare(data).contains("bundled_updates=1"));
        assertEquals(old, Files.readString(file));
        Files.writeString(file, old + "My server rule.");
        assertTrue(BundledDefaults.compare(data).contains("custom_templates=[skills/goals.md]"));
        assertTrue(
                SkillLibrary.load(folder, Set.of()).get("goals").instructions().contains("My server rule."));
    }

    @Test
    void unknownModelEnumsGetARecoverableErrorBeforeAnySideEffect() throws Exception {
        start(
                r -> requests.size() == 1
                        ? call("set_reminder", "{\"text\":\"回家\",\"when\":\"dusk\"}")
                        : new AiResponse("请确认提醒时间"),
                false);
        ask("黄昏时提醒我回家");
        assertEquals(2, requests.size());
        assertTrue(requests.getLast().messages().getLast().content().contains("sunset"));
        assertEquals(0, features.reminders().active());
    }

    void addChoice(AiProvider alternative) {
        var config = TestSupport.config();
        config.set("panda.model_selection.deepseek.api_key", "alternate-secret");
        config.set("panda.model_selection.profiles.fast.provider", "deepseek");
        config.set("panda.model_selection.profiles.fast.model", "test-model");
        config.set("panda.model_selection.profiles.fast.vision", false);
        config.set("panda.model_selection.player_choices", List.of("fast"));
        var catalog = cn.panda.pandagpt.config.ModelCatalog.load(config, settings);
        service.installModels(catalog, profile -> alternative);
    }

    @Test
    void localScanIsPermissionedPrivateInteractiveAndNeverCallsTheProvider() throws Exception {
        start(request -> new AiResponse("unexpected model call"), false);
        var vision = plugin.vision();
        ask("扫视");
        verify(vision, never()).scan(any());
        when(p.hasPermission("pandagpt.vision")).thenReturn(true);
        ask("视觉");
        assertTrue(said().contains("放大准星"), said());
        var points = new ArrayList<>(Collections.nCopies(75, RaySample.empty(RaySample.Kind.UNSENT_OR_UNLOADED)));
        points.set(
                0,
                new RaySample(
                        RaySample.Kind.HIT,
                        3,
                        "STONE",
                        "minecraft:stone",
                        "UP",
                        0,
                        15,
                        new cn.panda.pandagpt.vision.Camera.Vec3(1, 64, 5),
                        1,
                        64,
                        5));
        when(vision.scan(p)).thenReturn(CompletableFuture.completedFuture(new VisionController.Scan(points, null)));
        ask("scan");
        verify(vision).scan(p);
        var out = ArgumentCaptor.forClass(Component.class);
        verify(p, atLeastOnce()).sendMessage(out.capture());
        var grid = out.getAllValues().getLast();
        assertEquals(
                75, grid.children().stream().filter(c -> c.hoverEvent() != null).count());
        assertTrue(grid.children().stream().noneMatch(c -> c.clickEvent() != null));
        assertTrue(grid.toString().contains("XYZ  1  64  5"));
        assertTrue(requests.isEmpty());
    }

    @Test
    void textProfileNeverRequestsPngAndLookUnlocksSceneFollowups() throws Exception {
        start(r -> new AiResponse("unexpected"), false);
        when(p.hasPermission("pandagpt.vision")).thenReturn(true);
        when(p.hasPermission("pandagpt.models")).thenReturn(true);
        var seen = new CopyOnWriteArrayList<AiRequest>();
        addChoice(r -> {
            seen.add(r);
            return seen.size() == 1
                    ? call("look", "{\"lens\":\"zoom\",\"view\":\"clean\"}")
                    : new AiResponse("sampled");
        });
        when(plugin.vision().look(eq(p), eq(false), any(VisionRequest.class)))
                .thenReturn(
                        CompletableFuture.completedFuture(new VisionController.Capture("sampled", null, null, false)));
        ask("切换模型 fast");
        ask("放大准星附近的画面");
        var request = ArgumentCaptor.forClass(VisionRequest.class);
        verify(plugin.vision()).look(eq(p), eq(false), request.capture());
        assertFalse(request.getValue().image());
        assertEquals(VisionRequest.Lens.ZOOM, request.getValue().lens());
        assertEquals(2, seen.size());
        assertTrue(seen.getLast().messages().stream().noneMatch(m -> m.image() != null));
        assertTrue(seen.getLast().tools().stream()
                .anyMatch(d -> d.get("name").getAsString().equals("compare_scene")));
        assertTrue(requests.isEmpty());
    }

    @Test
    void integrationReportDistinguishesGlobalDetectionAndPermission() throws Exception {
        start(r -> new AiResponse("unexpected"), false);
        var pm = mock(org.bukkit.plugin.PluginManager.class);
        when(server.getPluginManager()).thenReturn(pm);
        when(pm.isPluginEnabled("WorldEdit")).thenReturn(true);
        when(plugin.integrations())
                .thenReturn(new cn.panda.pandagpt.integration.Integrations.Detected(List.of(), List.of("bluemap")));
        var report = service.integrationStatus(null);
        assertTrue(report.contains("WorldEdit [worldedit] reload required"), report);
        assertTrue(report.contains("BlueMap [bluemap] API mismatch"), report);
        assertTrue(report.contains("Absent: economy"), report);
        when(p.hasPermission("pandagpt.use")).thenReturn(false);
        assertEquals("Blocked: pandagpt.use", service.integrationStatus(p));
        assertTrue(requests.isEmpty());
    }

    @Test
    void plannerAndReleaseSearchStayLocal() throws Exception {
        start(r -> new AiResponse("unexpected"), false);
        ask("试算 循环赛赛程量 9 3 12");
        assertTrue(said().contains("216"), said());
        ask("calc plot_chunks -17 -2 17 35");
        assertTrue(said().contains("16"), said());
        ask("试算 循环赛赛程量 9 0 12");
        assertTrue(said().contains("…"), said());
        ask("功能 新增");
        assertTrue(said().contains("第 1/"), said());
        assertTrue(requests.isEmpty());
    }

    @Test
    void pastedCalculatorSeparatorsAreHandledLocally() throws Exception {
        start(r -> new AiResponse("unexpected"), false);
        ask("试算 ，、");
        assertTrue(said().contains("第 1/"), said());
        ask("试算 、区块覆盖，-17，-2、17，35");
        assertTrue(said().contains("16"), said());
        assertTrue(requests.isEmpty());
    }

    @Test
    void toolboxUsesLocalSearchAndShowsOnlyAccessibleTools() throws Exception {
        start(r -> new AiResponse("unexpected"), false);
        ask("功能 圆环");
        assertTrue(said().contains("半径 12"), said());
        ask("tools 2");
        assertTrue(said().contains("第 2/"), said());
        ask("插件");
        assertFalse(said().contains("BlueMap"), said());
        ask("功能 TAB");
        assertTrue(said().contains("没有匹配"), said());
        ask("功能 bluemap");
        assertTrue(said().contains("没有匹配"), said());
        assertTrue(requests.isEmpty());
    }

    @Test
    void localMenusDoNotSpendACallOrGrantModelAccess() throws Exception {
        start(r -> new AiResponse("primary"), false);
        addChoice(r -> new AiResponse("unexpected alternate"));
        ask("玩法");
        assertTrue(said().contains("地板"), said());
        assertFalse(said().contains("准星"));
        ask("模型");
        ask("切换模型 fast");
        ask("切换模型 deepseek");
        assertFalse(said().contains("test-model"));
        assertFalse(said().contains("alternate-secret"));
        assertTrue(requests.isEmpty());
        ask("你好");
        assertEquals(1, requests.size());
        assertTrue(said().contains("primary"));
    }

    @Test
    void changingProviderKeepsStylesButIsolatesConversationPlanAndActions() throws Exception {
        start(r -> new AiResponse("private first answer"), true);
        when(p.hasPermission("pandagpt.models")).thenReturn(true);
        var seen = new CopyOnWriteArrayList<AiRequest>();
        addChoice(r -> {
            seen.add(r);
            return new AiResponse("alternate reply");
        });
        ask("风格 教练");
        ask("private first message");
        assertTrue(requests.getFirst().systemPrompt().contains("Coach a learner"));
        service.actions().propose(p, List.of(new ProposedCommand("help", "查看帮助")));
        service.runtime(id)
                .update(
                        "采矿",
                        "准备",
                        List.of(new AgentRuntime.Step("查材料", AgentRuntime.Status.in_progress)),
                        "帮我跟进采矿准备",
                        true);
        ask("模型");
        assertTrue(said().contains("test-model"));
        assertFalse(said().contains("alternate-secret"));
        ask("切换模型 fast");
        assertFalse(service.actions().hasPending(id));
        assertEquals("", service.runtime(id).objective());
        assertTrue(service.diagnose(p).contains("model_choice=fast"));
        when(clock.millis()).thenReturn(12000L);
        ask("second model message");
        assertEquals(1, seen.size());
        assertEquals(1, seen.getFirst().messages().size());
        assertEquals(
                "second model message", seen.getFirst().messages().getFirst().content());
        assertTrue(seen.getFirst().systemPrompt().contains("Coach a learner"));
        assertFalse(seen.getFirst().systemPrompt().contains("private first"));
        assertFalse(seen.getFirst().systemPrompt().contains("alternate-secret"));
        ask("model default");
        when(clock.millis()).thenReturn(15000L);
        ask("switch back");
        assertEquals(2, requests.size());
        assertEquals(1, requests.getLast().messages().size());
    }

    @Test
    void foreignModelChoiceIsNeverInheritedByAnotherPlayer() throws Exception {
        start(r -> new AiResponse("server model"), false);
        var seen = new CopyOnWriteArrayList<AiRequest>();
        addChoice(r -> {
            seen.add(r);
            return new AiResponse("fast");
        });
        when(p.hasPermission("pandagpt.models")).thenReturn(true);
        ask("model fast");
        var other = mock(Player.class);
        var otherId = UUID.randomUUID();
        when(other.getUniqueId()).thenReturn(otherId);
        when(other.isOnline()).thenReturn(true);
        when(other.hasPermission("pandagpt.use")).thenReturn(true);
        when(other.getWorld()).thenReturn(world);
        when(other.getLocation()).thenReturn(new Location(world, 0, 70, 0));
        when(other.getInventory()).thenReturn(mock(PlayerInventory.class));
        when(server.getPlayer(otherId)).thenReturn(other);
        memory.view(otherId);
        assertTrue(memory.drain(5000));
        service.ask(other, "你好");
        while (service.busy(otherId))
            Objects.requireNonNull(jobs.poll(5, TimeUnit.SECONDS)).run();
        assertEquals(1, requests.size());
        assertTrue(seen.isEmpty());
        ask("original");
        assertEquals(1, seen.size());
        when(p.hasPermission("pandagpt.models")).thenReturn(false);
        when(clock.millis()).thenReturn(13000L);
        ask("permission lost");
        assertEquals(1, seen.size());
        assertEquals(1, requests.size());
        ask("new primary request");
        assertEquals(2, requests.size());
        assertEquals(1, requests.getLast().messages().size());
    }

    @Test
    void noModelSwitchInFlightAndNoSilentFallbackOnFailure() throws Exception {
        start(r -> new AiResponse("first"), false);
        when(p.hasPermission("pandagpt.models")).thenReturn(true);
        addChoice(r -> {
            throw new IOException("alternate-secret");
        });
        service.ask(p, "hello");
        service.ask(p, "model fast");
        assertFalse(service.diagnose(p).contains("model_choice=fast"));
        drain();
        ask("model fast");
        when(clock.millis()).thenReturn(14000L);
        ask("hey");
        assertTrue(service.diagnose(p).contains("model_choice=fast"));
        assertFalse(said().contains("alternate-secret"));
        assertEquals(1, requests.size());
    }

    @Test
    void grantedModelMayNotBeSelectedBySupplyingOtherProviderOrUrl() throws Exception {
        start(r -> new AiResponse("primary"), false);
        when(p.hasPermission("pandagpt.models")).thenReturn(true);
        addChoice(r -> new AiResponse("alternate"));
        ask("model deepseek");
        ask("model https://example.com");
        ask("model ../../secrets");
        assertTrue(requests.isEmpty());
        assertFalse(service.diagnose(p).contains("model_choice=fast"));
        assertFalse(said().contains("alternate-secret"));
    }
}
