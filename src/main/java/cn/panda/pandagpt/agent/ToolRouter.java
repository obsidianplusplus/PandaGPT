package cn.panda.pandagpt.agent;

import cn.panda.pandagpt.ai.Message;
import com.google.gson.JsonObject;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Per-turn tool discovery, used only on the model worker. The caller supplies the complete
 * permission-filtered registry. Ranking changes which schemas are sent, never authorization.
 * All available skills remain discoverable even when no local term matches the request.
 */
public final class ToolRouter {
    private static final String SEARCH = "find_tools";
    private static final int INITIAL_LIMIT = 12;
    private static final int SEARCH_LIMIT = 6;
    private static final List<String> BASE =
            List.of("respond_to_pending_action", "stay_silent", "get_player_status", "search_server_knowledge");
    private static final List<String> FALLBACK =
            List.of("recall_game_memory", "list_places", "inspect_target", "world_conditions", "find_recipes");
    private static final Pattern SEPARATORS = Pattern.compile("[^\\p{L}\\p{M}\\p{N}]+");
    private static final Set<String> STOP = Set.of(
            "the", "a", "an", "is", "in", "it", "of", "me", "my", "to", "this", "that", "i", "are", "and", "for", "on",
            "can", "you", "do", "what", "please", "player", "when", "from", "only", "with", "if", "at", "or", "has",
            "have", "use", "should", "be", "how");

    private final SkillLibrary skills;
    private final Map<String, AgentTool> allowed;
    private final Set<String> selected = new LinkedHashSet<>();
    private final Map<String, Set<String>> terms = new HashMap<>();
    private final Map<String, List<String>> groups = new HashMap<>();
    private final List<Hint> localHints = new ArrayList<>();
    private final Map<String, List<String>> guides = new LinkedHashMap<>();
    private static final Pattern FUNCTION = Pattern.compile("[a-z][a-z0-9_]*");

    public ToolRouter(SkillLibrary skills, Map<String, AgentTool> available, List<Message> messages, String context) {
        this.skills = skills;
        allowed = new LinkedHashMap<>(available);
        for (Skill skill : skills.all()) {
            List<String> names =
                    skill.tools().stream().filter(allowed::containsKey).toList();
            if (skill.tools().isEmpty()) {
                // A guide may mention several existing tools. Only reference functions this player already has.
                var related = FUNCTION.matcher(skills.instructions(skill, allowed.keySet()))
                        .results()
                        .map(java.util.regex.MatchResult::group)
                        .filter(allowed::containsKey)
                        .distinct()
                        .limit(SEARCH_LIMIT)
                        .toList();
                var cues = skill.keywords().stream().map(ToolRouter::normalize).toList();
                guides.put(skill.name(), cues);
                groups.put(skill.name(), related);
                if (!cues.isEmpty()) localHints.add(new Hint(related, cues));
                continue;
            }
            if (names.isEmpty()) continue;
            groups.put(skill.name(), names);
            if (!skill.keywords().isEmpty()) {
                localHints.add(new Hint(
                        names,
                        skill.keywords().stream().map(ToolRouter::normalize).toList()));
            }
            // Core tools do unrelated jobs, so only match those by their own names/descriptions.
            if (!skill.always()) {
                Set<String> cues = skills.vocabulary(skill.name() + " " + skill.description());
                for (String name : names)
                    terms.computeIfAbsent(name, k -> new LinkedHashSet<>()).addAll(cues);
            }
        }
        allowed.forEach((name, tool) -> terms.computeIfAbsent(name, k -> new LinkedHashSet<>())
                .addAll(skills.vocabulary(name + " " + tool.description())));
        if (allowed.size() <= INITIAL_LIMIT) {
            selected.addAll(allowed.keySet());
            return;
        }
        for (String name : BASE) if (allowed.containsKey(name)) selected.add(name);
        String current = "";
        String previous = "";
        for (Message message : messages) {
            if (message.role().equals("user") && message.image() == null) {
                previous = current;
                current = message.content();
            }
        }
        Map<String, Integer> ranking = new HashMap<>();
        score(ranking, current, 5);
        // A short follow-up often omits the entity, earlier tool or even the task verb.
        if (current.length() <= 80 && !previous.isBlank()) score(ranking, previous, 1);
        if (context != null && !context.isBlank()) {
            // Previous function IDs are evidence for that exact function, not free text.
            // Splitting "update_plan" into "update" and "plan" would re-open the whole planning skill.
            var objective = new StringBuilder();
            for (String word : context.split("\\s+")) {
                if (word.contains("_") && FUNCTION.matcher(word).matches()) {
                    if (allowed.containsKey(word)) ranking.merge(word, 80, Integer::sum);
                } else objective.append(word).append(' ');
            }
            if (!objective.isEmpty()) score(ranking, objective.toString(), 2);
        }
        // With a strong match, discard isolated incidental words from unrelated descriptions.
        // Keyword-free queries still get the complete free-text ranking and tool discovery.
        int floor = ranking.values().stream().anyMatch(points -> points >= 80) ? 12 : 1;
        ranked(ranking).stream()
                .filter(name -> ranking.get(name) >= floor)
                .limit(INITIAL_LIMIT - selected.size())
                .forEach(selected::add);
        if (ranking.isEmpty()) FALLBACK.stream().filter(allowed::containsKey).forEach(selected::add);
    }

