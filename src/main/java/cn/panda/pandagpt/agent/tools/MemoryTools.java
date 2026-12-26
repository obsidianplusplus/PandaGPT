package cn.panda.pandagpt.agent.tools;

import static cn.panda.pandagpt.agent.Schema.bool;
import static cn.panda.pandagpt.agent.Schema.choice;
import static cn.panda.pandagpt.agent.Schema.object;
import static cn.panda.pandagpt.agent.Schema.string;

import cn.panda.pandagpt.ChatGPTIntegration;
import cn.panda.pandagpt.agent.AgentTool;
import cn.panda.pandagpt.agent.Schema;
import cn.panda.pandagpt.agent.ToolContext;
import cn.panda.pandagpt.agent.ToolResult;
import cn.panda.pandagpt.memory.GameMemory;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.regex.Pattern;

/** 游戏记忆工具：原始证据写入、需求检索、独立蒸馏与遗忘；写入结果等待实际落盘。 */
public final class MemoryTools {
    private static final Gson JSON = new Gson();
    // Only veto a direct refusal to store. A statement like “记住我不喜欢下界” is valid evidence.
    private static final Pattern NO_STORAGE =
            Pattern.compile("^(?:(?:麻烦|请)你?)?(?:这件事|这个|这些|这条|这句话)?(?:先|暂时|以后)?(?:别|不要|不用|不许|禁止)"
                    + "(?:给我|帮我)?(?:把(?:它|这个|这件事|这些|这条|这句话))?(?:记住|记录|记下|记到|记进|保存|存下|写入|写进|加到)"
                    + "|^(?:please )?(?:do not|don't|don’t|never) (?:save|remember|record|store|write down|note)\\b");
    private static final Pattern VAGUE_REFERENCE = Pattern.compile(
            "(?:(?:请|麻烦)(?:你)?)?(?:帮我|给我)?(?:把|将)?(?:记住|记下|记一下|记下来|保存|记录|记着|存下|写下)?"
                    + "(?:刚刚|刚才|之前|上面|前面|上一条|刚才说的|刚才那个|刚才那个事)?"
                    + "(?:这|那|上|前|刚才)?(?:个|件|条|段|次)?(?:事|事情|内容|话|教训|经验|方案|计划|想法|偏好|一条|说的|它)?"
                    + "(?:也|都)?(?:给我|帮我)?(?:记住|记下|记一下|记下来|保存|记录|记着|存下|写下|写进笔记)?(?:吧|了|哦)?"
                    + "|(?:please )?(?:remember|save|note|write down) (?:this|that|it|the last one)(?: (?:one|lesson|plan))?");

    /** Never accept model-generated evidence. Old clients may echo it, but the server supplies the stored text. */
    static boolean boundEvidence(ToolContext context, JsonObject args, String legacyField) {
        String original = context.turn().playerEvidence();
        if (!AssistantTools.playerRequest(context)) return false;
        if (!args.has(legacyField)) return true;
        var echo = args.get(legacyField);
        return echo.isJsonPrimitive()
                && echo.getAsJsonPrimitive().isString()
                && original.strip()
                        .replaceFirst("[。.!！]+$", "")
                        .equals(echo.getAsString().strip().replaceFirst("[。.!！]+$", ""));
    }

    static String writeProblem(ToolContext context, JsonObject args) {
        if (!boundEvidence(context, args, "text")) {
            return "The server records the full player message. Omit text and never submit a rewritten quote.";
        }
        String text = context.turn().playerEvidence().toLowerCase(Locale.ROOT).strip();
        if (NO_STORAGE.matcher(text).find()) return "The player declined storage. Nothing was written.";
        if (text.length() < 100
                && VAGUE_REFERENCE.matcher(text.replaceFirst("[。.!！]+$", "")).matches())
            return "Ask which specific fact the player wants saved. Nothing was written.";
        return "";
    }

