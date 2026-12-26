package cn.panda.pandagpt.service;

import static net.kyori.adventure.text.format.NamedTextColor.*;

import cn.panda.pandagpt.i18n.Lang;
import cn.panda.pandagpt.i18n.Localized;
import cn.panda.pandagpt.i18n.Msg;
import cn.panda.pandagpt.perception.EntityObservation;
import cn.panda.pandagpt.vision.RaySample;
import cn.panda.pandagpt.vision.VisionController;
import cn.panda.pandagpt.vision.VisionController.Scan;
import java.util.*;
import java.util.concurrent.CompletionException;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;

/** All buttons are suggestions. A scan is local, private and can be used without credentials. */
final class VisionMenu {
    private VisionMenu() {}

    static void show(Player p, String trigger, Set<String> allowed, boolean image) {
        p.sendMessage(Component.text(
                Lang.text(p, "sweep.menu") + " · " + Lang.text(p, image ? "menu.image" : "sweep.text"), GOLD));
        p.sendMessage(ChatMenu.option(Lang.text(p, "sweep.scan"), trigger + " scan", false));
        var examples = new ArrayList<String>();
        if (allowed.contains("inspect_target")) examples.add("menu.inspect_target");
        examples.add("sweep.zoom");
        if (image) examples.add("sweep.clean");
        if (allowed.contains("measure_scene")) examples.add("sweep.measure");
        if (allowed.contains("compare_scene")) examples.add("sweep.compare");
        for (var key : examples) {
            String example = Lang.text(p, key);
            p.sendMessage(ChatMenu.option(example, trigger + " " + example, false));
        }
    }

    static void scan(Player p, VisionController vision) {
        var future = vision.scan(p);
        if (!future.isDone()) p.sendActionBar(Lang.component(p, Lang.Prefix.NONE, AQUA, Msg.of("sweep.wait")));
        // VisionController completes on the server thread and rechecks position and permissions first.
        future.whenComplete((scan, failure) -> {
            if (!p.isOnline() || !p.hasPermission("pandagpt.use") || !p.hasPermission("pandagpt.vision")) return;
            if (failure != null) {
                Throwable cause = failure instanceof CompletionException ? failure.getCause() : failure;
                Lang.send(
                        p,
                        Lang.Prefix.VISION,
                        YELLOW,
                        cause instanceof Localized l ? l.localized() : Msg.of("vision.sampling_failed"));
                return;
            }
            p.sendMessage(display(p, scan));
        });
    }

    static Component display(Player p, Scan scan) {
        var out = Component.text().append(Component.text(Lang.text(p, "sweep.legend"), GOLD));
        String unknown = Lang.text(p, "sweep.unknown"), miss = Lang.text(p, "sweep.miss");
        for (int i = 0; i < scan.points().size(); i++) {
            if (i % Scan.COLUMNS == 0) out.append(Component.newline());
            RaySample ray = scan.points().get(i);
            Component tooltip;
            NamedTextColor color;
            switch (ray.kind()) {
                case HIT -> {
                    color = ray.distance() <= 4 ? GOLD : ray.distance() <= 12 ? AQUA : LIGHT_PURPLE;
                    tooltip = translated("block", ray.material())
                            .append(Component.text(
                                    " · " + distance(ray.distance()) + "\nXYZ  " + ray.blockX() + "  " + ray.blockY()
                                            + "  " + ray.blockZ(),
                                    WHITE));
                }
                case NO_HIT_WITHIN_RANGE -> {
                    color = BLUE;
                    tooltip = Component.text(miss);
                }
                case UNSENT_OR_UNLOADED -> {
                    color = DARK_GRAY;
                    tooltip = Component.text(unknown);
                }
                default -> throw new IllegalStateException();
            }
            out.append(Component.text("■", color).hoverEvent(tooltip));
        }
        var observation = scan.observation();
        if (observation != null) {
            observation.spatial().routes().stream()
                    .filter(r -> r.lateral() == 0)
                    .sorted(Comparator.comparingInt(r -> r.ahead()))
                    .filter(r -> !r.result().equals("PASSABLE_LOCAL"))
                    .findFirst()
                    .ifPresent(route -> {
                        String key = switch (route.result()) {
                            case "HAZARD" -> "danger";
                            case "DROP", "NO_FLOOR_IN_SURVEY" -> "drop";
                            case "BLOCKED" -> "blocked";
                            case "WATER_REQUIRES_SWIMMING" -> "water";
                            default -> "unknown";
                        };
                        out.append(Component.newline())
                                .append(Component.text(
                                        Lang.text(p, "sweep.ahead", route.ahead(), Lang.text(p, "sweep." + key)),
                                        YELLOW));
                    });
            var eye = observation.camera().origin();
            observation.entities().stream()
                    .filter(e -> "VISIBLE_SAMPLES".equals(e.visibility()))
                    .sorted(Comparator.comparing(EntityObservation::targetingPlayer)
                            .reversed()
                            .thenComparingDouble(e -> e.center().distance(eye)))
                    .limit(3)
                    .forEach(e -> {
                        var color = e.targetingPlayer() ? RED : YELLOW;
                        int third = (e.left() + e.right() + 1)
                                * 3
                                / (2 * observation.camera().width());
                        out.append(Component.newline())
                                .append(Component.text(
                                        (e.targetingPlayer() ? "! " : "")
                                                + switch (third) {
                                                    case 0 -> "← ";
                                                    case 1 -> "↑ ";
                                                    default -> "→ ";
                                                },
                                        color))
                                .append(translated("entity", e.type()).color(color))
                                .append(Component.text(
                                        " · " + distance(e.center().distance(eye)), WHITE));
                    });
        }
        return out.build();
    }

    private static String distance(double d) {
        return "≈" + Math.round(d * 10) / 10.0 + " m";
    }

    private static Component translated(String kind, String name) {
        return Component.translatable(kind + ".minecraft." + name.toLowerCase(Locale.ROOT))
                .fallback(name);
    }
}
