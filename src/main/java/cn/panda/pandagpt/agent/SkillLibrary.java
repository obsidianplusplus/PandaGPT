package cn.panda.pandagpt.agent;

import cn.panda.pandagpt.i18n.LocalizedIOException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * 技能库：加载内置技能与服主自定义技能。
 *
 * <p>技能文件是带 YAML 风格头部的 Markdown：
 *
 * <pre>
 * ---
 * name: places
 * description: 一句话说明何时使用
 * tools: remember_place, list_places
 * always: false
 * ---
 * 正文：给模型的详细说明……
 * </pre>
 *
 * <p>数据目录 skills/ 中的同名文件覆盖内置技能，新文件名即新增技能（可以只有说明、不带工具）。线程：实例不可变。
 */
public final class SkillLibrary {
    public static final Set<String> RELEASE_SKILLS = Collections.unmodifiableSet(new java.util.LinkedHashSet<>(List.of(
            "sight-farming",
            "sight-wiring",
            "sight-build",
            "sight-adventure",
            "sight-stations",
            "sight-ranch",
            "sight-encounter",
            "site-layout",
            "shape-studio",
            "supply-line",
            "market-plans",
            "timing-lab",
            "insight-advancement",
            "insight-collection",
            "insight-components",
            "insight-kit",
            "insight-pack",
            "insight-records",
            "insight-vitals",
            "insight-world",
            "huskclaims",
            "huskhomes",
            "husktowns",
            "residence",
            "griefdefender",
            "advancedregionmarket",
            "parties",
            "marriagemaster",
            "ultracosmetics",
            "minepacks",
            "slimefun",
            "breweryx",
            "bolt",
            "advancedachievements",
            "ajparkour",
            "alonsolevels",
            "autorank",
            "basicquests",
            "beautyquests",
            "bedwars1058",
            "combatlogx",
            "deluxecombat",
            "dungeonsxl",
            "mobhunting",
            "mypet",
            "parkour",
            "pvpmanager",
            "rankup",
            "screamingbedwars",
            "statz",
            "tntrun",
            "votingplugin",
            "minechess",
            "spark",
            "plan")));
    /** 内置技能，对应 JAR 中的 skills/&lt;名称&gt;.md。 */
    public static final List<String> BUILT_IN = java.util.stream.Stream.concat(
                    List.of(
                            "panda",
                            "expeditions",
                            "portals",
                            "materials",
                            "storage",
                            "rescue",
                            "outpost",
                            "logistics",
                            "projects",
                            "coaching",
                            "barter",
                            "auraskills",
                            "bentobox",
                            "citizens",
                            "itemsadder",
                            "jobs",
                            "multiverse",
                            "oraxen",
                            "quests",
                            "shopkeepers",
                            "block-history",
                            "building",
                            "claims",
                            "combat",
                            "commands",
                            "crafting",
                            "economy",
                            "enchanting",
                            "essentials",
                            "exploration",
                            "farming",
                            "goals",
                            "items",
                            "journal",
                            "lands",
                            "mcmmo",
                            "game-memory",
                            "navigation",
                            "new-player",
                            "notes",
                            "placeholders",
                            "places",
                            "quests-and-jobs",
                            "ranks",
                            "redstone",
                            "regions",
                            "reminders",
                            "server-guide",
                            "survival",
                            "teleport",
                            "towny",
                            "trading",
                            "vision",
                            "worldedit",
                            "bluemap",
                            "dynmap",
                            "squaremap",
                            "plotsquared",
                            "gsit",
                            "libsdisguises",
                            "viaversion",
                            "geyser",
                            "floodgate",
                            "tab",
                            "protocollib",
                            "voicechat",
                            "playerpoints",
                            "excellenteconomy",
                            "cmi",
                            "mythicmobs",
                            "mmoitems",
                            "superiorskyblock",
                            "field-survey",
                            "orienteering",
                            "construction",
                            "circuits",
                            "pack-audit",
                            "enchant-lab",
                            "combat-kit",
                            "player-coach")
                            .stream(),
                    RELEASE_SKILLS.stream())
            .toList();

    private static final Pattern NAME = Pattern.compile("[a-z0-9][a-z0-9-]{0,31}");
    private static final int MAX_SKILLS = 256;
    private static final int MAX_BYTES = 16384;

    private static final Pattern FUNCTION_NAME = Pattern.compile("[a-z][a-z0-9_]*");
    private final Map<String, Skill> skills;
    private final Set<String> knownTools;

    private SkillLibrary(Map<String, Skill> skills, Set<String> knownTools) {
        this.skills = Collections.unmodifiableMap(new LinkedHashMap<>(skills));
        this.knownTools = Set.copyOf(knownTools);
    }

