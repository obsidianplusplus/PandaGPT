package cn.panda.pandagpt.config;

import cn.panda.pandagpt.i18n.LocalizedException;
import java.util.*;
import org.bukkit.configuration.file.FileConfiguration;

/** Only the administrator's config can select a credential, endpoint or model ID. */
public final class ModelCatalog {
    static final String ROOT = "panda.model_selection.";
    private static final String PROFILES = ROOT + "profiles.";
    public static final String DEFAULT = "default";
    private static final Set<String> FIELDS = Set.of("provider", "model", "vision");
    private final String active;
    private final Map<String, Settings> choices;
    private final List<String> configured;
    private final List<String> names;

    private ModelCatalog(String active, Map<String, Settings> choices, List<String> configured, List<String> names) {
        this.active = active;
        this.choices = Collections.unmodifiableMap(new LinkedHashMap<>(choices));
        this.configured = List.copyOf(configured);
        this.names = List.copyOf(names);
    }

    public static ModelCatalog single(Settings settings) {
        String id = settings.provider().id();
        return new ModelCatalog(id, Map.of(), settings.apiKey().isBlank() ? List.of() : List.of(id), List.of(id));
    }

    public String active() {
        return active;
    }

    public Map<String, Settings> choices() {
        return choices;
    }

    public List<String> configured() {
        return configured;
    }

    public List<String> names() {
        return names;
    }

    static String current(FileConfiguration c) {
        return c.getString(ROOT + "provider", "gemini").strip().toLowerCase(Locale.ROOT);
    }

    public static String validate(String id) {
        if (id == null || !id.matches("[a-z0-9][a-z0-9_-]{0,31}") || id.equals(DEFAULT)) throw invalid();
        return id;
    }

    private static LocalizedException invalid() {
        return new LocalizedException("menu.bad_profile");
    }

    static Settings resolve(FileConfiguration c, String id) {
        validate(id);
        String path = PROFILES + id;
        if (!c.contains(path)) return Settings.loadFor(c, Provider.parse(id), null);
        var section = c.getConfigurationSection(path);
        if (section == null
                || !FIELDS.containsAll(section.getKeys(false))
                || Arrays.stream(Provider.values()).anyMatch(p -> p.id().equals(id))
                || !section.isString("provider")
                || !section.isString("model")
                || section.contains("vision") && !section.isBoolean("vision")) throw invalid();
        return Settings.loadFor(c, Provider.parse(section.getString("provider")), path + ".");
    }

    public static ModelCatalog load(FileConfiguration c, Settings main) {
        String active = current(c);
        List<String> names = new ArrayList<>();
        for (Provider p : Provider.values()) names.add(p.id());
        var profiles = c.getConfigurationSection(ROOT + "profiles");
        if (profiles == null && c.contains(ROOT + "profiles")) throw invalid();
        if (profiles != null) {
            if (profiles.getKeys(false).size() > 32) throw invalid();
            for (String id : profiles.getKeys(false)) names.add(validate(id));
        }
        String path = ROOT + "player_choices";
        if (c.contains(path) && !c.isList(path)) throw invalid();
        Set<String> selected = new LinkedHashSet<>();
        for (Object value : c.getList(path, List.of())) {
            if (!(value instanceof String id) || !names.contains(id)) throw invalid();
            selected.add(id);
        }
        if (selected.size() > 8) throw invalid();
        List<String> ready = new ArrayList<>();
        Map<String, Settings> players = new LinkedHashMap<>();
        for (String id : names) {
            Settings settings;
            try {
                settings = id.equals(active) ? main : resolve(c, id);
            } catch (IllegalArgumentException rejected) {
                // Inactive custom and Azure providers do not require URLs until explicitly configured.
                if (selected.contains(id) || c.contains(PROFILES + id) || id.equals(active)) throw rejected;
                continue;
            }
            if (settings.apiKey().isBlank()) continue;
            ready.add(id);
            if (!id.equals(active) && selected.contains(id)) players.put(id, settings);
        }
        return new ModelCatalog(active, players, ready, names);
    }
}
