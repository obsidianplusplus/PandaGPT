package cn.panda.pandagpt.agent;

import cn.panda.pandagpt.util.FormatUtil;
import java.util.*;
import java.util.regex.Pattern;

/** Request-scoped facts. The runner owns these until the server callback, never the model. */
public final class TurnEvidence {
    public record Attempt(String tool, ToolResult.State state, long millis) {}

    public record Receipt(String tool, String reference, boolean partial) {}

    private static final Set<String> REFERABLE = Set.of(
            "stack_conflicts",
            "withdraw_plan",
            "armor_kit",
            "quick_refill",
            "recent_unlocks",
            "advancement_tree",
            "locate_stack",
            "merge_stacks",
            "supply_checklist",
            "find_enchantment",
            "compare_gear",
            "mending_queue",
            "hotbar_plan",
            "potion_stock",
            "choose_food",
            "travel_waypoints",
            "circle_plan",
            "dome_layers",
            "excellent_currencies",
            "mmoitems_equipment",
            "mythicmobs_nearby",
            "expedition_check",
            "food_supply",
            "gear_durability",
            "portal_coordinates",
            "route_vector",
            "building_materials",
            "batch_budget",
            "storage_capacity",
            "gathering_budget",
            "smelting_budget",
            "list_places",
            "locate_place",
            "find_recipes",
            "craftable_now",
            "inspect_target",
            "focus_object",
            "search_scene",
            "inspect_pixel",
            "measure_scene",
            "compare_scene",
            "nearby_entities",
            "villager_trades",
            "list_reminders",
            "essentials_homes",
            "citizens_nearby",
            "advancement_progress",
            "inspect_item",
            "goal_status",
            "look",
            "last_death",
            "preview_structure");
    private final List<Attempt> attempts = new ArrayList<>();
    private final List<Receipt> receipts = new ArrayList<>();
    private final LinkedHashMap<String, String> references = new LinkedHashMap<>();
    private final Set<String> successes = new LinkedHashSet<>();
    private final Set<String> verifiedReads = new HashSet<>();
    private int declared;
    private long declarationChars;

    public void declarations(int count, long chars) {
        declared = Math.max(declared, count);
        declarationChars = Math.max(declarationChars, chars);
    }

    public String metrics() {
        return "peak_tools=" + declared + " declaration_chars=" + declarationChars + " attempts=" + attempts.size()
                + " commits=" + receipts.size();
    }

    public void record(String name, ToolResult result, long millis) {
        attempts.add(new Attempt(name, result.state(), millis));
        if (result.changed())
            receipts.add(new Receipt(
                    name, FormatUtil.truncate(result.reference(), 100), result.state() == ToolResult.State.PARTIAL));
        if (result.state() == ToolResult.State.ERROR || result.state() == ToolResult.State.PARTIAL) return;
        successes.add(name);
        // Optional-material calculators can give pure geometry/ratio results without checking inventory.
        boolean checked = switch (name) {
            case "building_materials", "batch_budget" -> result.content().contains(" carried=");
            case "worldedit_materials" -> result.content().contains("\"stock_by_material\"");
            default -> true;
        };
        if (checked) verifiedReads.add(name);
        if (REFERABLE.contains(name)) {
            String content = result.content();
            // Keep whole candidate rows. Never use a clipped row or import an image as text.
            if (content.length() > 640) {
                int end = content.lastIndexOf('\n', 610);
                if (end <= 0) return;
                content = content.substring(0, end) + "\n[more omitted]";
            }
            references.put(name, content);
            while (references.size() > 3)
                references.remove(references.keySet().iterator().next());
        }
    }

    public List<Attempt> attempts() {
        return List.copyOf(attempts);
    }

    public List<Receipt> receipts() {
        return List.copyOf(receipts);
    }

    public Map<String, String> references() {
        return new LinkedHashMap<>(references);
    }

    public Set<String> successful() {
        return Set.copyOf(successes);
    }

    // A claim check is a last line of defence, not a parser for deciding which actions to execute.
    private record Claim(Pattern said, Set<String> tools) {}

