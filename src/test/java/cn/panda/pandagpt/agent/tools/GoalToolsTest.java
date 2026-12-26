package cn.panda.pandagpt.agent.tools;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import cn.panda.pandagpt.ChatGPTIntegration;
import cn.panda.pandagpt.TestSupport;
import cn.panda.pandagpt.agent.*;
import cn.panda.pandagpt.awareness.RecipeKnowledge;
import cn.panda.pandagpt.i18n.Msg;
import cn.panda.pandagpt.perception.PerceptionController;
import cn.panda.pandagpt.vision.VisionController;
import com.google.gson.JsonObject;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.junit.jupiter.api.Test;

class GoalToolsTest {
    private final ChatGPTIntegration plugin = mock(ChatGPTIntegration.class);
    private final Player player = mock(Player.class);
    private final UUID id = UUID.randomUUID();

    private ToolContext conversation(String message) {
        when(player.getUniqueId()).thenReturn(id);
        return new ToolContext(player, new AgentTurn(id, AgentTurn.Kind.CONVERSATION, message), "zh_CN");
    }

    @Test
    void recipeToolsDifferentiateUnknownNamesUnsupportedRecipesAndIncompleteSearch() {
        var recipes = mock(RecipeKnowledge.class);
        when(plugin.recipes()).thenReturn(recipes);
        var settings = TestSupport.settings();
        when(plugin.settings()).thenReturn(settings);
        var inventory = mock(PlayerInventory.class);
        when(player.getInventory()).thenReturn(inventory);
        ItemStack[] stock = {};
        when(inventory.getStorageContents()).thenReturn(stock);
        var tools = GoalTools.create(plugin);
        var find = tools.stream()
                .filter(t -> t.name().equals("find_recipes"))
                .findFirst()
                .orElseThrow();
        var context = conversation("怎么做钻石剑？");
        var args = new JsonObject();
        args.addProperty("item", "不知道什么剑");
        assertEquals(ToolResult.State.ERROR, find.call(context, args).join().state());
        verifyNoInteractions(recipes);
        args.addProperty("item", "钻石剑");
        var result = find.call(context, args).join();
        verify(recipes).forTarget("DIAMOND_SWORD");
        assertTrue(result.content().contains("No indexed"));
        assertFalse(result.content().contains("must be obtained"));
        var all = tools.stream()
                .filter(t -> t.name().equals("craftable_now"))
                .findFirst()
                .orElseThrow();
        when(recipes.page(stock, settings.maxRecipes(), 0)).thenReturn(new RecipeKnowledge.Page(List.of(), 1, 1, 8));
        String partial = all.call(context, new JsonObject()).join().content();
        assertTrue(partial.contains("Partial evidence"));
        assertTrue(partial.contains("next_offset=8"));
        assertFalse(partial.contains("No indexed"));
    }

    @Test
    void disabledLimitsRemoveBothRecipeQueriesAndNearbyEntities() {
        var config = TestSupport.config();
        config.set("panda.environment_awareness.max_recipes", 0);
        config.set("panda.environment_awareness.max_entities", 0);
        var settings = cn.panda.pandagpt.config.Settings.load(config);
        when(plugin.settings()).thenReturn(settings);
        var recipes = mock(RecipeKnowledge.class);
        when(plugin.recipes()).thenReturn(recipes);
        var queries = java.util.stream.Stream.concat(
                        GoalTools.create(plugin).stream(), WorldTools.create(plugin).stream())
                .filter(tool -> java.util.Set.of("nearby_entities", "find_recipes", "craftable_now")
                        .contains(tool.name()))
                .toList();
        assertEquals(3, queries.size());
        assertTrue(queries.stream().noneMatch(tool -> tool.available(player)));
    }

    @Test
    void placeRequiresExplicitTargetAndOnlyCommittedWritesReceiveReceipts() {
        var perception = mock(PerceptionController.class);
        var settings = TestSupport.settings();
        when(plugin.settings()).thenReturn(settings);
        when(plugin.perception()).thenReturn(perception);
        when(plugin.vision()).thenReturn(mock(VisionController.class));
        var context = conversation("记住我面前的熔炉");
        var mark = PlaceTools.create(plugin).stream()
                .filter(t -> t.name().equals("remember_place"))
                .findFirst()
                .orElseThrow();
        var args = new JsonObject();
        args.addProperty("name", "熔炉");
        assertEquals(ToolResult.State.ERROR, mark.call(context, args).join().state());
        args.addProperty("target", "looking_at");
        args.addProperty("capture_id", "capture");
        args.addProperty("region_id", 1);
        assertEquals(ToolResult.State.ERROR, mark.call(context, args).join().state());
        when(player.hasPermission("pandagpt.vision")).thenReturn(true);
        var proactive = new ToolContext(player, new AgentTurn(id, AgentTurn.Kind.PROACTIVE, "观察"), "zh_CN");
        assertEquals(ToolResult.State.ERROR, mark.call(proactive, args).join().state());
        verifyNoInteractions(perception);
        var response = new CompletableFuture<Msg>();
        when(perception.rememberPlace(player, "熔炉", true, false, "capture", 1)).thenReturn(response);
        var pending = mark.call(context, args);
        assertFalse(pending.isDone());
        response.complete(Msg.of("memory.place_failed"));
        assertEquals(ToolResult.State.ERROR, pending.join().state());
        when(perception.rememberPlace(player, "熔炉", true, false, "capture", 1))
                .thenReturn(CompletableFuture.completedFuture(Msg.of("intent.remembered", "熔炉", "1,64,5")));
        var saved = mark.call(context, args).join();
        assertEquals(ToolResult.State.COMMITTED, saved.state());
        assertEquals("熔炉", saved.reference());
    }
}
