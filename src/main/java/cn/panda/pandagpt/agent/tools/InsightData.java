package cn.panda.pandagpt.agent.tools;

import static cn.panda.pandagpt.agent.tools.PlayerWorkbenchTools.*;
import static io.papermc.paper.datacomponent.DataComponentTypes.*;

import com.google.gson.JsonObject;
import io.papermc.paper.datacomponent.DataComponentType;
import io.papermc.paper.datacomponent.item.*;
import java.util.function.Supplier;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/** Paper owns these registries. Resolve entries only inside a read on the server thread. */
class InsightData {
    record Property<T>(Supplier<DataComponentType.Valued<T>> key) {}

    static final Property<Tool> MINING = new Property<>(() -> TOOL);
    static final Property<Weapon> ATTACK = new Property<>(() -> WEAPON);
    static final Property<AttackRange> RANGE = new Property<>(() -> ATTACK_RANGE);
    static final Property<KineticWeapon> CHARGE = new Property<>(() -> KINETIC_WEAPON);
    static final Property<PiercingWeapon> PIERCE = new Property<>(() -> PIERCING_WEAPON);
    static final Property<BlocksAttacks> GUARD = new Property<>(() -> BLOCKS_ATTACKS);
    static final Property<Equippable> WEAR = new Property<>(() -> EQUIPPABLE);
    static final Property<Repairable> REPAIR = new Property<>(() -> REPAIRABLE);
    static final Property<ItemAttributeModifiers> MODS = new Property<>(() -> ATTRIBUTE_MODIFIERS);
    static final Property<Enchantable> TABLE = new Property<>(() -> ENCHANTABLE);
    static final Property<Integer> PENALTY = new Property<>(() -> REPAIR_COST);
    static final Property<Consumable> USE = new Property<>(() -> CONSUMABLE);
    static final Property<FoodProperties> FOOD_VALUE = new Property<>(() -> FOOD);
    static final Property<UseRemainder> LEFTOVER = new Property<>(() -> USE_REMAINDER);
    static final Property<UseCooldown> COOLDOWN = new Property<>(() -> USE_COOLDOWN);
    static final Property<BannerPatternLayers> BANNER = new Property<>(() -> BANNER_PATTERNS);
    static final Property<DyeColor> BASE = new Property<>(() -> BASE_COLOR);
    static final Property<ItemArmorTrim> TRIM_PATTERN = new Property<>(() -> TRIM);
    static final Property<PotDecorations> POT = new Property<>(() -> POT_DECORATIONS);
    static final Property<WrittenBookContent> SIGNED = new Property<>(() -> WRITTEN_BOOK_CONTENT);
    static final Property<WritableBookContent> DRAFT = new Property<>(() -> WRITABLE_BOOK_CONTENT);
    static final Property<CustomModelData> MODEL = new Property<>(() -> CUSTOM_MODEL_DATA);
    static final Property<net.kyori.adventure.key.Key> MODEL_KEY = new Property<>(() -> ITEM_MODEL);
    static final Property<TooltipDisplay> TOOLTIP = new Property<>(() -> TOOLTIP_DISPLAY);
    static final Property<Fireworks> ROCKET = new Property<>(() -> FIREWORKS);
    static final Property<FireworkEffect> STAR = new Property<>(() -> FIREWORK_EXPLOSION);
    static final Property<MapId> MAP = new Property<>(() -> MAP_ID);
    static final Property<JukeboxPlayable> DISC = new Property<>(() -> JUKEBOX_PLAYABLE);
    static final Property<ItemContainerContents> BOX = new Property<>(() -> CONTAINER);
    static final Property<BundleContents> BUNDLE = new Property<>(() -> BUNDLE_CONTENTS);
    static final Property<DeathProtection> RESCUE = new Property<>(() -> DEATH_PROTECTION);

    <T> T get(ItemStack item, Property<T> property) {
        var type = property.key().get();
        if (property != TOOLTIP) {
            var display = item.getData(TOOLTIP_DISPLAY);
            if (display != null
                    && (display.hideTooltip() || display.hiddenComponents().contains(type)))
                throw new InvalidInput("Inspection stopped. Item tooltip hides a requested component.");
        }
        return item.getData(type);
    }

    Material resolve(JsonObject args) {
        return material(args, "item", new WorkbenchData());
    }

    double attr(Player player, Supplier<Attribute> key) {
        var instance = player.getAttribute(key.get());
        if (instance == null) throw new InvalidInput("Player attribute unavailable on this server.");
        return instance.getValue();
    }

    int setting(Player p, Supplier<GameRule<Integer>> key) {
        return rule(p, key);
    }

    boolean flag(Player p, Supplier<GameRule<Boolean>> key) {
        return rule(p, key);
    }

    private <T> T rule(Player p, Supplier<GameRule<T>> key) {
        var current = p.getWorld().getGameRuleValue(key.get());
        if (current == null) throw new InvalidInput("This world cannot report the requested rule.");
        return current;
    }
}