    private static Claim claim(String expression, String... tools) {
        return new Claim(Pattern.compile(expression, Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE), Set.of(tools));
    }

    private static final String DONE = "(?:已经|已經|已|帮你|幫你|替你|成功).{0,14}";
    private static final List<Claim> CLAIMS = List.of(
            claim(DONE + "(?:取消|删除|移除).{0,8}提醒|reminder.{0,20}cancelled|cancelled.{0,20}reminder", "cancel_reminder"),
            claim(
                    DONE
                            + "(?:设置|添加|设好|创建|安排|設定|建立|定好|加好).{0,14}提醒|提醒.{0,12}(?:设好|设置好|安排好|设置成功)|(?:我会|我會|到时|到時|分钟后|分鐘後|届时).{0,15}提醒你|(?:i['’]ll|i will) remind you|(?:i['’]ve|i have|i|we) (?:set|created|scheduled|added).{0,20}reminder|reminder.{0,12}(?:is set|has been set|set for|created|scheduled)",
                    "set_reminder"),
            claim(
                    DONE
                            + "(?:记住|記住|记下|記下|记好|保存|存好|存下)|(?:我|已经)?记住了|记下了|记好了|(?:i['’]ll remember|i['’]ve (?:saved|remembered|noted)|saved your)",
                    "remember_place",
                    "remember_game_memory",
                    "add_note"),
            claim(
                    DONE
                            + "(?:启动|开启|开始|打开|開啟).{0,8}(?:导航|带路|導航)|导航已(?:开始|开启)|guidance (?:started|active)|started (?:navigation|guidance)",
                    "guide_to"),
            claim(
                    DONE + "(?:设定|设置|开始|开启|添加).{0,12}(?:目标|追踪|跟踪)|(?:目标|追踪)已(?:开启|设置|开始)|goal (?:set|updated)",
                    "set_goal"),
            claim(DONE + "(?:停止|关闭|取消|结束).{0,10}(?:带路|导航)|navigation (?:stopped|cancelled)", "stop_guidance"),
            claim(DONE + "(?:停止|关闭|取消|结束|清除).{0,10}(?:追踪|目标|跟踪)|goal (?:cancelled|cleared)", "clear_goal"),
            claim(DONE + "(?:停止|关闭|取消|结束).{0,10}(?:复查|跟进|计划)|(?:plan|follow.up) (?:stopped|cancelled)", "stop_plan"),
            claim(DONE + "(?:更新|创建|建立).{0,6}计划|plan (?:created|updated)", "update_plan"),
            claim(DONE + "(?:清除|取消|关闭).{0,8}预览|preview (?:cleared|cancelled)", "clear_preview"),
            claim(DONE + "(?:开启|设置|切换|进入|关闭).{0,8}(?:安静模式|主动辅助)|quiet mode (?:enabled|disabled)", "set_assistance"),
            claim(
                    DONE + "(?:安排|设置).{0,10}复查|我会.{0,12}(?:复查|跟进|盯着)|(?:i['’]ll|i will) (?:check back|follow up)",
                    "schedule_follow_up",
                    "set_goal"),
            claim(
                    DONE
                            + "(?:执行了?|派发|提交).{0,12}(?:命令|指令|/)|(?:命令|指令).{0,5}已(?:执行|派发|提交)|(?:dispatched|executed) (?:the |your )?command",
                    "respond_to_pending_action"),
            claim(DONE + "(?:放置|生成|搭建|显示).{0,8}预览|预览已(?:创建|显示|生成)|preview (?:shown|created)", "preview_structure"),
            claim(DONE + "(?:清空|忘掉|清除).{0,8}(?:对话|聊天|历史)|(?:聊天|对话)已清空|history cleared", "forget_conversation"),
            claim(
                    DONE + "(?:删除|忘掉|移除).{0,8}(?:笔记|记忆|地点)|(?:note|memory|place) (?:deleted|forgotten)",
                    "forget_game_memory",
                    "forget_place",
                    "remove_note"));
    private static final Pattern NEGATED = Pattern.compile(
            "没有|没能|未能|尚未|无法|不能|不要|并未|并没有|还没|不曾|\\b(?:not|cannot|couldn['’]t|didn['’]t|haven['’]t|won['’]t)\\b",
            Pattern.CASE_INSENSITIVE);

