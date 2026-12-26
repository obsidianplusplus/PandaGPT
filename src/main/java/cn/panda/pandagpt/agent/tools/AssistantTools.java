package cn.panda.pandagpt.agent.tools;

import static cn.panda.pandagpt.agent.Schema.choice;
import static cn.panda.pandagpt.agent.Schema.object;

import cn.panda.pandagpt.ChatGPTIntegration;
import cn.panda.pandagpt.actions.ActionController;
import cn.panda.pandagpt.agent.AgentTool;
import cn.panda.pandagpt.agent.AgentTurn;
import cn.panda.pandagpt.agent.Schema;
import cn.panda.pandagpt.agent.ToolContext;
import cn.panda.pandagpt.agent.ToolResult;
import cn.panda.pandagpt.util.PlayerContext;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/** “panda” 核心技能的工具：玩家状态、助手模式、对话管理与待确认动作。 */
public final class AssistantTools {
    private static final String CLEAR = "(?:清空|清除|删除|删掉|忘掉|忘记|重置)(?:一下)?";
    private static final String HISTORY =
            "(?:我(?:们)?的?)?(?:(?:刚才|之前|当前|这段|这次|本次|所有|全部)的?)?" + "(?:聊天|对话|会话)(?:内容|记录|历史|历史记录)?";
    private static final Pattern CLEAR_HISTORY = Pattern.compile("(?:(?:麻烦|请)(?:你)?)?(?:(?:帮|给|替)我)?"
            + "(?:" + CLEAR + HISTORY + "|(?:把|将)" + HISTORY + "(?:全部|都)?" + CLEAR + ")(?:吧|一下)?"
            + "|(?:please )?(?:clear|delete|forget|reset|erase) (?:(?:the|our|my|this|current) )?"
            + "(?:chat|conversation)(?: history)?(?: please)?");

    static boolean playerRequest(ToolContext context) {
        var turn = context.turn();
        return turn.kind() == AgentTurn.Kind.CONVERSATION
                && turn.playerEvidence() != null
                && !turn.playerEvidence().isBlank()
                && context.player().getUniqueId().equals(turn.player());
    }

    static boolean explicitForget(String message) {
        if (message == null || message.length() > 120) return false;
        String text = message.toLowerCase(Locale.ROOT)
                .strip()
                .replaceFirst("[。.!！]+$", "")
                .strip();
        return CLEAR_HISTORY.matcher(text).matches();
    }

    public static List<AgentTool> create(ChatGPTIntegration plugin) {
        return List.of(
                AgentTool.readOnlyOf(
                        "get_player_status",
                        "Full status of the player: inventory summary, armor, offhand, potion effects, level.",
                        object(),
                        p -> true,
                        ToolSupport.activity("status"),
                        (context, args) -> ToolResult.ok(PlayerContext.status(context.player()))),
                AgentTool.of(
                        "set_assistance",
                        "Switch proactive assistance: quiet when the player does not want to be disturbed, assist when "
                                + "they want tips again. Only on a clear request.",
                        object(choice("mode", "Assistance mode", true, "assist", "quiet")),
                        p -> ToolSupport.perception(plugin),
                        null,
                        (context, args) -> {
                            if (!playerRequest(context)) return ToolResult.error("A player request is required.");
                            String mode = Schema.text(args, "mode");
                            if (!mode.equals("quiet") && !mode.equals("assist"))
                                return ToolResult.error("Use quiet or assist.");
                            return ToolSupport.result(
                                    plugin.perception().setAssistance(context.player(), mode.equals("quiet")));
                        }),
                AgentTool.of(
                        "forget_conversation",
                        "Forget the conversation history when the player asks you to. Places and goals are kept.",
                        object(),
                        p -> true,
                        null,
                        (context, args) -> {
                            if (!playerRequest(context)
                                    || !explicitForget(context.turn().playerEvidence()))
                                return ToolResult.error(
                                        "Ask for an explicit request to clear this conversation. Do not infer deletion from a question or an ambiguous request.");
                            context.turn().requestForget();
                            return ToolResult.ok("Conversation history will be cleared after this reply.");
                        }),
                AgentTool.of(
                        "respond_to_pending_action",
                        "The player has commands awaiting confirmation (see the system prompt). Call ONLY when the "
                                + "player's latest message clearly agrees (confirm) or declines (cancel). Never confirm "
                                + "on your own initiative or when the reply is ambiguous; ask instead.",
                        object(choice("decision", "The player's decision", true, "confirm", "cancel")),
                        p -> plugin.service() != null
                                && plugin.service().actions().hasPending(p.getUniqueId()),
                        null,
                        (context, args) -> {
                            String decision = Schema.text(args, "decision");
                            var actions = plugin.service().actions();
                            if (!playerRequest(context)
                                    || !ActionController.matchesDecision(
                                            context.turn().playerEvidence(), decision)) {
                                return ToolResult.error(
                                        "No unambiguous player decision. Keep the proposal pending and use its buttons.");
                            }
                            String code = context.turn().pendingCode();
                            if (code == null
                                    || !code.equals(
                                            actions.pendingCode(context.player().getUniqueId()))) {
                                return ToolResult.error(
                                        "The original proposal expired or changed. Nothing was dispatched.");
                            }
                            if (!context.turn().claimPendingAnswer()) {
                                return ToolResult.error("The pending action was already handled in this reply.");
                            }
                            if ("confirm".equals(decision)) {
                                var result = actions.confirm(context.player(), code);
                                String count = result.accepted() + "/"
                                        + result.results().size();
                                String detail = "Dispatch " + result.status() + " (" + count
                                        + " accepted), in proposal order: " + result.results()
                                        + ". Acceptance does not prove the game action succeeded. Do not retry automatically.";
                                return switch (result.status()) {
                                    case ACCEPTED -> ToolResult.committed(detail, count);
                                    case PARTIAL -> ToolResult.partial(detail, count);
                                    default -> ToolResult.error(detail);
                                };
                            }
                            actions.cancel(context.player().getUniqueId());
                            return ToolResult.committed("Pending commands cancelled. None dispatched.", "");
                        }),
                AgentTool.of(
                        "stay_silent",
                        "Proactive turns only: decide that nothing is worth saying right now. Prefer silence over "
                                + "filler.",
                        object(),
                        p -> true,
                        null,
                        (context, args) -> {
                            if (context.turn().kind() != AgentTurn.Kind.PROACTIVE) {
                                return ToolResult.error("Only available for proactive turns.");
                            }
                            context.turn().stayQuiet();
                            return ToolResult.ok("Staying silent.");
                        }));
    }

    private AssistantTools() {}
}
