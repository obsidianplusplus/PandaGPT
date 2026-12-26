package cn.panda.pandagpt.memory;

import cn.panda.pandagpt.perception.SceneObjects;
import cn.panda.pandagpt.perception.SpatialMemory;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * 玩家需要时找回正确的那件事：原始证据、检索索引、语义摘要与经历关系分层保存。
 * 蒸馏不生成新事实，不将助手回答当作证据；所有处理仅依赖不可变数据，不访问 Bukkit。
 */
public final class GameMemory {
    public enum Kind {
        EPISODE,
        FACT,
        PLAN,
        LESSON
    }

    public enum Source {
        PLAYER,
        SERVER,
        PLACE,
        NOTE,
        GOAL
    }

    public enum Status {
        ACTIVE,
        RESOLVED,
        NEEDS_VERIFICATION
    }

    /** topic 是同一件事的稳定键；world=null 表示跨世界的个人偏好。 */
    public record Event(
            UUID id,
            Kind kind,
            String topic,
            String text,
            List<String> cues,
            Source source,
            UUID world,
            SceneObjects.Pos position,
            long occurredAt,
            long expiresAt,
            Status status) {
        public Event {
            cues = cues == null ? List.of() : List.copyOf(cues);
        }
    }

    /** 蒸馏条目必须能回溯原始证据；时间和作用域来自证据，不由模型推断。 */
    public record Card(String pipeline, UUID evidence, List<UUID> support) {
        public Card {
            support = List.copyOf(support);
        }
    }

    /** Model interpretations are never substituted for the original evidence. */
    public record Meaning(UUID evidence, String summary, List<UUID> support, List<String> cues) {
        public Meaning {
            support = support == null ? List.of() : List.copyOf(support);
            cues = cues == null ? List.of() : List.copyOf(cues);
        }
    }

    public enum RelationType {
        CONTINUATION,
        SAME_PROJECT,
        CONTRAST,
        PLAN_OUTCOME,
        INFORMS_PLAN,
        LESSON_FROM,
        CAUSE_HYPOTHESIS
    }

    /** Directed, explained interpretation; even causal links remain hypotheses. */
    public record Relation(UUID from, UUID to, RelationType type, String explanation) {}

    public record State(List<Event> events, List<Card> cards, List<Meaning> meanings, List<Relation> relations) {
        public State {
            events = events == null ? List.of() : List.copyOf(events);
            cards = cards == null ? List.of() : List.copyOf(cards);
            meanings = meanings == null ? List.of() : List.copyOf(meanings);
            relations = relations == null ? List.of() : List.copyOf(relations);
        }

        public State(List<Event> events, List<Card> cards) {
            this(events, cards, List.of(), List.of());
        }

        public static State empty() {
            return new State(List.of(), List.of());
        }
    }

    /** Semantic content is an interpretation; evidence/status remain authoritative. */
    public record Hit(
            Event evidence,
            String pipeline,
            List<UUID> support,
            String status,
            double relevance,
            Meaning interpretation) {}

    public record Recall(String outcome, List<Hit> matches, List<Relation> interpretations) {
        public Recall(String outcome, List<Hit> matches) {
            this(outcome, matches, List.of());
        }
    }

    public static final int MAX_PER_KIND = 96;
    public static final int MAX_EVENTS = MAX_PER_KIND * Kind.values().length;
    public static final int MAX_CARDS_PER_PIPELINE = 24;
    public static final int MAX_TEXT = 4000;
    public static final int MAX_MEANINGS = 32;
    public static final int MAX_RELATIONS = 64;

    private record Topic(Kind kind, String name, UUID world) {}

    /** 每个流程有自己的输入类型、去重规则和输出预算；不消费其他流程的输出。 */
    private interface Pipeline {
        String name();

        Kind kind();

        List<Card> process(List<Event> evidence);
    }