    /**
     * @param folder 数据目录下的 skills 文件夹，可为 null
     * @param disabled 服主在配置中关闭的技能
     */
    public static SkillLibrary load(Path folder, Set<String> disabled) throws IOException {
        return load(folder, disabled, requirement -> true);
    }

    /**
     * @param available 判断技能头部 requires 中的集成编号或插件名是否可用；不可用的技能不加载
     */
    public static SkillLibrary load(Path folder, Set<String> disabled, java.util.function.Predicate<String> available)
            throws IOException {
        Map<String, Skill> skills = new LinkedHashMap<>();
        Set<String> known = new java.util.HashSet<>();
        for (String name : BUILT_IN) {
            try (InputStream in = SkillLibrary.class.getClassLoader().getResourceAsStream("skills/" + name + ".md")) {
                if (in == null) {
                    throw new IOException("Missing bundled skill: " + name);
                }
                Skill skill = parse(new String(in.readAllBytes(), StandardCharsets.UTF_8), name + ".md");
                skills.put(skill.name(), skill);
                known.addAll(skill.tools());
            }
        }
        if (folder != null && Files.isDirectory(folder)) {
            try (DirectoryStream<Path> files = Files.newDirectoryStream(folder, "*.md")) {
                for (Path file : files) {
                    if (Files.size(file) > MAX_BYTES) {
                        throw new LocalizedIOException("config.skill_invalid", file.getFileName());
                    }
                    String source = Files.readString(file, StandardCharsets.UTF_8);
                    if (BundledDefaults.legacy("skills/" + file.getFileName(), source)) continue;
                    Skill skill = parse(source, file.getFileName().toString());
                    skills.put(skill.name(), skill);
                    known.addAll(skill.tools());
                }
            }
        }
        disabled.forEach(skills::remove);
        skills.values()
                .removeIf(skill -> !skill.requires().isEmpty()
                        && !skill.requires().stream().allMatch(available));
        if (skills.size() > MAX_SKILLS) {
            throw new LocalizedIOException("config.skill_invalid", "skills/");
        }
        return new SkillLibrary(skills, known);
    }

    /** 解析一个技能文件；头部缺失或字段非法时报告文件名。 */
    static Skill parse(String text, String file) throws IOException {
        String normalized = text.replace("\r\n", "\n");
        if (!normalized.startsWith("---\n")) {
            throw new LocalizedIOException("config.skill_invalid", file);
        }
        int end = normalized.indexOf("\n---", 4);
        if (end < 0) {
            throw new LocalizedIOException("config.skill_invalid", file);
        }
        Map<String, String> header = new LinkedHashMap<>();
        for (String line : normalized.substring(4, end).split("\n")) {
            int colon = line.indexOf(':');
            if (colon > 0) {
                header.put(
                        line.substring(0, colon).strip().toLowerCase(Locale.ROOT),
                        line.substring(colon + 1).strip());
            }
        }
        String name = header.getOrDefault("name", "");
        String description = header.getOrDefault("description", "");
        if (!NAME.matcher(name).matches() || description.isBlank() || description.length() > 300) {
            throw new LocalizedIOException("config.skill_invalid", file);
        }
        List<String> tools = new ArrayList<>();
        String list = header.getOrDefault("tools", "").replace("[", "").replace("]", "");
        Arrays.stream(list.split(","))
                .map(String::strip)
                .filter(s -> !s.isEmpty())
                .forEach(tools::add);
        String body =
                normalized.substring(normalized.indexOf('\n', end + 1) + 1).strip();
        List<String> requires = Arrays.stream(
                        header.getOrDefault("requires", "").split(","))
                .map(String::strip)
                .filter(s -> !s.isEmpty())
                .toList();
        String keywords = header.getOrDefault("keywords", "").strip();
        if (keywords.startsWith("[") && keywords.endsWith("]")) {
            keywords = keywords.substring(1, keywords.length() - 1);
        }
        List<String> cues = Arrays.stream(keywords.split("[,，]"))
                .map(String::strip)
                .filter(k -> !k.isEmpty())
                .distinct()
                .toList();
        if (cues.size() > 32 || cues.stream().anyMatch(k -> k.length() > 64)) {
            throw new LocalizedIOException("config.skill_invalid", file);
        }
        return new Skill(
                name,
                description,
                body,
                tools,
                Boolean.parseBoolean(header.getOrDefault("always", "false")),
                requires,
                cues);
    }

    public Skill get(String name) {
        return skills.get(name);
    }

    public Collection<Skill> all() {
        return skills.values();
    }

    /** 已启用技能声明的全部工具名。 */
    public Set<String> enabledTools() {
        Set<String> tools = new java.util.LinkedHashSet<>();
        skills.values().forEach(skill -> tools.addAll(skill.tools()));
        return tools;
    }