    /**
     * A loaded group expands the next request, including later forced-final steps.
     * Keeping earlier declarations avoids invalidating providers' historical function calls.
     */
    public List<JsonObject> declarations() {
        List<JsonObject> declarations = new ArrayList<>();
        var load = AgentRunner.loadSkillDeclaration();
        load.addProperty("description", "Read a catalogue skill and expose its permitted tools on the next step.");
        declarations.add(load);
        var search = new JsonObject();
        search.addProperty("name", SEARCH);
        search.addProperty(
                "description",
                "Discover more tools available to this player by task, skill or function name. "
                        + "Use if a needed function is missing. Matches are enabled for the next step.");
        search.add(
                "parameters",
                Schema.object(Schema.string("query", "Short task, skill or tool name (max 200 characters)", true)));
        declarations.add(search);
        for (String name : selected) declarations.add(allowed.get(name).declaration());
        return declarations;
    }

    /** Return a local discovery result, or null to continue with the caller's full permission checks. */
    public ToolResult route(String name, JsonObject args) {
        if (AgentRunner.LOAD_SKILL.equals(name)) {
            String key = argument(args, "name");
            Skill skill = skills.get(key);
            if (skill == null || !SkillLibrary.visible(skill, allowed.keySet())) {
                return ToolResult.error(
                        "Skill unavailable. Choose a listed skill or search available tools with find_tools.");
            }
            selected.addAll(groups.getOrDefault(key, List.of()));
            return ToolResult.ok(skills.instructions(skill, allowed.keySet()));
        }
        if (SEARCH.equals(name)) {
            String query = argument(args, "query");
            if (query.isBlank() || query.length() > 200) {
                return ToolResult.error("Use a task, skill or tool name up to 200 characters.");
            }
            Map<String, Integer> ranking = new HashMap<>();
            score(ranking, query, 1);
            List<String> matches = ranked(ranking).stream().limit(SEARCH_LIMIT).toList();
            String normalized = normalize(query);
            List<String> suggestions = guides.containsKey(normalized)
                    ? List.of(normalized)
                    : guides.entrySet().stream()
                            .filter(e -> e.getKey().equals(normalized)
                                    || e.getValue().stream().anyMatch(normalized::contains))
                            .map(Map.Entry::getKey)
                            .limit(2)
                            .toList();
            if (matches.isEmpty() && !suggestions.isEmpty())
                return ToolResult.ok("Read the guide with load_skill: " + String.join(", ", suggestions));
            if (matches.isEmpty()) {
                return ToolResult.ok("No close matches. Try an exact tool name from this authorized list: "
                        + String.join(", ", allowed.keySet()));
            }
            selected.addAll(matches);
            return ToolResult.ok("Available next step: " + String.join(", ", matches)
                    + (suggestions.isEmpty()
                            ? ""
                            : "\nRelated guides via load_skill: " + String.join(", ", suggestions)));
        }
        if (allowed.containsKey(name)) selected.add(name);
        return null;
    }

    // Once a scene exists the model can work with it directly, without an extra discovery request.
    void openScene() {
        for (String name : List.of("search_scene", "inspect_pixel", "measure_scene", "compare_scene", "focus_object"))
            if (allowed.containsKey(name)) selected.add(name);
    }

    private int relatedCount;