    public static List<AgentTool> create(ChatGPTIntegration plugin) {
        return List.of(
                AgentTool.async(
                        "remember_game_memory",
                        "Save a game experience, lasting fact/preference, plan or lesson explicitly stated by this player. "
                                + "The server saves the player's entire current message. Do not copy it. Ask for the actual fact if only a pronoun was provided. "
                                + "Use the same topic to update a fact/plan/lesson; resolved closes a plan. Only on request or clear lasting preference.",
                        object(
                                choice(
                                        "kind",
                                        "Independent memory pipeline",
                                        true,
                                        "episode",
                                        "fact",
                                        "plan",
                                        "lesson"),
                                string("topic", "Stable short key for this particular thing, max 64 chars", true),
                                string(
                                        "cues",
                                        "Optional retrieval keywords separated by commas; at most 8, each max 64 chars",
                                        false),
                                choice(
                                        "scope",
                                        "Current world, or global for personal preferences/cross-world plans",
                                        false,
                                        "world",
                                        "global"),
                                choice(
                                        "status",
                                        "Use resolved only when the player explicitly finished/cancelled this plan",
                                        false,
                                        "active",
                                        "resolved")),
                        p -> available(plugin),
                        ToolSupport.activity("memory"),
                        (context, args) -> {
                            String text = context.turn().playerEvidence();
                            String problem = writeProblem(context, args);
                            if (!problem.isEmpty()) return CompletableFuture.completedFuture(ToolResult.error(problem));
                            GameMemory.Kind kind = kind(Schema.text(args, "kind"));
                            if (kind == null
                                    || !List.of("", "active", "resolved").contains(Schema.text(args, "status"))
                                    || !List.of("", "world", "global").contains(Schema.text(args, "scope"))
                                    || (Schema.text(args, "status").equals("resolved")
                                            && kind != GameMemory.Kind.PLAN)) {
                                return CompletableFuture.completedFuture(
                                        ToolResult.error("Invalid memory kind/status; only plans can be resolved."));
                            }
                            List<String> cues = Arrays.stream(
                                            Schema.text(args, "cues").split("[,，]"))
                                    .map(String::strip)
                                    .filter(s -> !s.isEmpty())
                                    .distinct()
                                    .toList();
                            var event = new GameMemory.Event(
                                    UUID.randomUUID(),
                                    kind,
                                    Schema.text(args, "topic"),
                                    text,
                                    cues,
                                    GameMemory.Source.PLAYER,
                                    Schema.text(args, "scope").equals("global")
                                            ? null
                                            : context.player().getWorld().getUID(),
                                    null,
                                    now(plugin),
                                    0,
                                    Schema.text(args, "status").equals("resolved")
                                            ? GameMemory.Status.RESOLVED
                                            : GameMemory.Status.ACTIVE);
                            if (!GameMemory.valid(event)) {
                                return CompletableFuture.completedFuture(
                                        ToolResult.error("Memory topic, text or cues exceed their limits."));
                            }
                            return plugin.memory()
                                    .rememberGame(context.player().getUniqueId(), event)
                                    .handle((id, error) -> error == null
                                            ? ToolResult.committed("Memory persisted. Evidence ID: " + id, "")
                                            : ToolResult.error(
                                                    "Memory could not be saved; do not claim it was remembered."));
                        }),
                AgentTool.readOnlyAsync(
                        "recall_game_memory",
                        "Find the correct past game event/fact/plan/lesson when the player needs it. Also searches existing places, notes and goal. "
                                + "Use specific keywords in the player's language. Returns original evidence, source, time, world and status, plus evidence-linked semantic interpretations and relationships when ready. "
                                + "Historical, expired, resolved or needs_verification results are not proof of current world state. No match means unknown.",
                        object(
                                string(
                                        "query",
                                        "Specific keywords or exact evidence UUID (UUID returns one complete record without relation expansion); max 200 chars",
                                        true),
                                choice("kind", "Optional category", false, "episode", "fact", "plan", "lesson"),
                                bool("all_worlds", "Search other worlds only when the player requests it"),
                                bool(
                                        "include_history",
                                        "Include superseded, expired or resolved evidence for past-event questions")),
                        p -> available(plugin),
                        ToolSupport.activity("memory"),
                        (context, args) -> {
                            String query = Schema.text(args, "query");
                            if (query.isBlank() || query.length() > 200)
                                return CompletableFuture.completedFuture(ToolResult.error(
                                        "Provide a query of 1 to 200 characters or one exact evidence ID."));
                            String category = Schema.text(args, "kind");
                            if (!category.isBlank() && kind(category) == null) {
                                return CompletableFuture.completedFuture(ToolResult.error("Unknown memory category."));
                            }
                            return plugin.memory()
                                    .recallGame(
                                            context.player().getUniqueId(),
                                            context.player().getWorld().getUID(),
                                            query,
                                            kind(category),
                                            Schema.flag(args, "all_worlds"),
                                            Schema.flag(args, "include_history"),
                                            now(plugin))
                                    .handle((recall, error) -> error == null
                                            ? ToolResult.ok(recallResult(plugin, recall))
                                            : ToolResult.error("Game memory unavailable; do not infer a past event."));
                        }),
                AgentTool.async(
                        "distill_memory",
                        "Run a separate semantic model pass over this player's original evidence, producing grounded meanings and relationships "
                                + "between game experiences, plans and lessons. Summaries/links are interpretations with evidence IDs; raw evidence is preserved. "
                                + "Call on memory organization requests or when new experiences need relating. May fail if evidence changed; retry then.",
                        object(),
                        p -> available(plugin) && plugin.memory().settings().distillation(),
                        ToolSupport.activity("memory"),
                        (context, args) -> plugin.memory()
                                .distillGame(context.player().getUniqueId())
                                .handle((state, error) -> error == null
                                        ? ToolResult.committed(
                                                "Memory distillation persisted: "
                                                        + state.events().size() + " evidence records, "
                                                        + state.meanings().size() + " semantic interpretations, "
                                                        + state.relations().size() + " experience relationships.",
                                                "")
                                        : ToolResult.error(
                                                "Memory distillation failed; previous evidence preserved."))),
                AgentTool.async(
                        "forget_game_memory",
                        "Preview deletion using an evidence ID. Without token this does NOT delete: return the affected evidence and exact confirmation phrase to the player. "
                                + "Delete only in a NEW conversation turn whose complete player message equals that phrase, using the issued token and same ID. "
                                + "Token is one-use, bound to player and memory revision, expires in five minutes. For crafting goals use clear_goal.",
                        object(
                                string("id", "Exact evidence UUID from recall_game_memory", true),
                                string("token", "Preview token; omit to preview deletion", false)),
                        p -> available(plugin),
                        null,
                        (context, args) -> {
                            UUID id;
                            try {
                                id = UUID.fromString(Schema.text(args, "id"));
                            } catch (IllegalArgumentException e) {
                                return CompletableFuture.completedFuture(ToolResult.error("Invalid evidence ID."));
                            }
                            if (!AssistantTools.playerRequest(context))
                                return CompletableFuture.completedFuture(
                                        ToolResult.error("Deletion requires a player conversation."));
                            String tokenText = Schema.text(args, "token");
                            if (tokenText.isBlank()) {
                                String prefix = trigger(plugin);
                                return plugin.memory()
                                        .prepareForget(context.player().getUniqueId(), id)
                                        .handle(
                                                (preview, error) -> error == null
                                                        ? ToolResult.ok(
                                                                "Deletion PREVIEW ONLY. Show all affected records and ask the player to type exactly: "
                                                                        + prefix + " " + preview.confirmation() + "\n"
                                                                        + JSON.toJson(preview))
                                                        : ToolResult.error(
                                                                "Cannot preview this deletion; use clear_goal for crafting goals."));
                            }
                            UUID token;
                            try {
                                token = UUID.fromString(tokenText);
                            } catch (IllegalArgumentException e) {
                                return CompletableFuture.completedFuture(
                                        ToolResult.error("Invalid confirmation token."));
                            }
                            return plugin.memory()
                                    .confirmForget(
                                            context.player().getUniqueId(),
                                            id,
                                            token,
                                            context.turn().playerEvidence())
                                    .handle((removed, error) -> error != null
                                            ? ToolResult.error(
                                                    "Deletion not authorized or failed: confirmation missing/expired or memory changed; preview again.")
                                            : removed
                                                    ? ToolResult.committed(
                                                            "Memory and its superseded versions forgotten.", "")
                                                    : ToolResult.error("Memory ID not found."));
                        }));
    }