    /** 系统提示中的技能目录：常驻技能放全文，其余只放名称与简介。 */
    public String catalog() {
        return catalog(enabledTools());
    }

    static boolean visible(Skill skill, Set<String> available) {
        return skill.tools().isEmpty() || skill.tools().stream().anyMatch(available::contains);
    }

    private boolean supported(String line, Set<String> available) {
        var names = FUNCTION_NAME.matcher(line);
        while (names.find()) {
            String name = names.group();
            if (knownTools.contains(name) && !available.contains(name)) return false;
        }
        return true;
    }

    /** 去掉指向不可调用工具的示例，尤其是只读主动回合中的写操作。 */
    String instructions(Skill skill, Set<String> available) {
        StringBuilder out = new StringBuilder();
        if (!skill.tools().isEmpty()) {
            out.append("本轮可用工具：")
                    .append(String.join(
                            ", ",
                            skill.tools().stream().filter(available::contains).toList()))
                    .append('\n');
        }
        skill.instructions()
                .lines()
                .filter(line -> supported(line, available))
                .forEach(line -> out.append(line).append('\n'));
        return out.toString().strip();
    }

    private String summary(Skill skill, Set<String> available) {
        if (available.containsAll(skill.tools()) && supported(skill.description(), available)) {
            return skill.description();
        }
        List<String> tools = skill.tools().stream().filter(available::contains).toList();
        if (tools.isEmpty()) return "按需读取说明";
        if (tools.equals(List.of("recall_surroundings"))) return "仅能回顾已有环境观察，无法获取新画面。";
        if (tools.equals(List.of("list_server_commands"))) return "只可查询命令用法，无法代为提交命令。";
        return "本轮仅支持 " + String.join(", ", tools);
    }

    /** 目录基于当前玩家的权限和本回合类型，路由缩减不改变授权范围。 */
    public String catalog(Set<String> available) {
        return catalog(available, "", Integer.MAX_VALUE);
    }

    // Keep the index with the library instance. Reloading discards it and player inputs are never cached.
    private final Map<String, Set<String>> vocabulary = new java.util.concurrent.ConcurrentHashMap<>();

    Set<String> vocabulary(String definition) {
        return vocabulary.computeIfAbsent(definition, key -> Set.copyOf(ToolRouter.words(key)));
    }

    /** Budget only optional descriptions. Loading a skill or running discovery still uses every authorized tool. */
    public String catalog(Set<String> available, String topic, int maxOptionalChars) {
        StringBuilder always = new StringBuilder();
        StringBuilder optional = new StringBuilder();
        Map<Skill, String> lines = new LinkedHashMap<>();
        for (Skill skill : skills.values()) {
            if (!visible(skill, available)) continue;
            if (skill.always()) {
                always.append("\n## Skill: ")
                        .append(skill.name())
                        .append('\n')
                        .append(instructions(skill, available))
                        .append('\n');
            } else {
                String line = "- " + skill.name() + ": " + summary(skill, available) + "\n";
                lines.put(skill, line);
                optional.append(line);
            }
        }
        if (optional.length() > maxOptionalChars) {
            String query = ToolRouter.normalize(topic);
            Map<String, Integer> scores = ToolExamples.scores(query, available, true);
            Map<Skill, Integer> rank = new LinkedHashMap<>();
            for (Skill skill : lines.keySet()) {
                int score = 0;
                for (String name : skill.tools()) {
                    if (!available.contains(name)) continue;
                    score = Math.max(score, query.equals(name) ? 500 : scores.getOrDefault(name, 0));
                }
                if (query.equals(skill.name()) || skill.requires().contains(query)) score = 1000;
                else if (skill.keywords().stream().map(ToolRouter::normalize).anyMatch(query::contains)) score += 30;
                rank.put(skill, score);
            }
            optional.setLength(0);
            int skipped = 0;
            for (var entry : rank.entrySet().stream()
                    .sorted(Map.Entry.<Skill, Integer>comparingByValue().reversed())
                    .toList()) {
                String line = lines.get(entry.getKey());
                if (optional.length() + line.length() <= maxOptionalChars) optional.append(line);
                else skipped++;
            }
            optional.append("另有 ").append(skipped).append(" 项，按目的调用 find_tools 搜索。\n");
        }
        if (!available.contains("look")) always.append("\n本轮不能获取新画面。不要声称看到了屏幕中的对象。\n");
        if (!available.contains("propose_command")) always.append("\n本轮不能代玩家提案或执行新命令。\n");
        return always + (optional.isEmpty() ? "" : "\n按需技能（load_skill 读取说明并展开本轮获准的工具，find_tools 可按目的搜索）：\n" + optional);
    }
}