    private record ExtractivePipeline(String name, Kind kind, boolean latestPerTopic) implements Pipeline {
        @Override
        public List<Card> process(List<Event> evidence) {
            var ordered = evidence.stream()
                    .filter(e -> e.kind() == kind)
                    .sorted(NEWEST)
                    .toList();
            Set<Topic> seen = new HashSet<>();
            List<Card> result = new ArrayList<>();
            for (Event event : ordered) {
                if (latestPerTopic && !seen.add(topic(event))) {
                    continue;
                }
                // 完成和过期事件仍参与去重，以免旧计划、旧事实重新成为有效记忆。
                var support = ordered.stream()
                        .filter(e -> topic(e).equals(topic(event))
                                && e.text().equals(event.text())
                                && e.status() == event.status())
                        .map(Event::id)
                        .limit(8)
                        .toList();
                result.add(new Card(name, event.id(), support));
                if (result.size() == MAX_CARDS_PER_PIPELINE) {
                    break;
                }
            }
            return List.copyOf(result);
        }
    }

    private static final Comparator<Event> NEWEST =
            Comparator.comparingLong(Event::occurredAt).reversed();
    private static final List<Pipeline> PIPELINES = List.of(
            new ExtractivePipeline("episodes", Kind.EPISODE, false),
            new ExtractivePipeline("facts", Kind.FACT, true),
            new ExtractivePipeline("plans", Kind.PLAN, true),
            new ExtractivePipeline("lessons", Kind.LESSON, true));

    private static Topic topic(Event event) {
        return new Topic(event.kind(), normalize(event.topic()), event.world());
    }

    public static boolean sameTopic(Event first, Event second) {
        return topic(first).equals(topic(second));
    }

    public static boolean valid(Event e) {
        return e != null
                && e.id() != null
                && e.kind() != null
                && e.source() != null
                && e.status() != null
                && e.topic() != null
                && !e.topic().isBlank()
                && e.topic().length() <= 64
                && e.text() != null
                && !e.text().isBlank()
                && e.text().length() <= MAX_TEXT
                && e.cues().size() <= 8
                && e.cues().stream().allMatch(c -> c != null && !c.isBlank() && c.length() <= 64)
                && (e.position() == null || e.world() != null)
                && e.occurredAt() >= 0
                && (e.expiresAt() == 0 || e.expiresAt() > e.occurredAt());
    }

    public static State append(State state, Event event) {
        if (!valid(event)) {
            throw new IllegalArgumentException("Invalid game memory evidence");
        }
        List<Event> events = new ArrayList<>();
        events.add(event);
        state.events().stream().filter(e -> !e.id().equals(event.id())).forEach(events::add);
        return retain(new State(bound(events), List.of()), state);
    }

    private static List<Event> bound(List<Event> events) {
        // 四类各有配额，高频游戏事件不会挤掉偏好、计划或经验。
        List<Event> result = new ArrayList<>();
        Set<UUID> seen = new HashSet<>();
        for (Kind kind : Kind.values()) {
            events.stream()
                    .filter(e -> e.kind() == kind)
                    .sorted(NEWEST)
                    .filter(e -> seen.add(e.id()))
                    .limit(MAX_PER_KIND)
                    .forEach(result::add);
        }
        return List.copyOf(result);
    }

    public static State distill(List<Event> events) {
        List<Card> cards = new ArrayList<>();
        for (Pipeline pipeline : PIPELINES) {
            cards.addAll(pipeline.process(events));
        }
        return new State(events, cards);
    }

    public static State retain(State next, State previous) {
        Map<UUID, Event> old = new LinkedHashMap<>();
        previous.events().forEach(e -> old.put(e.id(), e));
        Set<UUID> unchanged = new HashSet<>();
        next.events().stream().filter(e -> e.equals(old.get(e.id()))).forEach(e -> unchanged.add(e.id()));
        return new State(
                next.events(),
                next.cards(),
                previous.meanings().stream()
                        .filter(m -> unchanged.containsAll(m.support()))
                        .toList(),
                previous.relations().stream()
                        .filter(r -> unchanged.contains(r.from()) && unchanged.contains(r.to()))
                        .toList());
    }

    public static State semantic(State state, List<Meaning> meanings, List<Relation> relations) {
        State next = new State(state.events(), state.cards(), meanings, relations);
        if (!valid(next)) throw new IllegalArgumentException("Invalid semantic evidence references or limits");
        return next;
    }

