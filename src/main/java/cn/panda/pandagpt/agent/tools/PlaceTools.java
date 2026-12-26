package cn.panda.pandagpt.agent.tools;

import static cn.panda.pandagpt.agent.Schema.bool;
import static cn.panda.pandagpt.agent.Schema.choice;
import static cn.panda.pandagpt.agent.Schema.integer;
import static cn.panda.pandagpt.agent.Schema.object;
import static cn.panda.pandagpt.agent.Schema.string;

import cn.panda.pandagpt.ChatGPTIntegration;
import cn.panda.pandagpt.agent.AgentTool;
import cn.panda.pandagpt.agent.Schema;
import cn.panda.pandagpt.agent.ToolResult;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/** “places” 技能的工具：记住、忘记、列出与定位地点。 */
public final class PlaceTools {
    // A model may try here after a failed lookup. Require an explicit location in the original request.
    private static final java.util.regex.Pattern STANDING = java.util.regex.Pattern.compile(
            "(?iu)这里|這裡|這裏|这儿|我这儿|我这边|我這兒|我這邊|我脚底|我腳底|当前地址|這兒|此处|此處|这个位置|这个地方|我的位置|我现在的位置|当前坐标|当前地点|脚下|腳下|我站的|当前位置|现在这儿|这就是我?家|这就是我?基地|这个坐标|我的坐标|我所在的地方|这块地|此地|我站这|我所在位置|我当前的位置|"
                    + "\\b(?:here|this (?:spot|place|location|position)|where i(?:'m| am) standing|my (?:current )?(?:location|position|coordinates)|at my feet)\\b"
                    + "|ここ|現在地|여기|이곳|aquí|aqui|ici|hier|qui|здесь|burada|di sini|هنا|यहाँ");
    private static final java.util.regex.Pattern OBJECT = java.util.regex.Pattern.compile(
            "(?iu)准星|準星|指着|指著|对着|盯着|看着|左边|右边|左邊|右邊|前面那个|眼前|crosshair|looking at|pointing at|on (?:my |the )?(?:left|right)");

    public static List<AgentTool> create(ChatGPTIntegration plugin) {
        return List.of(
                AgentTool.async(
                        "remember_place",
                        "Remember an explicitly requested location. Use here only for the player's feet. "
                                + "For a visible object use looking_at with the capture_id and region_id returned by "
                                + "inspect_target (crosshair) or look (scene). Never substitute here for a missing object. "
                                + "is_home marks the player's home and replaces any previous home.",
                        object(
                                string("name", "Short place name in the player's language", true),
                                choice("target", "What to record", true, "here", "looking_at"),
                                string("capture_id", "For looking_at: capture UUID from the observation", false),
                                integer("region_id", "For looking_at: #n in that capture", false),
                                bool("is_home", "True when the player says this is their home or base")),
                        p -> ToolSupport.perception(plugin),
                        ToolSupport.activity("memory"),
                        (context, args) -> {
                            if (!AssistantTools.playerRequest(context))
                                return CompletableFuture.completedFuture(
                                        ToolResult.error("A player request is required."));
                            String name = Schema.text(args, "name");
                            String target = Schema.text(args, "target");
                            boolean lookingAt = target.equals("looking_at");
                            String request = context.turn().playerEvidence();
                            if (target.equals("here")
                                    && (!STANDING.matcher(request).find()
                                            || OBJECT.matcher(request).find()))
                                return CompletableFuture.completedFuture(
                                        ToolResult.error(
                                                "An explicit request for the standing location is required. Verify any referenced object or ask the player to specify their current position."));
                            if (lookingAt && !ToolSupport.vision(plugin, context.player()))
                                return CompletableFuture.completedFuture(
                                        ToolResult.error(
                                                "No visual access. Nothing saved. Ask whether to save the player's feet instead."));
                            String capture = Schema.text(args, "capture_id");
                            int region = Schema.number(args, "region_id", 0);
                            if (lookingAt
                                    ? capture.isEmpty() || region < 1
                                    : !target.equals("here") || !capture.isEmpty() || region != 0)
                                return CompletableFuture.completedFuture(
                                        ToolResult.error(
                                                "Nothing saved. Specify here for the feet, or looking_at with a verified capture_id and region_id."));
                            return plugin.perception()
                                    .rememberPlace(
                                            context.player(),
                                            name,
                                            lookingAt,
                                            Schema.flag(args, "is_home"),
                                            capture,
                                            region)
                                    .thenApply(message -> switch (message.key()) {
                                        case "vision.view_changed", "vision.region_changed" ->
                                            ToolResult.error(
                                                    "Nothing saved. The selected region or view is unavailable or changed. "
                                                            + "Verify the intended object again before retrying. Do not switch to here.");
                                        default -> ToolSupport.result(message, name);
                                    });
                        }),
                AgentTool.async(
                        "forget_place",
                        "Preview forgetting a place by exact name. Show affected evidence and confirmation phrase. "
                                + "Use token only when the current player's complete message equals that phrase; preview alone never deletes.",
                        object(
                                string("name", "Exact name from list_places", true),
                                string("token", "One-use preview token; omit to preview", false)),
                        p -> ToolSupport.perception(plugin),
                        null,
                        (context, args) -> MemoryTools.forgetLegacy(plugin, context, args, true)),
                AgentTool.readOnlyOf(
                        "list_places",
                        "List the player's remembered places in the current world with distances and whether they "
                                + "changed since being recorded.",
                        object(),
                        p -> ToolSupport.perception(plugin),
                        ToolSupport.activity("memory"),
                        (context, args) -> ToolResult.ok(plugin.perception().listPlaces(context.player()))),
                AgentTool.readOnlyOf(
                        "locate_place",
                        "Direction and distance from the player to a remembered place, including which way to turn. "
                                + "Use name 'home' for the player's home.",
                        object(string("name", "Place name, or 'home'", true)),
                        p -> ToolSupport.perception(plugin),
                        ToolSupport.activity("locate"),
                        (context, args) -> ToolResult.ok(
                                plugin.perception().locatePlace(context.player(), Schema.text(args, "name")))));
    }

    private PlaceTools() {}
}
