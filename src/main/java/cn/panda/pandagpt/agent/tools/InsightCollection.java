package cn.panda.pandagpt.agent.tools;

import static cn.panda.pandagpt.agent.tools.InsightData.*;
import static cn.panda.pandagpt.agent.tools.InsightTools.*;
import static cn.panda.pandagpt.agent.tools.PlayerWorkbenchTools.*;

import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import java.util.*;
import org.bukkit.*;
import org.bukkit.inventory.ItemStack;

final class InsightCollection {
    private InsightCollection() {}

    private static <T extends Keyed> String registryId(RegistryKey<T> registry, T value) {
        return RegistryAccess.registryAccess()
                .getRegistry(registry)
                .getKeyOrThrow(value)
                .asString();
    }

    static void register(InsightTools c, InsightData d) {
        c.sample(
                "banner_design",
                "Read carried banner or shield base and ordered pattern color layers, without changing them.",
                i -> {
                    var layers = need(d.get(i, BANNER), "banner patterns").patterns();
                    return Map.of(
                            "base_color_or_material",
                            Objects.toString(d.get(i, BASE), i.getType().name()),
                            "layers",
                            layers.size(),
                            "first_layers",
                            layers.stream()
                                    .limit(16)
                                    .map(layer -> layer.getColor().name() + " "
                                            + registryId(RegistryKey.BANNER_PATTERN, layer.getPattern()))
                                    .toList());
                });
        c.read(
                "armor_trims",
                "Catalog trim patterns and trim materials across all carried armor, including worn slots.",
                (p, a) -> trims(new Pack(p), d));
        c.sample("pot_motifs", "Identify the four decoration ingredients on a carried decorated pot by side.", i -> {
            var pot = need(d.get(i, POT), "pot decorations");
            return Map.of(
                    "front",
                    pot.front().key().asString(),
                    "back",
                    pot.back().key().asString(),
                    "left",
                    pot.left().key().asString(),
                    "right",
                    pot.right().key().asString());
        });
        c.sample(
                "book_copy",
                "Identify a draft vs signed book and copy generation, count pages without exposing book text or author.",
                i -> book(d, i));
        c.sample(
                "model_layers",
                "Diagnose custom model parameter counts and tooltip visibility flags. Does not inspect profile, lore or pack contents.",
                i -> {
                    var model = d.get(i, MODEL);
                    var display = d.get(i, TOOLTIP);
                    return Map.of(
                            "item_model",
                            Objects.toString(d.get(i, MODEL_KEY), "unspecified"),
                            "custom_parameter_counts",
                            model == null
                                    ? Map.of()
                                    : Map.of(
                                            "colors",
                                            model.colors().size(),
                                            "strings",
                                            model.strings().size(),
                                            "flags",
                                            model.flags().size(),
                                            "floats",
                                            model.floats().size()),
                            "tooltip_hidden",
                            display != null && display.hideTooltip(),
                            "hidden_component_count",
                            display == null ? 0 : display.hiddenComponents().size());
                });
        c.sample(
                "firework_palette",
                "Read star or rocket effect shapes, colors, fade, trail and flicker as a design reference.",
                i -> firework(d, i));
        c.read(
                "map_copies",
                "Group filled maps by shared map ID and distinguish unique maps from duplicate copies. Never reads terrain or markers.",
                (p, a) -> maps(new Pack(p), d));
        c.read(
                "disc_library",
                "Catalog carried jukebox songs, duplicate counts and playback length. Metadata only.",
                (p, a) -> discs(new Pack(p), d));
    }

    static Object trims(Pack pack, InsightData d) {
        var patterns = new TreeSet<String>();
        var rows = new ArrayList<String>();
        for (int slot : pack.occupied(41)) {
            var component = d.get(pack.at(slot), TRIM_PATTERN);
            if (component == null) continue;
            var trim = component.armorTrim();
            String pattern = registryId(RegistryKey.TRIM_PATTERN, trim.getPattern());
            patterns.add(pattern);
            rows.add("slot=" + slot + " pattern=" + pattern + " material="
                    + registryId(RegistryKey.TRIM_MATERIAL, trim.getMaterial()));
        }
        return Map.of("distinct_patterns", patterns.size(), "trimmed_items", list(rows, 20));
    }

    static Object book(InsightData d, ItemStack i) {
        var signed = d.get(i, SIGNED);
        if (signed != null)
            return Map.of(
                    "state",
                    "signed",
                    "generation",
                    signed.generation(),
                    "pages",
                    signed.pages().size(),
                    "vanilla_generation_allows_copy",
                    signed.generation() >= 0 && signed.generation() < 2);
        return Map.of(
                "state", "draft", "pages", need(d.get(i, DRAFT), "book").pages().size(), "sign_before_copying", true);
    }

    static List<String> colors(List<Color> values) {
        return values.stream()
                .limit(8)
                .map(v -> String.format(Locale.ROOT, "#%06X", v.asRGB()))
                .toList();
    }

    static Object firework(InsightData d, ItemStack i) {
        var rocket = d.get(i, ROCKET);
        var effects = rocket == null ? List.of(need(d.get(i, STAR), "firework star or rocket")) : rocket.effects();
        return Map.of(
                "effects",
                effects.size(),
                "first_effects",
                effects.stream()
                        .limit(6)
                        .map(e -> Map.of(
                                "shape",
                                e.getType().name(),
                                "first_colors",
                                colors(e.getColors()),
                                "first_fade",
                                colors(e.getFadeColors()),
                                "trail",
                                e.hasTrail(),
                                "flicker",
                                e.hasFlicker()))
                        .toList());
    }

    static Object maps(Pack pack, InsightData d) {
        Map<Integer, Long> counts = new TreeMap<>();
        for (int i : pack.occupied(37)) {
            var item = pack.at(i);
            var map = d.get(item, MAP);
            if (map != null) counts.merge(map.id(), (long) item.getAmount(), Long::sum);
        }
        return Map.of(
                "units_by_map_id",
                counts,
                "distinct_ids",
                counts.size(),
                "extra_copies",
                counts.values().stream().mapToLong(v -> v - 1).sum());
    }

    static Object discs(Pack pack, InsightData d) {
        Map<String, Long> counts = new TreeMap<>();
        double duration = 0;
        for (int i : pack.occupied(37)) {
            var item = pack.at(i);
            var playable = d.get(item, DISC);
            if (playable == null) continue;
            var song = playable.jukeboxSong();
            if (counts.merge(song.key().asString(), (long) item.getAmount(), Long::sum) == item.getAmount())
                duration += song.getLengthInSeconds();
        }
        return Map.of(
                "distinct_tracks",
                counts.size(),
                "seconds_once_each",
                duration,
                "counts",
                list(
                        counts.entrySet().stream()
                                .map(e -> e.getKey() + "=" + e.getValue())
                                .toList(),
                        20));
    }
}
