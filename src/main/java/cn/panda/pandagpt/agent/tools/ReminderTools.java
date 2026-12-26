package cn.panda.pandagpt.agent.tools;

import static cn.panda.pandagpt.agent.Schema.choice;
import static cn.panda.pandagpt.agent.Schema.integer;
import static cn.panda.pandagpt.agent.Schema.object;
import static cn.panda.pandagpt.agent.Schema.string;

import cn.panda.pandagpt.ChatGPTIntegration;
import cn.panda.pandagpt.agent.AgentTool;
import cn.panda.pandagpt.agent.Schema;
import cn.panda.pandagpt.agent.ToolResult;
import cn.panda.pandagpt.features.Reminders;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** “reminders” 技能的工具：按时间或游戏事件提醒玩家。 */
public final class ReminderTools {
    private static final Pattern ADDITIONAL = Pattern.compile(
            "(?:再|另|额外)(?:帮我|给我)?(?:设(?:置)?|建|加|添|来|创建)(?:一|多一)?(?:个|条|次)"
                    + "|第二(?:个|条)|\\b(?:another|second|additional|extra)\\s+(?:one|reminder)\\b",
            Pattern.CASE_INSENSITIVE);

    public static List<AgentTool> create(ChatGPTIntegration plugin) {
        return List.of(
                AgentTool.of(
                        "set_reminder",
                        "Remind the player later: after N real minutes, or at the next sunset, nightfall or sunrise in "
                                + "game. Use the player's language. Combine reminders with the same trigger in a request. "
                                + "Ask if timing is unspecified. A retry keeps the original deadline.",
                        object(
                                string("text", "What to remind, short, in the player's language", true),
                                choice("when", "Trigger", true, "minutes", "sunset", "night", "sunrise"),
                                integer("minutes", "Required only for when=minutes (1 to 1440)", false)),
                        p -> plugin.features() != null
                                && plugin.settings().features().maxReminders() > 0,
                        null,
                        (context, args) -> {
                            String text = Schema.text(args, "text");
                            if (!AssistantTools.playerRequest(context)) {
                                return ToolResult.error("A player request is required.");
                            }
                            if (text.isEmpty()
                                    || text.length() > 120
                                    || text.chars().anyMatch(Character::isISOControl)) {
                                return ToolResult.error("Reminder text must be 1 to 120 characters.");
                            }
                            // Legacy clients may omit when if they specify the number of minutes.
                            var trigger = !args.has("when") && args.has("minutes")
                                    ? Reminders.Trigger.TIME
                                    : Reminders.Trigger.parse(Schema.text(args, "when"));
                            if (trigger == null || (trigger != Reminders.Trigger.TIME && args.has("minutes"))) {
                                return ToolResult.error(
                                        "Specify minutes with a duration, or sunset, night or sunrise without minutes.");
                            }
                            int minutes = Schema.number(args, "minutes", 0);
                            if (trigger == Reminders.Trigger.TIME && (minutes < 1 || minutes > 1440)) {
                                return ToolResult.error("minutes must be between 1 and 1440.");
                            }
                            var features = plugin.features();
                            long now = features.clock().millis();
                            String request = context.turn().playerEvidence();
                            var scheduled = features.reminders()
                                    .schedule(
                                            context.player().getUniqueId(),
                                            text,
                                            trigger,
                                            now + minutes * 60_000L,
                                            now,
                                            features.settings().maxReminders(),
                                            request,
                                            ADDITIONAL.matcher(request).find());
                            if (scheduled == null) {
                                return ToolResult.error("The player already has the maximum number of reminders.");
                            }
                            var reminder = scheduled.reminder();
                            long seconds = Math.max(0, (reminder.due() - now + 999) / 1000);
                            String timing = trigger != Reminders.Trigger.TIME
                                    ? "at " + trigger
                                    : scheduled.created() ? "in " + minutes + " minutes" : "in " + seconds + " seconds";
                            String reference = "#" + reminder.id() + " "
                                    + (trigger == Reminders.Trigger.TIME
                                            ? scheduled.created() ? minutes + " min" : seconds + " s"
                                            : trigger.name())
                                    + " · " + reminder.text();
                            return ToolResult.committed(
                                    "Reminder #" + reminder.id()
                                            + (scheduled.created()
                                                    ? " set ("
                                                    : " already scheduled, original deadline kept (")
                                            + timing + "): " + reminder.text() + ". Kept until server restart.",
                                    reference);
                        }),
                AgentTool.readOnlyOf(
                        "list_reminders",
                        "The player's pending reminders.",
                        object(),
                        p -> plugin.features() != null,
                        null,
                        (context, args) -> {
                            var list = plugin.features()
                                    .reminders()
                                    .list(context.player().getUniqueId());
                            long now = plugin.features().clock().millis();
                            return ToolResult.ok(
                                    list.isEmpty()
                                            ? "No pending reminders."
                                            : list.stream()
                                                    .map(r -> "#" + r.id() + " " + r.text() + " ("
                                                            + (r.trigger() == Reminders.Trigger.TIME
                                                                    ? "in " + Math.max(0, (r.due() - now) / 60_000)
                                                                            + " min"
                                                                    : "at " + r.trigger())
                                                            + ")")
                                                    .collect(Collectors.joining("\n")));
                        }),
                AgentTool.of(
                        "cancel_reminder",
                        "Cancel a pending reminder by its number.",
                        object(integer("id", "Reminder number from list_reminders", true)),
                        p -> plugin.features() != null,
                        null,
                        (context, args) -> {
                            int id = Schema.number(args, "id", -1);
                            if (!AssistantTools.playerRequest(context))
                                return ToolResult.error("A player request is required.");
                            return plugin.features()
                                            .reminders()
                                            .cancel(context.player().getUniqueId(), id)
                                    ? ToolResult.committed("Reminder #" + id + " cancelled.", "#" + id)
                                    : ToolResult.error("No such reminder. Use list_reminders to check the number.");
                        }));
    }

    private ReminderTools() {}
}