    public boolean unsupported(String answer) {
        for (String sentence : answer.split("[。！？!?\n；;，,]")) {
            if (NEGATED.matcher(sentence).find()) continue;
            for (var claim : CLAIMS) {
                if (!claim.said.matcher(sentence).find()) continue;
                boolean verified = receipts.stream()
                        .anyMatch(r -> !r.partial
                                && claim.tools.contains(r.tool)
                                && (!r.tool.equals("respond_to_pending_action") || !r.reference.isBlank()));
                if (!verified
                        && !(claim.tools.contains("forget_conversation") && successes.contains("forget_conversation")))
                    return true;
            }
        }
        return false;
    }

    private static Claim visual(String pattern, String... base) {
        var readers = new HashSet<>(cn.panda.pandagpt.agent.tools.SightTools.NAMES);
        readers.addAll(List.of(base));
        return claim(pattern, readers.toArray(String[]::new));
    }

    private static final List<Claim> LIVE = List.of(
            claim(
                    "(?:我的?|现在|当前).{0,5}(?:背包|装备|身上|这身|包里)|my (?:inventory|gear|equipment)",
                    "get_player_status",
                    "craftable_now",
                    "find_recipes",
                    "expedition_check",
                    "food_supply",
                    "gear_durability",
                    "building_materials",
                    "smelting_budget",
                    "batch_budget",
                    "storage_capacity",
                    "gathering_budget",
                    "inspect_item",
                    "locate_stack",
                    "pickup_capacity",
                    "merge_stacks",
                    "hotbar_plan",
                    "supply_checklist",
                    "compare_gear",
                    "enchant_compatibility",
                    "find_enchantment",
                    "mending_queue",
                    "ranged_readiness",
                    "defense_profile",
                    "attack_readiness",
                    "item_cooldowns",
                    "flight_supplies",
                    "potion_stock",
                    "choose_food",
                    "mmoitems_item",
                    "mmoitems_equipment",
                    "itemsadder_item",
                    "oraxen_item",
                    "pack_density",
                    "stack_conflicts",
                    "withdraw_plan",
                    "quick_refill",
                    "cargo_sort",
                    "bundle_manifest",
                    "box_manifest",
                    "palette_coverage",
                    "beacon_base",
                    "conduit_frame",
                    "library_budget",
                    "brewing_charge",
                    "portal_supply",
                    "eye_supply",
                    "armor_kit",
                    "lifesaver_stock",
                    "mining_component",
                    "weapon_traits",
                    "guard_rules",
                    "equip_fit",
                    "repair_inputs",
                    "modifier_list",
                    "enchant_profile",
                    "consume_profile",
                    "banner_design",
                    "armor_trims",
                    "pot_motifs",
                    "book_copy",
                    "model_layers",
                    "firework_palette",
                    "map_copies",
                    "disc_library",
                    "worldedit_materials"),
            claim(
                    "我.{0,6}(?:还有多少钱|有多少钱|余额|存款)|my balance",
                    "economy_balance",
                    "playerpoints_balance",
                    "playerpoints_budget",
                    "excellent_balance"),
            claim("我(?:的)?(?:现在|还)?有多少点券|my playerpoints balance", "playerpoints_balance", "playerpoints_budget"),
            visual(
                    "左边那个|右边那个|我面前|我眼前|我的准星|我视野里|画面左|画面右|what am i looking at",
                    "look",
                    "inspect_target",
                    "focus_object",
                    "inspect_pixel",
                    "search_scene",
                    "measure_scene",
                    "compare_scene"),
            claim("我.{0,6}(?:有哪些|还有什么|有几个)提醒|my reminders", "list_reminders"));

    public boolean missingRead(String question, Set<String> available) {
        if (question == null || question.isBlank()) return false;
        for (var expected : LIVE) {
            if (expected.said.matcher(question).find()
                    && !Collections.disjoint(available, expected.tools)
                    && Collections.disjoint(verifiedReads, expected.tools)) return true;
        }
        return false;
    }
}
