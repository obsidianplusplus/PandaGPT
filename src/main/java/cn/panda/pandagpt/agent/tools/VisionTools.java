package cn.panda.pandagpt.agent.tools;

import static cn.panda.pandagpt.agent.Schema.bool;
import static cn.panda.pandagpt.agent.Schema.integer;
import static cn.panda.pandagpt.agent.Schema.object;
import static cn.panda.pandagpt.agent.Schema.string;

import cn.panda.pandagpt.ChatGPTIntegration;
import cn.panda.pandagpt.agent.AgentTool;
import cn.panda.pandagpt.agent.Schema;
import cn.panda.pandagpt.agent.ToolResult;
import java.util.List;

/** “vision” 技能的工具：重建视角、核对并标记对象、回忆周围环境。 */
public final class VisionTools {
    public static List<AgentTool> create(ChatGPTIntegration plugin) {
        return List.of(
                AgentTool.async(
                        "inspect_target",
                        "Quickly identify the single block under the player's crosshair (this block / what am I pointing at?). "
                                + "Returns block, position and capture ID without an image. Use look for left/right, entities or a wider scene.",
                        object(),
                        p -> ToolSupport.vision(plugin, p),
                        null,
                        (context, args) -> plugin.vision()
                                .inspectTarget(context.player())
                                .thenApply(capture -> ToolResult.ok(capture.summary()))),
                AgentTool.async(
                        "look",
                        "Reconstruct what the player is looking at right now: a server-side raycast image with real "
                                + "textures, numbered surface regions, local collision checks and visible entities. Takes "
                                + "a few seconds; the player must hold still. Use for scenes, relative references or entities. "
                                + "For just the crosshair block prefer inspect_target.",
                        object(bool("show_hits", "Show sampled ray hits to the player as private particles")),
                        p -> ToolSupport.vision(plugin, p),
                        ToolSupport.activity("look"),
                        (context, args) -> plugin.vision()
                                .look(
                                        context.player(),
                                        Schema.flag(args, "show_hits")
                                                && context.player().hasPermission("pandagpt.vision.debug"))
                                .thenApply(capture -> new ToolResult(
                                        (capture.observation() == null
                                                        ? ""
                                                        : "Server raycast, approximate view. Blue = no hit, grey = unknown.\n"
                                                                + capture.observation()
                                                                        .context() + "\n")
                                                + capture.summary()
                                                + "\nRegion IDs (#n) are valid only for this capture; pass one to "
                                                + "focus_object to verify and highlight it."
                                                + (capture.saved() ? " Images were saved for administrators." : ""),
                                        capture.image()))),
                AgentTool.of(
                        "focus_object",
                        "Verify a numbered region from look or inspect_target against the live world. "
                                + "Request a private particle outline if the player has debug permission.",
                        object(
                                string("capture_id", "Capture UUID from look or inspect_target", true),
                                integer("id", "Region number in that capture", true)),
                        p -> ToolSupport.vision(plugin, p) && ToolSupport.perception(plugin),
                        null,
                        (context, args) -> {
                            String result = plugin.perception()
                                    .focus(
                                            context.player(),
                                            Schema.text(args, "capture_id"),
                                            Schema.number(args, "id", -1));
                            return result.startsWith("ERROR: ")
                                    ? ToolResult.error(result.substring(7))
                                    : ToolResult.ok(result);
                        }),
                AgentTool.readOnlyOf(
                        "recall_surroundings",
                        "The latest quiet background observation around the player (may be up to a minute old) and "
                                + "recent block or entity changes. Cheaper than look; no image.",
                        object(),
                        p -> ToolSupport.perception(plugin) && ToolSupport.vision(plugin, p),
                        null,
                        (context, args) -> ToolResult.ok(plugin.perception().recall(context.player()))));
    }

    private VisionTools() {}
}
