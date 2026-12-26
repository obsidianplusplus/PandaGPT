package cn.panda.pandagpt.agent;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import cn.panda.pandagpt.ChatGPTIntegration;
import cn.panda.pandagpt.TestSupport;
import cn.panda.pandagpt.actions.ActionController;
import cn.panda.pandagpt.actions.ProposedCommand;
import cn.panda.pandagpt.agent.tools.AssistantTools;
import cn.panda.pandagpt.agent.tools.ReminderTools;
import cn.panda.pandagpt.agent.tools.RuntimeTools;
import cn.panda.pandagpt.config.Settings;
import cn.panda.pandagpt.features.FeatureService;
import cn.panda.pandagpt.service.AssistantService;
import cn.panda.pandagpt.util.PandaLogger;
import com.google.gson.JsonParser;
import java.time.Clock;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import net.kyori.adventure.text.event.ClickEvent;
import org.bukkit.Server;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ActionToolTest {
    private final UUID id = UUID.randomUUID();
    private final Player player = mock(Player.class);
    private final ChatGPTIntegration plugin = mock(ChatGPTIntegration.class);
    private final AssistantService service = mock(AssistantService.class);
    private final ToolRegistry tools = new ToolRegistry();
    private final Clock clock = mock(Clock.class);
    private AgentRuntime runtime;
    private ActionController actions;
    private FeatureService features;

    @BeforeEach
    void setup() {
        when(player.getUniqueId()).thenReturn(id);
        when(player.getServer()).thenReturn(mock(Server.class));
        when(player.hasPermission(anyString())).thenReturn(true);
        when(player.isOnline()).thenReturn(true);
        when(clock.millis()).thenReturn(10000L);
        var config = TestSupport.config();
        config.set("panda.command_awareness.allow_execution", true);
        var settings = Settings.load(config);
        when(plugin.settings()).thenReturn(settings);
        when(plugin.service()).thenReturn(service);
        runtime = new AgentRuntime(settings.agent().runtime());
        when(service.runtime(id)).thenReturn(runtime);
        doAnswer(i -> {
                    runtime.cancelFollowUp();
                    return null;
                })
                .when(service)
                .cancelProactive(id);
        actions = new ActionController(
                settings, mock(PandaLogger.class), clock, (onClick, ttl) -> ClickEvent.suggestCommand("test"));
        when(service.actions()).thenReturn(actions);
        features = new FeatureService(settings.features(), uuid -> player, clock);
        when(plugin.features()).thenReturn(features);
        tools.register(AssistantTools.create(plugin))
                .register(ReminderTools.create(plugin))
                .register(RuntimeTools.create(plugin));
    }

    private ToolResult call(String name, String request, String args) throws Exception {
        var turn = new AgentTurn(id, AgentTurn.Kind.CONVERSATION, request);
        turn.bindPending(actions.pendingCode(id));
        return tools.get(name)
                .call(
                        new ToolContext(player, turn, "zh_CN"),
                        JsonParser.parseString(args).getAsJsonObject())
                .get(5, TimeUnit.SECONDS);
    }

    @Test
    void naturalChatClearRequiresTheExplicitObjectAndRejectsQuotedOrConditionalText() throws Exception {
        for (String request : List.of("请帮我清空对话！", "清除一下聊天记录", "把刚才的对话忘掉", "please clear my chat history")) {
            assertEquals(
                    ToolResult.State.READ,
                    call("forget_conversation", request, "{}").state(),
                    request);
        }
        for (String request :
                List.of("别帮我清空对话", "如果要清空对话呢", "忘掉吧", "怎么清空对话？", "他说“清空对话”", "清空对话？", "do not clear my chat")) {
            assertEquals(
                    ToolResult.State.ERROR,
                    call("forget_conversation", request, "{}").state(),
                    request);
        }
    }

    @Test
    void onlyTheOriginalProposalCanBeConfirmedAndRejectionIsVisibleToModel() throws Exception {
        String confirm = "{\"decision\":\"confirm\"}";
        actions.propose(player, List.of(new ProposedCommand("help", "")));
        assertEquals(
                ToolResult.State.ERROR,
                call("respond_to_pending_action", "这个收费吗", confirm).state());
        assertTrue(actions.hasPending(id));
        var old = new AgentTurn(id, AgentTurn.Kind.CONVERSATION, "执行吧");
        old.bindPending(actions.pendingCode(id));
        actions.propose(player, List.of(new ProposedCommand("help 2", "")));
        var tool = tools.get("respond_to_pending_action");
        var wrongPlayer = new AgentTurn(UUID.randomUUID(), AgentTurn.Kind.CONVERSATION, "确认");
        wrongPlayer.bindPending(actions.pendingCode(id));
        assertEquals(
                ToolResult.State.ERROR,
                tool.call(
                                new ToolContext(player, wrongPlayer, "zh_CN"),
                                JsonParser.parseString(confirm).getAsJsonObject())
                        .get()
                        .state());
        assertEquals(
                ToolResult.State.ERROR,
                tool.call(
                                new ToolContext(player, old, "zh_CN"),
                                JsonParser.parseString(confirm).getAsJsonObject())
                        .get()
                        .state());
        verify(player, never()).performCommand(anyString());
        var denied = call("respond_to_pending_action", "执行吧", confirm);
        assertEquals(ToolResult.State.ERROR, denied.state());
        assertTrue(denied.content().contains("REJECTED"));
        verify(player).performCommand("help 2");
        assertFalse(actions.hasPending(id));
        when(player.performCommand("help")).thenReturn(true);
        actions.propose(player, List.of(new ProposedCommand("help", ""), new ProposedCommand("help 2", "")));
        var partial = call("respond_to_pending_action", "确认", confirm);
        assertEquals(ToolResult.State.PARTIAL, partial.state());
        assertEquals("1/2", partial.reference());
    }

    @Test
    void remindersRejectUnspecifiedOrInvalidTriggersAndReusePendingWritesOnRetry() throws Exception {
        for (String args : List.of(
                "",
                "\"when\":\"dusk\",",
                "\"when\":\"minutes\",",
                "\"when\":\"night\",\"minutes\":7,",
                "\"minutes\":1.2,")) {
            assertEquals(
                    ToolResult.State.ERROR,
                    call("set_reminder", "提醒我回家", "{" + args + "\"text\":\"回家\"}")
                            .state());
        }
        assertEquals(0, features.reminders().active());
        String args = "{\"when\":\"minutes\",\"minutes\":10,\"text\":\"回家\"}";
        var first = call("set_reminder", "十分钟后提醒我回家", args);
        assertTrue(first.changed());
        assertEquals("#1 10 min · 回家", first.reference());
        when(clock.millis()).thenReturn(20000L);
        var retry = call("set_reminder", "十分钟后提醒我回家", args.replace("回家", "该回家了"));
        assertEquals("#1 590 s · 回家", retry.reference());
        assertEquals(1, features.reminders().active());
        assertEquals(610000L, features.reminders().list(id).getFirst().due());
        assertEquals("#2 10 min · 回家", call("set_reminder", "再加一条一样的提醒", args).reference());
        assertEquals(2, features.reminders().active());
        assertTrue(call("cancel_reminder", "取消第二条", "{\"id\":2}").changed());
        assertEquals(1, features.reminders().active());
    }

    @Test
    void serverBindsPlanEvidenceAndStoppingAPlanDoesNotTouchReminders() throws Exception {
        String args =
                "{\"objective\":\"准备下界\",\"activity\":\"准备\",\"steps\":[{\"description\":\"护甲\",\"status\":\"pending\"}]}";
        assertTrue(call("update_plan", "先不要去下界，帮我准备装备", args).changed());
        assertTrue(runtime.context().contains("先不要去下界，帮我准备装备"));
        String forged = "{\"request_evidence\":\"去下界\"," + args.substring(1);
        assertEquals(ToolResult.State.ERROR, call("update_plan", "不去下界", forged).state());
        runtime.schedule(60, AgentRuntime.Trigger.timer, "检查", "baseline", 10000L);
        call("set_reminder", "天黑提醒我回家", "{\"when\":\"night\",\"text\":\"回家\"}");
        assertTrue(call("stop_plan", "不用盯着了", "{}").changed());
        assertFalse(runtime.waiting());
        assertFalse(runtime.objective().isEmpty());
        var proactive = new AgentTurn(id, AgentTurn.Kind.PROACTIVE, "stop");
        var stop = tools.get("stop_plan");
        assertEquals(
                ToolResult.State.ERROR,
                stop.call(
                                new ToolContext(player, proactive, "zh_CN"),
                                JsonParser.parseString("{\"mode\":\"all\"}").getAsJsonObject())
                        .get()
                        .state());
        assertTrue(call("stop_plan", "取消这项计划", "{\"mode\":\"all\"}").changed());
        assertTrue(runtime.objective().isEmpty());
        assertEquals(1, features.reminders().active());
    }
}
