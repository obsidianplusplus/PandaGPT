package cn.panda.pandagpt.perception;

import java.text.Normalizer;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** Normalize names before *both* index lookup and goal tracking. Never guess an ambiguous item. */
final class ItemNames {
    private static final Map<String, String> ALIASES = aliases();

    private ItemNames() {}

    static String normalize(String input) {
        if (input == null || input.length() > 128) return "";
        String key = Normalizer.normalize(input, Normalizer.Form.NFKC)
                .strip()
                .toUpperCase(Locale.ROOT)
                .replaceFirst("^MINECRAFT:", "")
                .replaceAll("[\\s-]+", "_");
        return ALIASES.getOrDefault(key, key);
    }

    private static Map<String, String> aliases() {
        Map<String, String> names = new HashMap<>();
        Map.of(
                        "木",
                        "WOODEN",
                        "石",
                        "STONE",
                        "铁",
                        "IRON",
                        "铜",
                        "COPPER",
                        "金",
                        "GOLDEN",
                        "钻石",
                        "DIAMOND",
                        "下界合金",
                        "NETHERITE",
                        "合金",
                        "NETHERITE",
                        "钻",
                        "DIAMOND",
                        "狱髓",
                        "NETHERITE")
                .forEach((material, id) -> {
                    Map.of(
                                    "镐", "PICKAXE", "镐子", "PICKAXE", "斧", "AXE", "斧头", "AXE", "剑", "SWORD", "锹",
                                    "SHOVEL", "铲", "SHOVEL", "铲子", "SHOVEL", "锄", "HOE", "锄头", "HOE")
                            .forEach((tool, suffix) -> names.put(material + tool, id + "_" + suffix));
                    if (!id.equals("STONE") && !id.equals("WOODEN")) armor(names, material, id);
                });
        armor(names, "皮革", "LEATHER");
        armor(names, "锁链", "CHAINMAIL");
        Map.of(
                        "橡木",
                        "OAK",
                        "白桦木",
                        "BIRCH",
                        "云杉木",
                        "SPRUCE",
                        "丛林木",
                        "JUNGLE",
                        "金合欢木",
                        "ACACIA",
                        "深色橡木",
                        "DARK_OAK",
                        "红树木",
                        "MANGROVE",
                        "樱花木",
                        "CHERRY",
                        "苍白橡木",
                        "PALE_OAK")
                .forEach((wood, id) -> {
                    Map.of(
                                    "板",
                                    "PLANKS",
                                    "门",
                                    "DOOR",
                                    "台阶",
                                    "SLAB",
                                    "楼梯",
                                    "STAIRS",
                                    "栅栏",
                                    "FENCE",
                                    "栅栏门",
                                    "FENCE_GATE",
                                    "按钮",
                                    "BUTTON",
                                    "船",
                                    "BOAT")
                            .forEach((part, suffix) -> names.put(wood + part, id + "_" + suffix));
                    names.put(wood.substring(0, wood.length() - 1) + "原木", id + "_LOG");
                    names.put(wood + "原木", id + "_LOG");
                    names.put(wood + "木板", id + "_PLANKS");
                });
        Map.of(
                        "WOOD",
                        "WOODEN",
                        "WOODEN",
                        "WOODEN",
                        "STONE",
                        "STONE",
                        "IRON",
                        "IRON",
                        "GOLD",
                        "GOLDEN",
                        "GOLDEN",
                        "GOLDEN",
                        "DIAMOND",
                        "DIAMOND",
                        "NETHERITE",
                        "NETHERITE",
                        "COPPER",
                        "COPPER")
                .forEach((material, id) -> {
                    names.put(material + "_PICK", id + "_PICKAXE");
                    names.put(material + "_PICK_AXE", id + "_PICKAXE");
                    if (!material.equals(id)) {
                        for (String tool : new String[] {"PICKAXE", "AXE", "SWORD", "SHOVEL", "HOE"})
                            names.put(material + "_" + tool, id + "_" + tool);
                    }
                });
        String[] common = {
            "CRAFTING_TABLE 工作台 合成台 工作臺 合成臺 WORKBENCH",
            "FURNACE 熔炉 熔爐",
            "BLAST_FURNACE 高炉 高爐",
            "SMOKER 烟熏炉",
            "CHEST 箱子 木箱",
            "ENDER_CHEST 末影箱 終界箱",
            "BARREL 木桶",
            "SHULKER_BOX 潜影盒 界伏盒",
            "TORCH 火把 火炬",
            "SOUL_TORCH 灵魂火把",
            "LANTERN 灯笼",
            "STICK 木棍 棍子",
            "IRON_INGOT 铁锭 鐵錠",
            "GOLD_INGOT 金锭 金錠",
            "COPPER_INGOT 铜锭 銅錠",
            "NETHERITE_INGOT 下界合金锭 獄髓錠",
            "DIAMOND 钻石 鑽石",
            "EMERALD 绿宝石 綠寶石",
            "COAL 煤炭 煤",
            "CHARCOAL 木炭",
            "FLINT 燧石",
            "DIAMOND_BLOCK 钻石块",
            "IRON_BLOCK 铁块",
            "GOLD_BLOCK 金块",
            "STONE 石头",
            "COBBLESTONE 圆石 鹅卵石",
            "GLASS 玻璃",
            "GLASS_PANE 玻璃板",
            "SAND 沙子 沙",
            "OBSIDIAN 黑曜石",
            "BRICKS 红砖块",
            "BOW 弓",
            "CROSSBOW 弩",
            "ARROW 箭 箭矢",
            "SHIELD 盾 盾牌",
            "FISHING_ROD 钓鱼竿 鱼竿",
            "FLINT_AND_STEEL 打火石",
            "BUCKET 铁桶 桶",
            "WATER_BUCKET 水桶",
            "SHEARS 剪刀",
            "COMPASS 指南针",
            "MAP 空地图",
            "CLOCK 时钟 钟",
            "SPYGLASS 望远镜",
            "BREAD 面包 麵包",
            "APPLE 苹果 蘋果",
            "GOLDEN_APPLE 金苹果 金蘋果",
            "WHEAT 小麦 小麥",
            "CAKE 蛋糕",
            "COOKED_BEEF 牛排 STEAK",
            "PAPER 纸 紙",
            "BOOK 书 書",
            "BOOKSHELF 书架 書櫃",
            "ENCHANTING_TABLE 附魔台 附魔臺 ENCHANTMENT_TABLE",
            "ANVIL 铁砧 鐵砧",
            "BREWING_STAND 酿造台",
            "BEACON 信标",
            "SMITHING_TABLE 锻造台",
            "STONECUTTER 切石机",
            "REDSTONE 红石 红石粉",
            "REDSTONE_TORCH 红石火把",
            "REDSTONE_BLOCK 红石块",
            "PISTON 活塞",
            "STICKY_PISTON 黏性活塞 粘性活塞",
            "HOPPER 漏斗",
            "DISPENSER 发射器",
            "DROPPER 投掷器",
            "REPEATER 红石中继器 中继器",
            "COMPARATOR 红石比较器 比较器",
            "OBSERVER 侦测器",
            "LEVER 拉杆",
            "LEAD 拴绳",
            "LADDER 梯子",
            "MINECART 矿车",
            "RAIL 铁轨",
            "TNT 炸药",
            "GUNPOWDER 火药",
            "STRING 线",
            "LEATHER 皮革",
            "FIREWORK_ROCKET 烟花火箭",
            "ENDER_PEARL 末影珍珠",
            "ENDER_EYE 末影之眼",
            "BLAZE_POWDER 烈焰粉",
            "BLAZE_ROD 烈焰棒",
            "DIAMOND_PICKAXE 鑽石鎬",
            "IRON_PICKAXE 鐵鎬",
            "WOODEN_PICKAXE 木鎬",
            "STONE_PICKAXE 石鎬"
        };
        for (String entry : common) {
            String[] terms = entry.split(" ");
            for (int i = 1; i < terms.length; i++) names.put(terms[i], terms[0]);
        }
        return Map.copyOf(names);
    }

    private static void armor(Map<String, String> names, String material, String id) {
        Map.of(
                        "头盔",
                        "HELMET",
                        "帽子",
                        "HELMET",
                        "胸甲",
                        "CHESTPLATE",
                        "护腿",
                        "LEGGINGS",
                        "裤子",
                        "LEGGINGS",
                        "靴子",
                        "BOOTS",
                        "靴",
                        "BOOTS",
                        "鞋",
                        "BOOTS")
                .forEach((part, suffix) -> names.put(material + part, id + "_" + suffix));
    }
}
