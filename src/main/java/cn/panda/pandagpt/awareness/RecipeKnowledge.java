package cn.panda.pandagpt.awareness;

import java.util.*;
import java.util.function.BooleanSupplier;
import org.bukkit.Material;
import org.bukkit.Server;
import org.bukkit.inventory.*;

/** 主线程构建的合成配方索引；只报告材料是否匹配，不保证一定能合成。 */
public final class RecipeKnowledge {
    public record Entry(ItemStack result, List<RecipeChoice> ingredients, String id, boolean needsTable) {}

    private final List<Entry> entries = new ArrayList<>();
    private final Map<String, List<Entry>> targets = new HashMap<>();
    private final Map<Material, BitSet> candidateIndex = new EnumMap<>(Material.class);
    private final BitSet unfiltered = new BitSet();

    public enum Match {
        READY,
        MISSING,
        UNKNOWN
    }

    /** The cursor addresses the stable sorted index, not a position in a changing player's inventory. */
    public record Page(List<String> matches, int checked, int unresolved, int nextOffset) {}

    public RecipeKnowledge(Server server) {
        var iterator = server.recipeIterator();
        while (iterator.hasNext()) {
            Recipe recipe = iterator.next();
            List<RecipeChoice> choices = new ArrayList<>();
            boolean needsTable = false;
            if (recipe instanceof ShapedRecipe shaped) {
                String[] shape = shaped.getShape();
                needsTable = shape.length > 2 || Arrays.stream(shape).anyMatch(row -> row.length() > 2);
                Map<Character, RecipeChoice> map = shaped.getChoiceMap();
                for (String row : shape)
                    for (char c : row.toCharArray())
                        if (c != ' ') {
                            RecipeChoice choice = map.get(c);
                            if (choice != null) choices.add(choice);
                        }
            } else if (recipe instanceof ShapelessRecipe shapeless) {
                choices.addAll(shapeless.getChoiceList());
                needsTable = choices.size() > 4;
            } else continue;
            if (choices.isEmpty()
                    || choices.size() > 9
                    || choices.stream()
                            .anyMatch(choice -> !(choice instanceof RecipeChoice.MaterialChoice)
                                    && !(choice instanceof RecipeChoice.ExactChoice))) continue;
            String id = recipe instanceof org.bukkit.Keyed keyed
                    ? keyed.getKey().toString()
                    : recipe.getResult().getType().name();
            entries.add(new Entry(recipe.getResult().clone(), List.copyOf(choices), id, needsTable));
        }
        entries.sort(Comparator.comparing(Entry::id));
        for (int i = 0; i < entries.size(); i++) {
            Entry entry = entries.get(i);
            targets.computeIfAbsent(entry.result().getType().name(), key -> new ArrayList<>())
                    .add(entry);
            // A match must satisfy every ingredient. Use the most restrictive material choice
            // to avoid scanning unrelated recipes. Exact/custom predicates still run normally.
            List<Material> required = null;
            for (RecipeChoice ingredient : entry.ingredients()) {
                if (ingredient instanceof RecipeChoice.MaterialChoice choice) {
                    var materials = choice.getChoices();
                    if (!materials.isEmpty() && (required == null || materials.size() < required.size()))
                        required = materials;
                }
            }
            if (required == null) unfiltered.set(i);
            else
                for (Material material : required)
                    candidateIndex
                            .computeIfAbsent(material, ignored -> new BitSet())
                            .set(i);
        }
        targets.replaceAll((key, values) -> List.copyOf(values));
    }

    public List<String> matching(ItemStack[] storage, int limit) {
        return page(storage, limit, 0).matches();
    }

    public Page page(ItemStack[] storage, int limit, int offset) {
        long deadline = System.nanoTime() + 1_000_000;
        return page(storage, limit, offset, () -> System.nanoTime() < deadline);
    }

    Page page(ItemStack[] storage, int limit, int offset, BooleanSupplier permit) {
        if (offset < 0 || offset > entries.size()) throw new IllegalArgumentException("Invalid recipe cursor");
        BitSet candidates = (BitSet) unfiltered.clone();
        for (ItemStack stack : storage) {
            if (stack == null || stack.getAmount() < 1) continue;
            BitSet indexes = candidateIndex.get(stack.getType());
            if (indexes != null) candidates.or(indexes);
        }
        List<String> results = new ArrayList<>();
        int scanned = 0, unresolved = 0;
        int cursor = candidates.nextSetBit(offset);
        while (cursor >= 0 && scanned < 128 && results.size() < limit && permit.getAsBoolean()) {
            Entry entry = entries.get(cursor);
            scanned++;
            Match match = match(entry.ingredients, storage, permit);
            if (match == Match.UNKNOWN) unresolved++;
            if (match == Match.READY) {
                results.add(entry.id + " -> " + entry.result.getType().name() + " x" + entry.result.getAmount()
                        + (entry.needsTable ? " (requires crafting table)" : " (2x2 grid fits)")
                        + "; ingredients=" + entry.ingredients);
            }
            cursor = candidates.nextSetBit(cursor + 1);
        }
        return new Page(List.copyOf(results), scanned, unresolved, cursor);
    }

    public List<Entry> forTarget(String target) {
        return targets.getOrDefault(target, List.of());
    }

    public List<Entry> entries() {
        return List.copyOf(entries);
    }

    public static boolean matches(List<RecipeChoice> choices, ItemStack[] stock) {
        return matches(choices, stock, () -> true);
    }

    public static boolean matches(
            List<RecipeChoice> choices, ItemStack[] stock, java.util.function.BooleanSupplier permit) {
        return match(choices, stock, permit) == Match.READY;
    }

    public static Match match(List<RecipeChoice> choices, ItemStack[] stock, BooleanSupplier permit) {
        int[] counts = new int[stock.length];
        for (int i = 0; i < stock.length; i++) if (stock[i] != null) counts[i] = stock[i].getAmount();
        // 每种材料选择只预计算一次匹配结果；递归分配只使用基本类型数组。
        Map<RecipeChoice, boolean[]> tested = new IdentityHashMap<>();
        List<boolean[]> rows = new ArrayList<>();
        for (RecipeChoice choice : choices) {
            boolean[] row = tested.get(choice);
            if (row == null) {
                row = new boolean[stock.length];
                for (int i = 0; i < stock.length; i++) {
                    if (!permit.getAsBoolean()) return Match.UNKNOWN;
                    if (counts[i] > 0) row[i] = choice.test(stock[i]);
                }
                tested.put(choice, row);
            }
            rows.add(row);
        }
        rows.sort(Comparator.comparingInt(row -> {
            int n = 0;
            for (boolean b : row) if (b) n++;
            return n;
        }));
        return allocate(rows, 0, counts, new int[] {1024}, permit);
    }

    private static Match allocate(
            List<boolean[]> rows, int index, int[] counts, int[] budget, java.util.function.BooleanSupplier permit) {
        if (index == rows.size()) return Match.READY;
        if (--budget[0] < 0 || !permit.getAsBoolean()) return Match.UNKNOWN;
        boolean[] row = rows.get(index);
        for (int i = 0; i < counts.length; i++)
            if (counts[i] > 0 && row[i]) {
                counts[i]--;
                Match match = allocate(rows, index + 1, counts, budget, permit);
                if (match != Match.MISSING) return match;
                counts[i]++;
            }
        return Match.MISSING;
    }
}
