package cn.panda.pandagpt.agent.tools;

import static cn.panda.pandagpt.agent.Schema.*;

import cn.panda.pandagpt.ChatGPTIntegration;
import cn.panda.pandagpt.agent.AgentTool;
import cn.panda.pandagpt.agent.ToolResult;
import cn.panda.pandagpt.perception.SceneView;
import com.google.gson.JsonObject;
import java.util.List;
import java.util.function.BiFunction;
import org.bukkit.entity.Player;

/** Cheap reads of the latest explicit look, including for text-only models. Never initiate another capture. */
public final class SceneTools {
    private SceneTools() {}

    public static List<AgentTool> create(ChatGPTIntegration plugin) {
        var capture = string("capture_id", "Latest look UUID. Omit for the most recent valid look.", false);
        return List.of(
                query(
                        plugin,
                        "search_scene",
                        "Find visible regions and entity boxes in the latest look, sorted by distance. No new scan. Use # IDs with focus_object and E or # IDs with measure_scene.",
                        object(
                                capture,
                                choice("side", "Horizontal third by centroid", false, "any", "left", "center", "right"),
                                choice("height", "Vertical third by centroid", false, "any", "top", "middle", "bottom"),
                                choice("kind", "Region or entity", false, "any", "block", "entity"),
                                string(
                                        "match",
                                        "Material/entity type substring (e.g. chest, zombie) or exact #n/En ID",
                                        false),
                                integer(
                                        "max_distance",
                                        "1-128 blocks from eye, nearest surface or entity center",
                                        false)),
                        (view, args) -> view.search(
                                text(args, "side"),
                                text(args, "height"),
                                text(args, "kind"),
                                text(args, "match"),
                                number(args, "max_distance", 128))),
                query(
                        plugin,
                        "inspect_pixel",
                        "Read the original block ray and nearest visible entity box at a screen point from look. No new scan. Use x,y directly from look or search_scene (0-1000).",
                        object(
                                capture,
                                integer("x", "0 left to 1000 right; 500 center", true),
                                integer("y", "0 top to 1000 bottom; 500 center", true)),
                        (view, args) -> view.pixel(number(args, "x", -1), number(args, "y", -1))),
                query(
                        plugin,
                        "measure_scene",
                        "Measure in blocks between two visible anchors in one look: # first sampled block center or E box center. Also reports screen relation.",
                        object(
                                string("capture_id", "Capture UUID for both IDs, from look or search_scene", true),
                                string("from", "Start ID, e.g. #1", true),
                                string("to", "End ID, e.g. #3 or E2", true)),
                        (view, args) -> view.measure(text(args, "from"), text(args, "to"))),
                query(
                        plugin,
                        "compare_scene",
                        "What changed between the latest two player-requested looks? Compare shared block coordinates and entities visible in both. No background samples or new scan.",
                        object(capture, string("previous_id", "Optional UUID to verify the earlier look", false)),
                        (view, args) -> view.compare(text(args, "previous_id"))));
    }

    private static boolean allowed(ChatGPTIntegration plugin, Player player) {
        return player.isOnline()
                && player.hasPermission("pandagpt.use")
                && ToolSupport.vision(plugin, player)
                && ToolSupport.perception(plugin);
    }

    private static AgentTool query(
            ChatGPTIntegration plugin,
            String name,
            String description,
            JsonObject schema,
            BiFunction<SceneView, JsonObject, String> read) {
        return AgentTool.readOnlyOf(name, description, schema, p -> allowed(plugin, p), null, (context, args) -> {
            Player player = context.player();
            if (!allowed(plugin, player)) return ToolResult.error("Scene queries unavailable.");
            for (var field : args.entrySet()) {
                if (!field.getValue().isJsonPrimitive()) return ToolResult.error("Expected simple scene arguments.");
            }
            String id = text(args, "capture_id");
            if (id.isEmpty() && (args.has("capture_id") || name.equals("measure_scene")))
                return ToolResult.error("Supply a capture UUID from look or search_scene.");
            SceneView view = plugin.perception().sceneView(player, id);
            if (view == null)
                return ToolResult.error(
                        "No matching recent look at this view. Use look first; do not guess from older IDs.");
            try {
                return ToolResult.ok(view.header() + read.apply(view, args));
            } catch (IllegalArgumentException invalid) {
                return ToolResult.error(invalid.getMessage());
            }
        });
    }
}
