package cn.panda.pandagpt.agent;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Immutable local BM25 index shared by the permission-filtered chat menu and per-turn tool ranking. */
public final class ToolExamples {
    private ToolExamples() {}

    private static final double K1 = 1.2, B = .75;

    public record Example(String name, String zh, String en) {
        public String prompt(boolean chinese) {
            return chinese ? zh : en;
        }
    }

    private record Hit(String name, double weight) {}

    private record Index(Map<String, Example> examples, Map<String, List<Hit>> terms) {}

    private static final Index INDEX = build();

    private static Index build() {
        Map<String, Example> rows = new LinkedHashMap<>();
        Map<String, Map<String, Integer>> docs = new HashMap<>();
        Map<String, Integer> frequencies = new HashMap<>(), lengths = new HashMap<>();
        try (var input = ToolExamples.class.getResourceAsStream("/tool-examples.tsv")) {
            if (input == null) throw new IllegalStateException("Missing tool examples");
            for (var row : new String(input.readAllBytes(), StandardCharsets.UTF_8)
                    .lines()
                    .toList()) {
                if (row.isBlank()) continue;
                String[] f = row.split("\t", -1);
                if (f.length != 4
                        || !f[0].matches("[a-z][a-z0-9_]*")
                        || f[1].isBlank()
                        || f[2].isBlank()
                        || rows.put(f[0], new Example(f[0], f[1], f[2])) != null)
                    throw new IllegalStateException("Invalid tool example row");
                var counts = new HashMap<String, Integer>();
                for (String field : f)
                    for (String term : ToolRouter.words(field)) {
                        if (term.length() <= 48) counts.merge(term, 1, Integer::sum);
                    }
                docs.put(f[0], counts);
                lengths.put(
                        f[0],
                        counts.values().stream().mapToInt(Integer::intValue).sum());
                for (String term : counts.keySet()) frequencies.merge(term, 1, Integer::sum);
            }
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
        double average = lengths.values().stream().mapToInt(i -> i).average().orElseThrow();
        Map<String, List<Hit>> index = new HashMap<>();
        for (var entry : docs.entrySet()) {
            String name = entry.getKey();
            double norm = K1 * (1 - B + B * lengths.get(name) / average);
            entry.getValue().forEach((term, tf) -> {
                double df = frequencies.get(term);
                double idf = Math.log1p((docs.size() - df + .5) / (df + .5));
                index.computeIfAbsent(term, x -> new ArrayList<>())
                        .add(new Hit(name, idf * tf * (K1 + 1) / (tf + norm)));
            });
        }
        index.replaceAll((k, v) -> List.copyOf(v));
        return new Index(Collections.unmodifiableMap(rows), Map.copyOf(index));
    }

    public static Map<String, Example> all() {
        return INDEX.examples;
    }

    static Map<String, Integer> scores(String query, Set<String> allowed, boolean discover) {
        Map<String, Double> sum = new HashMap<>();
        var tokens = ToolRouter.words(query);
        for (String token : tokens) {
            for (var hit : INDEX.terms.getOrDefault(token, List.of()))
                if (allowed.contains(hit.name())) sum.merge(hit.name(), hit.weight(), Double::sum);
        }
        var result = new HashMap<String, Integer>();
        sum.forEach((id, value) -> {
            var example = INDEX.examples.get(id);
            if (query.equals(ToolRouter.normalize(example.zh())) || query.equals(ToolRouter.normalize(example.en())))
                result.put(id, 200);
            // One incidental bigram such as 我回 in 我回家 should not trigger reminder tools.
            else if (value >= (discover || tokens.size() == 1 ? 2.4 : 6.5))
                result.put(id, Math.min(54, (int) Math.round(2.4 * value)));
        });
        return result;
    }

    /** Restrict to current commands and skills first, even when a user asks for an exact ID. */
    public static List<Example> find(String raw, Set<String> allowed, SkillLibrary skills) {
        String q = ToolRouter.normalize(raw);
        Set<String> permitted = new LinkedHashSet<>(INDEX.examples.keySet());
        permitted.retainAll(allowed);
        if (q.isEmpty()) return permitted.stream().map(INDEX.examples::get).toList();
        var scores = scores(q, permitted, true);
        for (Skill skill : skills.all()) {
            boolean exact = skill.name().equals(q) || skill.requires().contains(q);
            boolean related = !exact
                    && skill.keywords().stream().map(ToolRouter::normalize).anyMatch(q::contains);
            if (exact || related)
                for (String name : skill.tools())
                    if (permitted.contains(name)) scores.merge(name, exact ? 1000 : 10, Integer::sum);
        }
        for (String id : permitted) {
            var row = INDEX.examples.get(id);
            if (id.equals(q)) scores.put(id, 5000);
            else if (q.length() >= 2
                    && (id.contains(q)
                            || ToolRouter.normalize(row.zh()).contains(q)
                            || ToolRouter.normalize(row.en()).contains(q))) scores.merge(id, 30, Integer::sum);
        }
        return scores.keySet().stream()
                .sorted(Comparator.<String>comparingInt(scores::get)
                        .reversed()
                        .thenComparing(Comparator.naturalOrder()))
                .map(INDEX.examples::get)
                .toList();
    }
}
