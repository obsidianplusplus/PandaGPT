package cn.panda.pandagpt.agent.tools;

import static cn.panda.pandagpt.agent.Schema.bool;
import static cn.panda.pandagpt.agent.Schema.integer;
import static cn.panda.pandagpt.agent.Schema.object;
import static cn.panda.pandagpt.agent.Schema.string;

import cn.panda.pandagpt.ChatGPTIntegration;
import cn.panda.pandagpt.agent.AgentTool;
import cn.panda.pandagpt.agent.Schema;
import cn.panda.pandagpt.agent.ToolResult;
import cn.panda.pandagpt.vision.SceneRenderer;
import cn.panda.pandagpt.vision.VisionRequest;
import java.util.List;
import java.util.Locale;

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
                                .thenApply(capture -> {
                                    var observation = capture.observation();
                                    if (observation == null
                                            || observation.surfaces() == null
                                            || observation.surfaces().objects().isEmpty())
                                        return ToolResult.ok(capture.summary());
                                    var front = observation.surfaces().objects().getFirst();
                                    return new ToolResult(
                                            capture.summary(),
                                            null,
                                            ToolResult.State.READ,
                                            front.distance() <= 8 ? front.material() : "");
                                })),
                AgentTool.async(
                        "look",
                        "Look through the player's eyes using server rays. For a whole scene, relative positions, visible threats, building critique or changes. "
                                + "Hold still. For one pointed block use inspect_target. Reuse an existing capture for follow-ups.",
                        object(
                                Schema.choice(
                                        "lens",
                                        "quick: fast, max 48 blocks. normal: full scene. zoom: resample narrow FOV around crosshair, no extra range.",
                                        false,
                                        "quick",
                                        "normal",
                                        "zoom"),
                                Schema.choice(
                                        "view",
                                        "annotated: IDs. clean: block textures without tags. spatial: color-coded distance. text: geometry only, no image.",
                                        false,
                                        "annotated",
                                        "clean",
                                        "spatial",
                                        "text"),
                                bool("show_hits", "Show sampled hits as private particles if explicitly requested")),
                        p -> ToolSupport.vision(plugin, p),
                        ToolSupport.activity("look"),
                        (context, args) -> {
                            String view = Schema.text(args, "view");
                            boolean image = context.visionInput() && !view.equals("text");
                            String lens = Schema.text(args, "lens");
                            var request = new VisionRequest(
                                    lens.isEmpty()
                                            ? (image ? VisionRequest.Lens.NORMAL : VisionRequest.Lens.QUICK)
                                            : VisionRequest.Lens.valueOf(lens.toUpperCase(Locale.ROOT)),
                                    !image || view.isEmpty()
                                            ? SceneRenderer.View.ANNOTATED
                                            : SceneRenderer.View.valueOf(view.toUpperCase(Locale.ROOT)),
                                    image);
                            var pending = plugin.vision()
                                    .look(
                                            context.player(),
                                            Schema.flag(args, "show_hits")
                                                    && context.player().hasPermission("pandagpt.vision.debug"),
                                            request);
                            var result = pending.thenApply(c -> new ToolResult(
                                    c.summary() + (c.saved() ? "\nImages saved for administrators." : ""), c.image()));
                            result.whenComplete((r, failure) -> {
                                if (result.isCancelled()) pending.cancel(false);
                            });
                            return result;
                        }),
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