    /** 将现有地点、笔记与目标接入证据层；每次按原始记录重建，删除后不会由蒸馏复活。 */
    public static State synchronize(SpatialMemory.Data data) {
        return synchronize(data, true);
    }

    public static State synchronize(SpatialMemory.Data data, boolean distilled) {
        List<Event> events = new ArrayList<>(data.game().events().stream()
                .filter(e -> e.source() == Source.PLAYER || e.source() == Source.SERVER)
                .toList());
        for (var place : data.landmarks()) {
            String text = place.name() + " at " + place.position() + "; " + place.state();
            events.add(new Event(
                    stable("place:" + place.world() + ":" + place.name()),
                    Kind.FACT,
                    place.name(),
                    text,
                    SpatialMemory.HOME_SOURCES.contains(place.source())
                            ? List.of("家", "基地", "home", "base")
                            : place.source().equals(SpatialMemory.DEATH_SOURCE)
                                    ? List.of("死亡", "death")
                                    : List.of(place.name()),
                    Source.PLACE,
                    place.world(),
                    place.position(),
                    place.observedAt(),
                    0,
                    place.verifiedAt() == 0 ? Status.NEEDS_VERIFICATION : Status.ACTIVE));
        }
        for (var note : data.notes()) {
            events.add(new Event(
                    stable("note:" + note.createdAt() + ":" + note.text()),
                    note.kind().equals("fact") ? Kind.FACT : note.kind().equals("todo") ? Kind.PLAN : Kind.EPISODE,
                    "note:" + stable("note:" + note.createdAt() + ":" + note.text()),
                    note.text(),
                    List.of(),
                    Source.NOTE,
                    null,
                    null,
                    note.createdAt(),
                    0,
                    Status.ACTIVE));
        }
        if (!data.goal().isBlank()) {
            events.add(new Event(
                    stable("goal:" + data.goal()),
                    Kind.PLAN,
                    "current crafting goal",
                    "Craft " + data.quantity() + " " + data.goal(),
                    List.of("目标", "合成", "goal", "craft"),
                    Source.GOAL,
                    null,
                    null,
                    0,
                    0,
                    Status.ACTIVE));
        }
        List<Event> retained = bound(events);
        return retain(distilled ? distill(retained) : new State(retained, List.of()), data.game());
    }

    private static UUID stable(String value) {
        return UUID.nameUUIDFromBytes(value.getBytes(StandardCharsets.UTF_8));
    }