    // Promote a few relevant schemas for this turn only. This never runs the related tools.
    void afterRead(String name) {
        afterRead(name, "");
    }

    // A typed first-hit material comes from the server. Model text is never parsed as a follow-up command.
    private static List<String> closeup(String material) {
        if (material == null || material.isBlank()) return List.of();
        return switch (material) {
            case "HOPPER" -> List.of("hopper_flow", "sorter_threshold");
            case "REPEATER" -> List.of("repeater_state", "repeater_delay");
            case "COMPARATOR" -> List.of("comparator_mode", "comparator_output", "container_signal");
            case "REDSTONE_WIRE" -> List.of("wire_topology", "signal_reach");
            case "DISPENSER", "DROPPER" -> List.of("dispenser_pulse");
            case "CRAFTING_TABLE" -> List.of("craftable_now", "find_recipes");
            case "FARMLAND" -> List.of("soil_moisture", "irrigation_grid");
            case "CARROTS", "BEETROOTS", "WHEAT", "POTATOES", "NETHER_WART", "COCOA", "SWEET_BERRY_BUSH" ->
                List.of("crop_stage", "farm_limits");
            case "BEEHIVE", "BEE_NEST" -> List.of("hive_harvest");
            case "TRIAL_SPAWNER" -> List.of("trial_phase");
            case "VAULT" -> List.of("vault_key_match");
            case "RESPAWN_ANCHOR" -> List.of("anchor_fuel");
            case "CHISELED_BOOKSHELF" -> List.of("shelf_spaces");
            case "BREWING_STAND" -> List.of("brewing_slots", "brewing_charge");
            case "PISTON", "STICKY_PISTON" -> List.of("piston_state", "push_reaction");
            case "TURTLE_EGG", "SNIFFER_EGG" -> List.of("egg_hatch");
            case "DRIED_GHAST" -> List.of("ghast_hydration");
            case "SEA_PICKLE" -> List.of("pickle_light");
            case "CRAFTER" -> List.of("crafter_cycle");
            case "DAYLIGHT_DETECTOR" -> List.of("detector_output");
            case "TRIPWIRE" -> List.of("tripwire_alarm");
            case "RAIL", "ACTIVATOR_RAIL", "POWERED_RAIL", "DETECTOR_RAIL" -> List.of("rail_junction");
            case "SNOW" -> List.of("snow_depth");
            case "END_PORTAL_FRAME" -> List.of("frame_eye", "eye_supply");
            case "SUSPICIOUS_SAND", "SUSPICIOUS_GRAVEL" -> List.of("brush_progress");
            case "CAMPFIRE", "SOUL_CAMPFIRE" -> List.of("campfire_smoke");
            case "CAKE" -> List.of("cake_portions");
            case "COPPER_BULB" -> List.of("bulb_latch");
            case "CANDLE" -> List.of("candle_cluster");
            case "LECTERN" -> List.of("lectern_readout");
            case "BELL" -> List.of("bell_mount");
            case "BEACON" -> List.of("beacon_base");
            case "CONDUIT" -> List.of("conduit_frame");
            case "ENCHANTING_TABLE" -> List.of("library_budget", "enchant_profile");
            case "COMPOSTER" -> List.of("compost_stage");
            case "SCAFFOLDING" -> List.of("scaffold_reach");
            case "SCULK_SHRIEKER" -> List.of("shrieker_risk", "warden_alarm");
            case "SCULK_SENSOR", "CALIBRATED_SCULK_SENSOR" -> List.of("sensor_phase");
            case "WATER", "LAVA" -> List.of("water_state");
            default -> {
                if (material.endsWith("_SAPLING")) yield List.of("sapling_stage");
                if (material.endsWith("_WALL")) yield List.of("wall_posts");
                if (material.endsWith("_CANDLE")) yield List.of("candle_cluster");
                if (material.endsWith("_COPPER_BULB")) yield List.of("bulb_latch");
                if (material.endsWith("_STAIRS")) yield List.of("stair_joint");
                if (material.endsWith("_SLAB")) yield List.of("slab_pair");
                if (material.endsWith("_DOOR")) yield List.of("door_hinge");
                if (material.endsWith("_LEAVES")) yield List.of("leaf_decay");
                if (material.endsWith("_BED")) yield List.of("bed_safety");
                yield List.of("mining_fit", "block_lighting");
            }
        };
    }

