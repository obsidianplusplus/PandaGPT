package cn.panda.pandagpt.agent;

import cn.panda.pandagpt.ai.AiProvider;
import cn.panda.pandagpt.ai.AiRequest;
import cn.panda.pandagpt.ai.AiResponse;
import cn.panda.pandagpt.ai.Message;
import cn.panda.pandagpt.ai.ToolCall;
import cn.panda.pandagpt.config.AgentSettings;
import cn.panda.pandagpt.i18n.Lang;
import cn.panda.pandagpt.i18n.Localized;
import cn.panda.pandagpt.i18n.LocalizedIOException;
import cn.panda.pandagpt.util.FormatUtil;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.function.Supplier;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;

/**
 * Agent 的多步推理循环：请求模型 → 执行工具 → 把结果交回模型 → 重复，直到模型给出最终回答或预算耗尽。
 *
 * <p>线程：{@link #run} 在 AI 工作线程执行并阻塞等待；每个工具都通过 {@link MainThread} 切回服务器主线程执行，
 * 工作线程从不直接访问 Bukkit 对象。
 */
public final class AgentRunner {
    /** 把任务切到服务器主线程执行。 */
    @FunctionalInterface
    public interface MainThread {
        <T> CompletableFuture<T> submit(Supplier<CompletableFuture<T>> task);
    }

    /**
     * 一个回合的输入。
     *
     * @param tools 本回合可用的工具（已在主线程按权限筛选）
     * @param cancelled 会话被清除、玩家离线或插件重载时返回 true
     */
    public record Plan(
            AgentTurn turn,
            String language,
            String systemPrompt,
            List<Message> messages,
            Map<String, AgentTool> tools,
            BooleanSupplier cancelled,
            String routingContext) {
        public Plan(
                AgentTurn turn,
                String language,
                String systemPrompt,
                List<Message> messages,
                Map<String, AgentTool> tools,
                BooleanSupplier cancelled) {
            this(turn, language, systemPrompt, messages, tools, cancelled, "");
        }
    }

    /**
     * 回合结果。
     *
     * @param exhausted 达到步数或工具调用上限后被要求直接回答
     */
    public record Outcome(String text, int steps, boolean exhausted, String reasoningContent) {
        public Outcome(String text, int steps, boolean exhausted) {
            this(text, steps, exhausted, null);
        }

        @Override
        public String toString() {
            return "Outcome[steps=" + steps + ", exhausted=" + exhausted + "]";
        }
    }

    /** 读取技能说明的元工具名。 */
    public static final String LOAD_SKILL = "load_skill";

    private final AiProvider provider;
    private final AgentSettings settings;
    private final SkillLibrary skills;
    private final MainThread main;
    private final Function<UUID, Player> players;
    private final int contextBudget;
    private final boolean visionInput;

    public AgentRunner(
            AiProvider provider,
            AgentSettings settings,
            SkillLibrary skills,
            MainThread main,
            Function<UUID, Player> players) {
        this(provider, settings, skills, main, players, 128000);
    }

    public AgentRunner(
            AiProvider provider,
            AgentSettings settings,
            SkillLibrary skills,
            MainThread main,
            Function<UUID, Player> players,
            int contextBudget) {
        this(provider, settings, skills, main, players, contextBudget, true);
    }

    public AgentRunner(
            AiProvider provider,
            AgentSettings settings,
            SkillLibrary skills,
            MainThread main,
            Function<UUID, Player> players,
            int contextBudget,
            boolean visionInput) {
        this.visionInput = visionInput;
        this.provider = provider;
        this.settings = settings;
        this.skills = skills;
        this.main = main;
        this.players = players;
        this.contextBudget = contextBudget;
    }