    public static Recall recall(
            State state,
            String query,
            UUID world,
            Kind kind,
            boolean allWorlds,
            boolean history,
            boolean distilled,
            int limit,
            long now) {
        // Automatic context comes from a full chat message. Limit the search terms, not the player's sentence.
        if (query == null || query.isBlank() || query.length() > 16_384) {
            return new Recall("invalid_query", List.of());
        }
        Map<UUID, Card> cards = new LinkedHashMap<>();
        state.cards().forEach(c -> cards.put(c.evidence(), c));
        Map<Topic, UUID> latest = new LinkedHashMap<>();
        state.events().stream().sorted(NEWEST).forEach(e -> latest.putIfAbsent(topic(e), e.id()));
        Map<UUID, Meaning> meanings = new LinkedHashMap<>();
        if (distilled) state.meanings().forEach(m -> meanings.put(m.evidence(), m));
        List<Hit> hits = new ArrayList<>();
        Search search = Search.from(query);
        for (Event event : state.events()) {
            if (search.byId() && !event.id().toString().equals(search.needle())) continue;
            if (kind != null && event.kind() != kind) {
                continue;
            }
            if (!allWorlds && event.world() != null && !event.world().equals(world)) {
                continue;
            }
            String status = event.kind() != Kind.EPISODE && !event.id().equals(latest.get(topic(event)))
                    ? "historical"
                    : event.status() == Status.RESOLVED
                            ? "resolved"
                            : event.expiresAt() != 0 && event.expiresAt() <= now
                                    ? "expired"
                                    : event.status() == Status.NEEDS_VERIFICATION ? "needs_verification" : "active";
            if (!history && (status.equals("historical") || status.equals("resolved") || status.equals("expired"))) {
                continue;
            }
            Meaning meaning = meanings.get(event.id());
            // Do not revive outdated supporting facts through a newer interpretation.
            if (meaning != null
                    && !history
                    && meaning.support().stream()
                            .anyMatch(id -> state.events().stream()
                                    .filter(e -> e.id().equals(id))
                                    .anyMatch(e -> !usable(e, latest, now)))) meaning = null;
            double score = search.byId()
                    ? 4
                    : search.score(event.topic() + " " + event.text() + " " + String.join(" ", event.cues()));
            if (!search.byId()
                    && event.topic().length() >= 2
                    && containsTerm(search.needle(), normalize(event.topic()))) {
                // An explicit subject inside a longer question should survive a low whole-sentence overlap.
                score = Math.max(score, 1.5);
            }
            if (meaning != null) {
                score = Math.max(score, search.score(meaning.summary() + " " + String.join(" ", meaning.cues())) * .9);
            }
            if (score <= 0) {
                continue;
            }
            Card card = distilled ? cards.get(event.id()) : null;
            hits.add(new Hit(
                    event,
                    card == null ? "raw" : card.pipeline(),
                    card == null ? List.of(event.id()) : card.support(),
                    status,
                    score,
                    meaning));
        }
        hits.sort(Comparator.comparingDouble(Hit::relevance)
                .reversed()
                .thenComparing(h -> h.status().equals("active") ? 0 : 1)
                .thenComparing(h -> h.evidence().occurredAt(), Comparator.reverseOrder()));
        int cap = Math.clamp(limit, 1, 12);
        List<Hit> matches = new ArrayList<>(hits.stream().limit(cap).toList());
        Set<UUID> roots = new HashSet<>();
        matches.forEach(h -> roots.add(h.evidence().id()));
        List<Relation> links = new ArrayList<>();
        if (distilled && !search.byId()) {
            for (Relation relation : state.relations()) {
                if (!roots.contains(relation.from()) && !roots.contains(relation.to())) continue;
                Event from = state.events().stream()
                        .filter(e -> e.id().equals(relation.from()))
                        .findFirst()
                        .orElseThrow();
                Event to = state.events().stream()
                        .filter(e -> e.id().equals(relation.to()))
                        .findFirst()
                        .orElseThrow();
                if (!eligible(from, world, kind, allWorlds, history, latest, now)
                        || !eligible(to, world, kind, allWorlds, history, latest, now)) continue;
                for (Event related : List.of(from, to)) {
                    if (matches.size() < cap
                            && matches.stream().noneMatch(h -> h.evidence().id().equals(related.id()))) {
                        matches.add(new Hit(
                                related,
                                "relation",
                                List.of(related.id()),
                                status(related, latest, now),
                                .1,
                                history
                                                || !meanings.containsKey(related.id())
                                                || meanings.get(related.id()).support().stream()
                                                        .noneMatch(id -> state.events().stream()
                                                                .filter(e -> e.id().equals(id))
                                                                .anyMatch(e -> !usable(e, latest, now)))
                                        ? meanings.get(related.id())
                                        : null));
                    }
                }
                if (matches.stream().anyMatch(h -> h.evidence().id().equals(from.id()))
                        && matches.stream().anyMatch(h -> h.evidence().id().equals(to.id()))) links.add(relation);
                if (links.size() == 12) break;
            }
        }
        return new Recall(matches.isEmpty() ? "no_match" : "matched", List.copyOf(matches), List.copyOf(links));
    }

    private static String status(Event e, Map<Topic, UUID> latest, long now) {
        return e.kind() != Kind.EPISODE && !e.id().equals(latest.get(topic(e)))
                ? "historical"
                : e.status() == Status.RESOLVED
                        ? "resolved"
                        : e.expiresAt() != 0 && e.expiresAt() <= now
                                ? "expired"
                                : e.status() == Status.NEEDS_VERIFICATION ? "needs_verification" : "active";
    }

    private static boolean usable(Event e, Map<Topic, UUID> latest, long now) {
        String status = status(e, latest, now);
        return status.equals("active") || status.equals("needs_verification");
    }

