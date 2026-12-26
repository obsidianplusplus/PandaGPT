package cn.panda.pandagpt.agent;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.*;
import java.util.*;

/** Old unmodified copies of bundled files should not freeze the running prompt version. */
public final class BundledDefaults {
    private BundledDefaults() {}

    private static final Map<String, Set<String>> OLD = old();

    private static Map<String, Set<String>> old() {
        Map<String, Set<String>> defaults = new HashMap<>();
        for (var file : List.of("/defaults-3.2.0.txt", "/defaults-3.4.0.txt"))
            try (var input = BundledDefaults.class.getResourceAsStream(file)) {
                if (input != null)
                    for (var line : new String(input.readAllBytes(), StandardCharsets.UTF_8)
                            .lines()
                            .toList()) {
                        String[] fields = line.split(" ", 2);
                        if (fields.length == 2)
                            defaults.computeIfAbsent(fields[1], ignored -> new HashSet<>())
                                    .add(fields[0]);
                    }
            } catch (IOException ignored) {
                /* Missing index: preserve all server overrides. */
            }
        return Map.copyOf(defaults);
    }

    public static boolean legacy(String path, String text) {
        if (!OLD.containsKey(path)) return false;
        try {
            var bytes = text.replace("\r\n", "\n").getBytes(StandardCharsets.UTF_8);
            return OLD.get(path)
                    .contains(HexFormat.of()
                            .formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    public static String compare(Path folder) throws IOException {
        List<String> upgraded = new ArrayList<>(), custom = new ArrayList<>();
        for (String path : OLD.keySet()) {
            var file = folder.resolve(path);
            if (!Files.isRegularFile(file) || Files.size(file) > 32768) continue;
            try (var in = BundledDefaults.class.getResourceAsStream("/" + path)) {
                if (in == null) continue;
                var text = Files.readString(file).replace("\r\n", "\n");
                if (!text.equals(new String(in.readAllBytes(), StandardCharsets.UTF_8).replace("\r\n", "\n")))
                    (legacy(path, text) ? upgraded : custom).add(path);
            }
        }
        Collections.sort(custom);
        return "bundled_updates=" + upgraded.size() + " custom_templates=" + custom;
    }
}