    public Outcome run(Plan plan) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(settings.turnTimeoutSeconds());
        List<Message> messages = new ArrayList<>(plan.messages());
        ToolRouter router = new ToolRouter(skills, plan.tools(), plan.messages(), plan.routingContext());
        TurnEvidence evidence = plan.turn().evidence();
        int past = Math.max(0, messages.size() - 1);
        String system = plan.systemPrompt();
        boolean revisited = false;
        int calls = 0;
        for (int step = 1; ; step++) {
            if (plan.cancelled().getAsBoolean()) {
                throw new CancellationException();
            }
            if (System.nanoTime() >= deadline) throw new TimeoutException("Agent turn deadline exceeded.");
            var declarations = router.declarations();
            long schemaSize =
                    declarations.stream().mapToLong(d -> d.toString().length()).sum();
            evidence.declarations(declarations.size(), schemaSize);
            // Local text limit plus a separate wire envelope for schemas and image payloads.
            long envelope = Math.max(32768L, contextBudget * 3L);
            long overhead = schemaSize;
            for (var m : messages)
                if (m.image() != null) overhead += m.image().base64().length() / 4L;
            // Lose an oversized image before dropping its textual tool evidence or protocol history.
            for (int index = 0;
                    index < messages.size() && overhead + contextSize(system, messages) > envelope;
                    index++) {
                var m = messages.get(index);
                if (m.image() == null) continue;
                overhead -= m.image().base64().length() / 4L;
                messages.set(index, Message.user("[Image omitted for size. Only use the textual observation above.]"));
            }
            int budget = (int) Math.min(contextBudget, envelope - overhead);
            past = trimPast(messages, past, system, budget, 0);
            if (contextSize(system, messages) > budget) throw new LocalizedIOException("service.context_budget");
            // 最后一步或预算耗尽时仍发送工具声明（Gemini 要求历史中的函数调用有对应声明），但禁止再调用。
            boolean last = step >= settings.maxSteps() || calls >= settings.maxToolCalls();
            AiResponse response = generate(plan, new AiRequest(system, messages, declarations, last), deadline);
            if (response.toolCalls().isEmpty() || last) {
                boolean conversation = plan.turn().kind() == AgentTurn.Kind.CONVERSATION;
                boolean unsupported = conversation && evidence.unsupported(response.text());
                boolean missing = conversation
                        && evidence.missingRead(
                                plan.turn().playerEvidence(), plan.tools().keySet());
                if (missing
                        && response.text()
                                .matches(
                                        "(?is).*(无法|不能|不清楚|不确定|看不到|查不到|没有权限|不知道|请先|能否|具体指|unknown|cannot|can't|unavailable|could you clarify).*"))
                    missing = false;
                if ((unsupported || missing)
                        && !revisited
                        && !last
                        && step + 1 < settings.maxSteps()
                        && evidence.receipts().isEmpty()) {
                    // Discard the unsupported draft; never turn it into a new user instruction.
                    revisited = true;
                    system = plan.systemPrompt()
                            + "\nCheck the original request against this turn's tool results. Use an available read for live facts. Do not claim any action without its successful receipt. Do not repeat a write, infer permission, or treat a question as a request. If unavailable, explain the limitation.";
                    continue;
                }
                if (unsupported) throw new LocalizedIOException("access.unverified");
                if (missing && evidence.receipts().isEmpty()) throw new LocalizedIOException("access.unknown");
                return new Outcome(
                        response.text(), step, last && !response.toolCalls().isEmpty(), response.reasoningContent());
            }
            messages.add(Message.assistant(response));
            past = trimPast(messages, past, system, budget, 512);
            if (contextSize(system, messages) > budget) {
                throw new LocalizedIOException("service.context_budget");
            }
            AiRequest.Image image = null;
            List<ToolCall> batch = response.toolCalls();
            for (int at = 0; at < batch.size(); ) {
                int end = at + 1;
                AgentTool first = plan.tools().get(batch.get(at).name());
                if (first != null && first.independentRead()) {
                    while (end < batch.size() && end - at < settings.maxParallelReads()) {
                        AgentTool next = plan.tools().get(batch.get(end).name());
                        if (next == null || !next.independentRead()) break;
                        end++;
                    }
                }
                List<CompletableFuture<ToolResult>> pending = new ArrayList<>();
                long started = System.nanoTime();
                try {
                    for (int i = at; i < end; i++) {
                        pending.add(
                                ++calls > settings.maxToolCalls()
                                        ? CompletableFuture.completedFuture(
                                                ToolResult.error("Tool budget exhausted; answer now."))
                                        : start(plan, batch.get(i), deadline, router));
                    }
                    for (int i = at; i < end; i++) {
                        ToolResult result = await(plan, pending.get(i - at), deadline);
                        ToolCall call = batch.get(i);
                        String known = plan.tools().containsKey(call.name())
                                        || LOAD_SKILL.equals(call.name())
                                        || "find_tools".equals(call.name())
                                ? call.name()
                                : "unavailable";
                        evidence.record(known, result, TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started));
                        String content = boundedResult(call, result);
                        past = trimPast(messages, past, system, budget, content.length() + 256);
                        if (contextSize(system, messages) + content.length() + 256 > budget && result.changed()) {
                            content = "Server receipt: " + result.state() + " " + result.reference();
                        } else if (contextSize(system, messages) + content.length() + 256 > budget) {
                            content =
                                    "ERROR: Result exceeds remaining turn context budget. Narrow the query or answer from available evidence; omitted data is unknown.";
                        }
                        messages.add(Message.tool(batch.get(i), content));
                        if (plan.turn().silent()) return new Outcome("", step, false);
                        if (visionInput && result.image() != null) image = result.image();
                        if (result.state() == ToolResult.State.READ) router.afterRead(known, result.reference());
                    }
                } finally {
                    pending.forEach(f -> {
                        if (!f.isDone()) f.cancel(true);
                    });
                }
                at = end;
            }
            // 工具消息只能承载文字，图片以紧随其后的用户消息附上。
            if (image != null) {
                messages.add(Message.user(
                        "[Image returned by the look tool above. Use it together with its text "
                                + "result; it is a server-side reconstruction, not a client screenshot.]",
                        image));
            }
        }
    }

    /** Interrupt the provider when the shared deadline or player cancellation wins, including during HTTP waits. */
    private AiResponse generate(Plan plan, AiRequest request, long deadline) throws Exception {
        FutureTask<AiResponse> task = new FutureTask<>(() -> provider.generate(request));
        Thread.ofVirtual().name("pandagpt-model").start(task);
        try {
            while (true) {
                if (plan.cancelled().getAsBoolean()) throw new CancellationException();
                long remaining = deadline - System.nanoTime();
                if (remaining <= 0) throw new TimeoutException("Agent turn deadline exceeded.");
                try {
                    AiResponse response =
                            task.get(Math.min(remaining, TimeUnit.MILLISECONDS.toNanos(100)), TimeUnit.NANOSECONDS);
                    if (plan.cancelled().getAsBoolean()) throw new CancellationException();
                    if (System.nanoTime() >= deadline) throw new TimeoutException("Agent turn deadline exceeded.");
                    return response;
                } catch (TimeoutException e) {
                    if (System.nanoTime() >= deadline) throw e;
                }
            }
        } catch (ExecutionException e) {
            if (e.getCause() instanceof Exception cause) throw cause;
            throw new IllegalStateException("Model request failed.");
        } finally {
            if (!task.isDone()) task.cancel(true);
        }
    }

    private static int trimPast(List<Message> messages, int past, String system, int budget, int reserve) {
        while (past >= 2 && contextSize(system, messages) + reserve > budget) {
            messages.subList(0, 2).clear();
            past -= 2;
        }
        return past;
    }

    private static long contextSize(String system, List<Message> messages) {
        long size = system.length();
        for (Message message : messages) {
            size += message.content().length();
            if (message.reasoningContent() != null)
                size += message.reasoningContent().length();
            for (ToolCall call : message.toolCalls())
                size += call.name().length() + call.arguments().length();
        }
        return size;
    }

    private String boundedResult(ToolCall call, ToolResult result) {
        int max = settings.maxToolResultChars();
        if (result.content().length() <= max) return result.content();
        // Evidence and deletion previews must never silently lose negation, scope or affected records.
        if (call.name().contains("memory")
                || call.name().equals("forget_place")
                || call.name().equals("remove_note")
                || call.name().equals("list_notes"))
            return FormatUtil.truncate(
                    "ERROR: Complete memory evidence/preview exceeds tool result budget. Narrow the query or increase max_tool_result_chars; no partial evidence is supplied.",
                    max);
        String marker = " [TRUNCATED: missing context is unknown]";
        return FormatUtil.truncate(result.content(), Math.max(0, max - marker.length())) + marker;
    }

    private CompletableFuture<ToolResult> start(Plan plan, ToolCall call, long deadline, ToolRouter router) {
        JsonObject args;
        try {
            args = call.arguments().isBlank()
                    ? new JsonObject()
                    : JsonParser.parseString(call.arguments()).getAsJsonObject();
        } catch (JsonParseException | IllegalStateException e) {
            return CompletableFuture.completedFuture(ToolResult.error("Arguments must be a JSON object."));
        }
        try {
            ToolResult meta = router.route(call.name(), args);
            if (meta != null) return CompletableFuture.completedFuture(meta);
        } catch (IllegalStateException | IllegalArgumentException | UnsupportedOperationException e) {
            return CompletableFuture.completedFuture(
                    ToolResult.error("Invalid tool selector. Use a skill name or search query."));
        }
        AgentTool tool = plan.tools().get(call.name());
        if (tool == null) {
            return CompletableFuture.completedFuture(
                    ToolResult.error("Tool " + call.name() + " is not available to this player right now."));
        }
        String invalid = Schema.invalidChoice(tool.parameters(), args);
        if (invalid != null) return CompletableFuture.completedFuture(ToolResult.error(invalid));
        try {
            return main.submit(() -> {
                Player player = players.apply(plan.turn().player());
                if (player == null
                        || !player.isOnline()
                        || !player.hasPermission("pandagpt.use")
                        || plan.cancelled().getAsBoolean()) {
                    return CompletableFuture.failedFuture(new CancellationException());
                }
                if (System.nanoTime() >= deadline) {
                    return CompletableFuture.completedFuture(ToolResult.error("Tool timed out before execution."));
                }
                if (!tool.available(player)) {
                    return CompletableFuture.completedFuture(ToolResult.error("Tool is no longer available."));
                }
                plan.turn().toolsUsed().add(tool.name());
                if (tool.activity() != null && plan.turn().kind() == AgentTurn.Kind.CONVERSATION) {
                    player.sendActionBar(
                            Lang.component(player, Lang.Prefix.NONE, NamedTextColor.GRAY, tool.activity()));
                }
                return tool.call(new ToolContext(player, plan.turn(), plan.language(), visionInput), args);
            });
        } catch (RuntimeException e) {
            return CompletableFuture.failedFuture(e);
        }
    }

    private ToolResult await(Plan plan, CompletableFuture<ToolResult> future, long deadline)
            throws InterruptedException {
        try {
            while (true) {
                if (plan.cancelled().getAsBoolean()) throw new CancellationException();
                long remaining = deadline - System.nanoTime();
                if (remaining <= 0) {
                    future.cancel(true);
                    return ToolResult.error("Tool timed out.");
                }
                try {
                    return future.get(Math.min(remaining, TimeUnit.MILLISECONDS.toNanos(100)), TimeUnit.NANOSECONDS);
                } catch (TimeoutException e) {
                    // Recheck turn cancellation and the shared deadline while reads are pending.
                }
            }
        } catch (ExecutionException e) {
            Throwable cause = e.getCause();
            if (cause instanceof CancellationException cancelled) {
                throw cancelled;
            }
            // 本地化异常的信息已脱敏，可以直接告诉模型原因。
            return ToolResult.error(
                    cause instanceof Localized localized
                            ? localized.localized().render("en_US")
                            : "Tool failed: " + cause.getClass().getSimpleName());
        }
    }

    /** load_skill 元工具的声明。 */
    public static JsonObject loadSkillDeclaration() {
        JsonObject function = new JsonObject();
        function.addProperty("name", LOAD_SKILL);
        function.addProperty(
                "description",
                "Read the full instructions of a loadable skill before using its tools for something non-trivial.");
        function.add("parameters", Schema.object(Schema.string("name", "Skill name from the catalogue", true)));
        return function;
    }
}