    void afterRead(String name, String reference) {
        if (name.equals("look")) {
            openScene();
            return;
        }
        List<String> next = switch (name) {
            case "inspect_target" -> closeup(reference);
            case "locate_stack" -> List.of("pickup_capacity", "merge_stacks", "supply_checklist", "withdraw_plan");
            case "pack_density", "stack_conflicts" -> List.of("merge_stacks", "cargo_sort", "quick_refill");
            case "box_manifest", "bundle_manifest" -> List.of("supply_checklist", "nested_cargo");
            case "weapon_traits", "mining_component" -> List.of("compare_gear", "repair_inputs", "modifier_list");
            case "wire_topology" -> List.of("signal_reach", "repeater_delay");
            case "hopper_flow" -> List.of("sorter_threshold", "line_bottleneck");
            case "unit_offer" -> List.of("mixed_offer", "commission_quote");
            case "plot_chunks" -> List.of("grid_snap", "bridge_piers");
            case "travel_waypoints" -> List.of("round_trip_time", "laser_angles");
            case "mob_focus" -> List.of("mob_vitals", "defense_profile");
            case "soil_moisture" -> List.of("irrigation_grid", "farm_limits");
            case "trial_phase" -> List.of("lifesaver_stock", "armor_kit");
            case "gear_durability" -> List.of("mending_queue", "compare_gear");
            case "compare_gear" -> List.of("enchant_compatibility", "defense_profile");
            case "playerpoints_balance" -> List.of("playerpoints_budget");
            case "excellent_currencies" -> List.of("excellent_balance", "excellent_exchange_quote");
            case "worldedit_selection" -> List.of("worldedit_materials");
            case "via_client" -> List.of("via_versions", "protocol_diagnostics");
            case "dimension_traits" -> List.of("altitude_range", "daylight_window");
            case "route_vector" -> List.of("travel_waypoints", "border_clearance");
            case "signal_reach" -> List.of("repeater_delay", "comparator_output");
            case "food_supply" -> List.of("choose_food");
            case "superior_island" -> List.of("superior_limits");
            default -> List.of();
        };
        for (String tool : next)
            if (relatedCount < SEARCH_LIMIT && allowed.containsKey(tool) && selected.add(tool)) relatedCount++;
    }

    private static String argument(JsonObject args, String field) {
        return args.has(field)
                        && args.get(field).isJsonPrimitive()
                        && args.getAsJsonPrimitive(field).isString()
                ? args.get(field).getAsString().strip().toLowerCase(Locale.ROOT)
                : "";
    }

    private List<String> ranked(Map<String, Integer> scores) {
        return scores.keySet().stream()
                .sorted(Comparator.<String>comparingInt(scores::get)
                        .reversed()
                        .thenComparing(Comparator.naturalOrder()))
                .toList();
    }

    // Every source contributes a score. There is no first-match intent or single-skill gate.
    private void score(Map<String, Integer> ranking, String source, int weight) {
        String query = normalize(source);
        Set<String> tokens = words(query);
        ToolExamples.scores(query, allowed.keySet(), false)
                .forEach((name, score) -> ranking.merge(name, score * weight, Integer::sum));
        if (allowed.containsKey(query)) ranking.merge(query, 500 * weight, Integer::sum);
        if (groups.containsKey(query)) add(ranking, groups.get(query), 200 * weight);
        for (Hint hint : localHints) {
            if (hint.terms.stream().anyMatch(query::contains)) add(ranking, hint.tools, 32 * weight);
        }
        for (var entry : terms.entrySet()) {
            String name = entry.getKey();
            int score = query.contains(name) ? 40 : 0;
            for (String word : entry.getValue()) {
                if (tokens.contains(word)) score += 2;
            }
            if (score > 0) ranking.merge(name, Math.min(60, score) * weight, Integer::sum);
        }
        for (Hint hint : HINTS) {
            for (String term : hint.terms) {
                if (tokens.contains(term) || (nonLatin(term) && query.contains(term))) {
                    add(ranking, hint.tools, 16 * weight);
                    break;
                }
            }
        }
    }

    private void add(Map<String, Integer> scores, Collection<String> names, int value) {
        for (String name : names) if (allowed.containsKey(name)) scores.merge(name, value, Integer::sum);
    }