    private static boolean eligible(
            Event e, UUID world, Kind kind, boolean allWorlds, boolean history, Map<Topic, UUID> latest, long now) {
        return (kind == null || e.kind() == kind)
                && (allWorlds || e.world() == null || e.world().equals(world))
                && (history || usable(e, latest, now));
    }

    private static String normalize(String value) {
        return value.toLowerCase(Locale.ROOT).strip();
    }

    // Synonyms are query hints only. Never rewrite the stored evidence, including negations,
    // or use a synonym to match an evidence ID, update a topic, authorize deletion or cross worlds.
    private static final List<List<String>> ALIASES = List.of(
            List.of("下界", "地狱", "地獄", "nether"),
            List.of("末地", "终界", "終界", "the end"),
            List.of("矿洞", "矿井", "礦洞", "矿坑", "mineshaft", "mine"),
            List.of("建筑", "建築", "房子", "房屋", "盖房", "建房", "building", "architecture", "house"),
            List.of("风格", "風格", "造型", "样式", "style", "design"),
            List.of("死亡", "死因", "死了", "死的", "阵亡", "挂了", "死在", "death", "died"),
            List.of("掉落", "遗物", "掉的东西", "drops", "dropped"),
            List.of("计划", "打算", "待办", "計畫", "plan", "plans", "todo"),
            List.of("教训", "经验教训", "注意事项", "lesson", "lessons"),
            List.of("钻石", "鑽石", "diamond", "diamonds"),
            List.of("箱子", "木箱", "储物箱", "chest", "chests"),
            List.of("岩浆", "熔岩", "岩漿", "lava"));
    private static final Pattern EVIDENCE_ID = Pattern.compile("[0-9a-f]{8}(?:-[0-9a-f]{4}){3}-[0-9a-f]{12}");
    private static final Set<String> FILLERS = Set.of(
            "上次", "之前", "刚才", "记得", "记住", "什么", "怎么", "那个", "哪个", "帮我", "我在", "我要", "我的", "the", "my", "me", "where",
            "what", "was", "is", "did", "i", "last", "how", "again", "remind", "please");

    private record Search(String needle, boolean byId, Set<String> terms, List<List<String>> groups) {
        static Search from(String query) {
            String needle = normalize(query);
            if (EVIDENCE_ID.matcher(needle).matches()) return new Search(needle, true, Set.of(), List.of());
            List<List<String>> groups =
                    ALIASES.stream().filter(group -> containsAny(needle, group)).toList();
            String sample = needle.length() <= 200
                    ? needle
                    : needle.substring(0, 100) + " " + needle.substring(needle.length() - 100);
            return new Search(needle, false, tokens(sample), groups);
        }

        private static boolean containsAny(String content, List<String> group) {
            for (String word : group) if (containsTerm(content, word)) return true;
            return false;
        }

        double score(String text) {
            if (byId) return 0;
            String content = normalize(text);
            if (containsTerm(content, needle)) return 3 + (double) needle.length() / content.length();
            int matched = 0;
            for (String term : terms) if (containsTerm(content, term)) matched++;
            double coverage = (double) matched / Math.max(1, terms.size());
            double literal = coverage >= .2 ? coverage : 0;
            int concepts = 0;
            for (var group : groups) if (containsAny(content, group)) concepts++;
            if (concepts == 0) return literal;
            double overlap = (double) concepts / groups.size();
            return Math.max(literal, overlap * .8 + Math.min(.4, literal));
        }
    }

    private static boolean containsTerm(String content, String term) {
        if (term.codePoints().anyMatch(c -> Character.UnicodeScript.of(c) == Character.UnicodeScript.HAN)) {
            return content.contains(term);
        }
        for (int at = content.indexOf(term); at >= 0; at = content.indexOf(term, at + 1)) {
            int end = at + term.length();
            if ((at == 0 || !Character.isLetterOrDigit(content.charAt(at - 1)))
                    && (end == content.length() || !Character.isLetterOrDigit(content.charAt(end)))) {
                return true;
            }
        }
        return false;
    }

