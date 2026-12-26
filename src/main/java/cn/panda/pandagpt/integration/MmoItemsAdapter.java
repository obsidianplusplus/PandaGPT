package cn.panda.pandagpt.integration;

import static cn.panda.pandagpt.integration.VerifiedPublicApi.method;

import cn.panda.pandagpt.ChatGPTIntegration;
import cn.panda.pandagpt.agent.AgentTool;
import cn.panda.pandagpt.agent.Schema;
import cn.panda.pandagpt.agent.ToolResult;
import java.lang.reflect.Method;
import java.util.*;
import org.bukkit.inventory.ItemStack;

/** Only the two documented MMOItems identity fields of cloned, equipped stacks are read. */
public final class MmoItemsAdapter extends GameplayAdapter<MmoItemsAdapter.Api> {
    private static final String ACCESS = "pandagpt.mmoitems";
    private static final List<String> SLOTS =
            List.of("mainhand", "offhand", "helmet", "chestplate", "leggings", "boots");

    public MmoItemsAdapter() {
        super("MMOItems");
    }

    public String id() {
        return "mmoitems";
    }

    record Api(Method type, Method item) {
        String identity(ItemStack stack) throws ReflectiveOperationException {
            String kind = (String) type.invoke(null, stack);
            String id = (String) item.invoke(null, stack);
            if (kind == null || kind.isBlank() || id == null || id.isBlank()) return null;
            return CustomItemSupport.bounded(kind) + ":" + CustomItemSupport.bounded(id);
        }
    }

    Api bind(Class<?> plugin, Resolver classes) throws ReflectiveOperationException {
        var entry = classes.find("net.Indyuce.mmoitems.MMOItems");
        return new Api(
                method(entry, "getTypeName", String.class, true, ItemStack.class),
                method(entry, "getID", String.class, true, ItemStack.class));
    }

    public List<AgentTool> tools(ChatGPTIntegration plugin) {
        return List.of(
                read(
                        "mmoitems_item",
                        "Read an equipped MMOItems type, ID, real item text and vanilla damage from your selected slot. No raw tags.",
                        CustomItemSupport.parameters(),
                        ACCESS,
                        (p, args, a, owner) -> {
                            String slot = CustomItemSupport.slot(args);
                            if (slot == null) return ToolResult.error("Select a valid equipment slot.");
                            var stack = CustomItemSupport.snapshot(p, slot);
                            if (stack == null) return ToolResult.ok("Empty slot: " + slot);
                            String identity = a.identity(stack);
                            if (identity == null)
                                return ToolResult.ok("No complete MMOItems type and ID identified in " + slot);
                            return ToolResult.ok("MMOItems type:id=" + identity + "\n"
                                    + CustomItemSupport.describe("MMOItems", slot, stack));
                        }),
                read(
                        "mmoitems_equipment",
                        "Survey your two hands and four armor slots for MMOItems identities and empty slots. No set bonus or attributes inferred.",
                        Schema.object(),
                        ACCESS,
                        (p, args, a, owner) -> {
                            var equipped = new LinkedHashMap<String, String>();
                            for (String slot : SLOTS) {
                                var stack = CustomItemSupport.snapshot(p, slot);
                                equipped.put(
                                        slot,
                                        stack == null
                                                ? "empty"
                                                : Objects.requireNonNullElse(a.identity(stack), "unidentified"));
                            }
                            return ToolResult.ok(JSON.toJson(Map.of(
                                    "own_slots", equipped, "values", "MMOItems type:id, empty or unidentified")));
                        }));
    }
}