    static String normalize(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFKC)
                .toLowerCase(Locale.ROOT)
                .strip();
    }

    private static boolean nonLatin(String term) {
        return term.charAt(0) > 127;
    }

    static Set<String> words(String text) {
        Set<String> out = new LinkedHashSet<>();
        for (String term : SEPARATORS.split(normalize(text))) {
            if (term.length() < 2 || STOP.contains(term)) continue;
            out.add(term);
            if (nonLatin(term)) {
                int[] points = term.codePoints().toArray();
                for (int i = 1; i < points.length; i++) out.add(new String(points, i - 1, 2));
            }
        }
        return out;
    }

    /** Cross-skill associations supplement arbitrary server skill descriptions and tool names.
     * These are retrieval hints only. The model still decides whether to act, ask or answer. */
    private record Hint(List<String> tools, List<String> terms) {
        Hint(String tools, String terms) {
            this(List.of(tools.split(" ")), List.of(terms.split(" ")));
        }
    }

    private static final List<Hint> HINTS = List.of(
            new Hint(
                    "expedition_check get_player_status gear_durability food_supply",
                    "远征 出发 下界 地狱 末地 末路之地 末影龙 海底 潜水 深海 挖矿 下矿 我这身 expedition nether ocean mining adventure 準備 遠征"),
            new Hint("gear_durability inspect_item", "耐久 快坏 快碎 修理 修复 修补 还能用 durability repairs repair damage"),
            new Hint("food_supply get_player_status", "吃的 食物 口粮 粮食 伙食 吃啥 干粮 補給 食糧 food supplies edible hunger"),
            new Hint("portal_coordinates route_vector", "地狱门 下界门 传送门 傳送門 主世界 换算 折算 坐标转换 地獄門 portal portals overworld"),
            new Hint("route_vector locate_place", "距离 朝向 方位 高差 多远 幾格 几格 方向 distance bearing vector"),
            new Hint(
                    "building_materials preview_structure",
                    "围墙 空心 地板 墙面 地基 长方体 屋顶 需要几块 用多少 多少方块 多少块 围栏 造价 建材 材料清单 墻 地磚 floor walls hollow dimensions volume"),
            new Hint(
                    "batch_budget gathering_budget",
                    "批量 组材料 批次 交易几次 几批 几趟 几轮 多少次 收集 采集 刷多久 攒够 还要多久 batch rounds gathering harvest cost"),
            new Hint(
                    "storage_capacity",
                    "几组 多少组 几箱 多少箱 箱子够 堆叠 存得下 装得下 存储 仓库 潜影盒 格子 几格背包 stack stacks storage slots chest chests shulker"),
            new Hint("smelting_budget", "烧制 烧完 要烧 烤熟 炼铁 冶炼 煤炭 燃料 熔炉 燒 燃燒 smelting smelt coal fuel furnace"),
            new Hint(
                    "guide_to list_places locate_place stop_guidance",
                    "回家 带我 带路 怎麼走 怎么走 迷路 导航 導航 去哪 找路 领路 路线 home guide lost route directions casa maison zuhause домой 家に 道案内 집으로 منزل घर"),
            new Hint(
                    "remember_place list_places locate_place",
                    "记住这里 记住这儿 标记 記住這裡 设家 基地 地点 记住我指 记下这里 记成 记为 营地 坐标 存个点 记个点 定位点 我这儿 存一下这里 当前位置 标个点 标一下 記成 記為 營地 座標 mark base landmark campsite waypoint"),
            new Hint(
                    "essentials_homes essentials_warps propose_command list_server_commands",
                    "传送 傳送 设家 teleport warp tp spawn"),
            new Hint("essentials_homes", "回家 home 家里"),
            new Hint("propose_command list_server_commands", "命令 指令 执行 執行 command execute run"),
            new Hint(
                    "look focus_object recall_surroundings inspect_target",
                    "这个 這個 那个 左边 右边 前面 眼前 面前 指着 准星 朝着 看看 哪里亮 looking pointing facing left right crosshair 見て 前の 시야 mira regarde"),
            new Hint(
                    "look search_scene",
                    "画面 屏幕 眼前 视野 视线 视角 视觉 放大 拉近 远处 景深 看得见 扫视 掃視 掃描 視野 鏡頭 畫面 zoom visible lens view visión vue 視界 시야"),
            new Hint("look inspect_pixel search_scene", "左上 右上 左下 右下 中间 正中 像素 角落 pixel corner middle"),
            new Hint("look measure_scene search_scene", "相距 相隔 隔了几格 之间多远 中间隔 距离多远 测距 量一下 apart separation measure"),
            new Hint("look compare_scene", "前后对比 对比一下 上一帧 刚才相比 刚才比 哪变 哪些变化 哪儿变 有什么变化 畫面變 changed compare changes"),
            new Hint("remember_place", "那个箱子 这个方块 标记方块 這個方塊"),
            new Hint("inspect_target", "指着 准星 指向 瞄着 瞄准 crosshair pointing"),
            new Hint("look focus_object", "左边 右边 左邊 右邊 四周 之间 左侧 右侧 旁边 哪个 left right between scene"),
            new Hint("remember_place inspect_target look", "记住我指 标记方块 记下那个"),
            new Hint(
                    "inspect_item get_player_status find_recipes craftable_now",
                    "装备 裝備 背包 材料 下界 够吗 够不够 还差 缺啥 我这身 inventory materials gear nether missing mochila inventaire inventar инвентарь 持ち物 인벤토리"),
            new Hint(
                    "find_recipes craftable_now",
                    "合成 制作 怎么做 咋做 能做 想做 造一 鎬 铁镐 钻石镐 工作台 craft crafting recipe recipes make fabriquer 作り レシピ 合成表 제작 receta rezept рецепт"),
            new Hint(
                    "set_goal clear_goal goal_status update_plan schedule_follow_up",
                    "目标 进度 盯着 凑齐 挖矿 搞一把 想要 想做 追踪 跟踪 goal track mining progress"),
            new Hint(
                    "runtime_status update_plan schedule_follow_up stop_plan",
                    "计划 跟进 继续 下次 再看 不用盯 别管了 算了 停止 follow plan continue stop resume"),
            new Hint(
                    "set_reminder list_reminders cancel_reminder",
                    "提醒 叫我 叫醒 知会 通知 分钟 分鐘 明天 闹钟 天黑 到点 remind reminder reminders minutes remindme rappel erinner recuérdame avise напомни リマインド 알려 ذكرني याद"),
            new Hint(
                    "add_note list_notes remove_note remember_game_memory recall_game_memory",
                    "记住 記住 记下 记得 记笔记 待办 偏好 喜欢 备忘 偏爱 remember notes note prefer record 覚えて 기억 recuerda merk"),
            new Hint(
                    "forget_conversation forget_place remove_note forget_game_memory recall_game_memory list_places list_notes",
                    "清空 忘记 忘掉 删除 遗忘 取消记录 forget delete erase clear"),
            new Hint("recall_game_memory distill_memory", "上次 以前 记忆 过去 经历 回忆 整理 memory memories previously"),
            new Hint(
                    "last_death guide_to recall_game_memory",
                    "死亡 死了 死在 掉落 尸体 复活 死掉 挂了 掉的东西 died death drops loot corpse muerto mort tod"),
            new Hint(
                    "world_conditions nearby_entities inspect_item recall_surroundings",
                    "危险 安全 附近 周围 身边 天气 天黑 生物 怪物 safe mobs nearby danger weather"),
            new Hint("stop_plan clear_goal goal_status", "不用盯 不用再盯 不用管了 别盯了 不用跟进 停止追踪 取消追踪"),
            new Hint("set_assistance", "安静 打扰 闭嘴 恢复提醒 quiet silence mute"),
            new Hint("preview_structure clear_preview", "设计 预览 建造 搭建 房子 小屋 木屋 盖个 build design preview house"),
            new Hint("economy_balance economy_can_afford", "多少钱 余额 买得起 付得起 还有钱 钱包 金币 money balance afford dinero"),
            new Hint(
                    "villager_trades shopkeepers_nearby shopkeepers_trades citizens_nearby",
                    "村民 交易 商店 卖什么 npc shop trade trades trading villager"),
            new Hint(
                    "regions_here claim_here towny_plot_here lands_here block_history",
                    "领地 区域 属于 谁动 谁拆 放的 能建 地块 claim region protection"),
            new Hint(
                    "server_plugins search_server_knowledge list_server_commands",
                    "本服 规则 服务器 插件 server rules plugins"));
}