    private static Set<String> tokens(String text) {
        Set<String> result = new LinkedHashSet<>();
        for (String part : text.split("[^\\p{L}\\p{N}_]+")) {
            if (part.codePoints().anyMatch(c -> Character.UnicodeScript.of(c) == Character.UnicodeScript.HAN)) {
                int[] chars = part.codePoints().toArray();
                for (int i = 0; i + 1 < chars.length; i++) {
                    result.add(new String(chars, i, 2));
                }
            } else if (part.length() > 1) {
                result.add(part);
            }
        }
        result.removeAll(FILLERS);
        if (result.size() <= 24) return result;
        List<String> ordered = List.copyOf(result);
        Set<String> sample = new LinkedHashSet<>(ordered.subList(0, 12));
        sample.addAll(ordered.subList(ordered.size() - 12, ordered.size()));
        return sample;
    }

    public static boolean valid(State state) {
        if (state == null
                || state.events().size() > MAX_EVENTS
                || state.events().stream().anyMatch(e -> !valid(e))) {
            return false;
        }
        Set<UUID> ids = new HashSet<>();
        if (!state.events().stream().allMatch(e -> ids.add(e.id()))) {
            return false;
        }
        if (state.cards().size() > MAX_CARDS_PER_PIPELINE * PIPELINES.size()) {
            return false;
        }
        Map<UUID, Event> evidence = new LinkedHashMap<>();
        state.events().forEach(e -> evidence.put(e.id(), e));
        if (state.meanings().size() > MAX_MEANINGS || state.relations().size() > MAX_RELATIONS) return false;
        Set<UUID> summarized = new HashSet<>();
        if (!state.meanings().stream()
                .allMatch(m -> m != null
                        && ids.contains(m.evidence())
                        && summarized.add(m.evidence())
                        && boundedText(m.summary())
                        && !m.support().isEmpty()
                        && m.support().size() <= 8
                        && m.support().contains(m.evidence())
                        && new HashSet<>(m.support()).size() == m.support().size()
                        && ids.containsAll(m.support())
                        && m.support().stream()
                                .allMatch(id -> java.util.Objects.equals(
                                        evidence.get(id).world(),
                                        evidence.get(m.evidence()).world()))
                        && m.cues().size() <= 8
                        && m.cues().stream().allMatch(c -> c != null && !c.isBlank() && c.length() <= 64)))
            return false;
        if (!state.relations().stream()
                        .allMatch(r -> r != null
                                && ids.contains(r.from())
                                && ids.contains(r.to())
                                && !r.from().equals(r.to())
                                && r.type() != null
                                && boundedText(r.explanation())
                                && validDirection(r, evidence.get(r.from()), evidence.get(r.to())))
                || new HashSet<>(state.relations()).size() != state.relations().size()) return false;
        return state.cards().stream()
                .allMatch(c -> c != null
                        && c.pipeline() != null
                        && ids.contains(c.evidence())
                        && !c.support().isEmpty()
                        && c.support().size() <= 8
                        && c.support().stream().allMatch(ids::contains));
    }

    private static boolean validDirection(Relation r, Event from, Event to) {
        if (r.type() == RelationType.INFORMS_PLAN
                && (to.kind() != Kind.PLAN || (from.kind() != Kind.EPISODE && from.kind() != Kind.LESSON)))
            return false;
        if (r.type() == RelationType.LESSON_FROM && (from.kind() != Kind.EPISODE || to.kind() != Kind.LESSON))
            return false;
        if (r.type() == RelationType.PLAN_OUTCOME
                && (from.kind() != Kind.PLAN
                        || (to.kind() != Kind.EPISODE && !(to.kind() == Kind.PLAN && to.status() == Status.RESOLVED))))
            return false;
        return r.type() == RelationType.SAME_PROJECT
                || r.type() == RelationType.CONTRAST
                || from.occurredAt() == 0
                || to.occurredAt() == 0
                || from.occurredAt() <= to.occurredAt();
    }

    private static boolean boundedText(String text) {
        return text != null && !text.isBlank() && text.length() <= 400;
    }

    private GameMemory() {}
}