    private static String recallResult(ChatGPTIntegration plugin, GameMemory.Recall recall) {
        int budget =
                plugin.settings() == null ? 6000 : plugin.settings().agent().maxToolResultChars();
        String complete = JSON.toJson(recall);
        if (complete.length() <= budget) return complete;
        var root = new com.google.gson.JsonObject();
        root.addProperty("outcome", "evidence_requires_id_lookup");
        root.addProperty(
                "notice",
                "References only, no partial quotes. Query an exact evidence UUID for one complete record. If that record exceeds budget, increase max_tool_result_chars.");
        var references = new com.google.gson.JsonArray();
        root.add("references", references);
        int omitted = recall.matches().size();
        root.addProperty("omitted_references", omitted);
        for (var hit : recall.matches()) {
            var ref = new com.google.gson.JsonObject();
            ref.addProperty("evidence_id", hit.evidence().id().toString());
            ref.addProperty("topic", hit.evidence().topic());
            ref.addProperty("status", hit.status());
            references.add(ref);
            root.addProperty("omitted_references", --omitted);
            if (JSON.toJson(root).length() > budget) {
                references.remove(references.size() - 1);
                root.addProperty("omitted_references", ++omitted);
                break;
            }
        }
        return JSON.toJson(root);
    }

    static CompletableFuture<ToolResult> forgetLegacy(
            ChatGPTIntegration plugin, ToolContext context, JsonObject args, boolean place) {
        if (!AssistantTools.playerRequest(context))
            return CompletableFuture.completedFuture(ToolResult.error("Deletion requires a player conversation."));
        UUID token = null;
        String value = Schema.text(args, "token");
        if (!value.isBlank()) {
            try {
                token = UUID.fromString(value);
            } catch (IllegalArgumentException e) {
                return CompletableFuture.completedFuture(ToolResult.error("Invalid confirmation token."));
            }
        }
        String prefix = trigger(plugin);
        boolean preview = token == null;
        return plugin.memory()
                .forgetLegacy(
                        context.player().getUniqueId(),
                        context.player().getWorld().getUID(),
                        Schema.text(args, place ? "name" : "contains"),
                        place,
                        token,
                        context.turn().playerEvidence())
                .handle((result, error) -> {
                    if (error != null)
                        return ToolResult.error(
                                "Deletion not authorized or failed; preview again and obtain the exact player confirmation.");
                    if (preview)
                        return ToolResult.ok(result + "\nShow the exact chat reply with prefix '" + prefix
                                + " ' before the confirmation.");
                    return ToolResult.committed(result, "");
                });
    }

    static String trigger(ChatGPTIntegration plugin) {
        return plugin.settings() == null ? "panda" : plugin.settings().trigger();
    }

    private static boolean available(ChatGPTIntegration plugin) {
        return plugin.memory() != null && plugin.memory().settings().enabled();
    }

    private static long now(ChatGPTIntegration plugin) {
        return plugin.features() == null
                ? System.currentTimeMillis()
                : plugin.features().clock().millis();
    }

    private static GameMemory.Kind kind(String value) {
        try {
            return GameMemory.Kind.valueOf(value.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private MemoryTools() {}
}
