package cn.panda.pandagpt.memory;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import cn.panda.pandagpt.ChatGPTIntegration;
import cn.panda.pandagpt.agent.AgentTurn;
import cn.panda.pandagpt.agent.ToolContext;
import cn.panda.pandagpt.agent.ToolResult;
import cn.panda.pandagpt.agent.tools.JournalTools;
import cn.panda.pandagpt.agent.tools.MemoryTools;
import cn.panda.pandagpt.perception.SpatialMemory;
import com.google.gson.JsonParser;
import java.nio.file.Path;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MemoryToolsTest {
    @TempDir
    Path folder;

    @Test
    void serverBindsNotesAndMemoryToTheWholeMessageEvenWithoutAnEcho() throws Exception {
        UUID id = UUID.randomUUID();
        var plugin = mock(ChatGPTIntegration.class);
        var player = mock(Player.class);
        var world = mock(World.class);
        when(player.getUniqueId()).thenReturn(id);
        when(player.getWorld()).thenReturn(world);
        when(world.getUID()).thenReturn(UUID.randomUUID());
        try (var memory = new SpatialMemory(folder, 4, s -> fail(s))) {
            when(plugin.memory()).thenReturn(memory);
            var original = "我不喜欢现代建筑，除非是在主城。";
            var ctx = new ToolContext(player, new AgentTurn(id, AgentTurn.Kind.CONVERSATION, original), "zh_CN");
            var note = JournalTools.create(plugin).stream()
                    .filter(t -> t.name().equals("add_note"))
                    .findFirst()
                    .orElseThrow();
            var remember = MemoryTools.create(plugin).getFirst();
            var args = JsonParser.parseString("{\"kind\":\"fact\",\"topic\":\"建筑风格\"}")
                    .getAsJsonObject();
            assertFalse(remember.parameters().getAsJsonObject("properties").has("text"));
            assertEquals(
                    ToolResult.State.COMMITTED,
                    remember.call(ctx, args).get(5, TimeUnit.SECONDS).state());
            args.addProperty("text", original.substring(0, original.length() - 1));
            assertEquals(
                    ToolResult.State.COMMITTED,
                    note.call(ctx, args).get(5, TimeUnit.SECONDS).state());
            assertEquals(original, memory.view(id).notes().getFirst().text());
            assertTrue(memory.view(id).game().events().stream()
                    .allMatch(e -> e.text().equals(original)));
            args.addProperty("text", "我喜欢现代建筑");
            assertFalse(note.call(ctx, args).get().changed());
            args.remove("text");
            for (String vague : java.util.List.of(
                    "记住刚才那个",
                    "把刚才那件事记下来",
                    "这个也帮我记下来",
                    "remember that",
                    "不要记住我不喜欢现代建筑",
                    "请别把这个记下来",
                    "这个先不用保存",
                    "don't save this")) {
                var vagueCtx = new ToolContext(player, new AgentTurn(id, AgentTurn.Kind.CONVERSATION, vague), "zh_CN");
                assertEquals(
                        ToolResult.State.ERROR,
                        remember.call(vagueCtx, args).get(5, TimeUnit.SECONDS).state(),
                        vague);
                assertEquals(
                        ToolResult.State.ERROR,
                        note.call(vagueCtx, args).get(5, TimeUnit.SECONDS).state(),
                        vague);
            }
            assertEquals(1, memory.view(id).notes().size());
            var recall = MemoryTools.create(plugin).stream()
                    .filter(t -> t.name().equals("recall_game_memory"))
                    .findFirst()
                    .orElseThrow();
            args.addProperty("query", "下".repeat(201));
            assertEquals(ToolResult.State.ERROR, recall.call(ctx, args).get().state());
            assertEquals(
                    1,
                    memory.view(id).game().events().stream()
                            .filter(e -> e.source() == GameMemory.Source.PLAYER)
                            .count());
        }
    }

    @Test
    void acceptsPlayerQuoteButRejectsAssistantInferenceAndProactiveWrites() throws Exception {
        UUID id = UUID.randomUUID();
        var plugin = mock(ChatGPTIntegration.class);
        var player = mock(Player.class);
        var world = mock(World.class);
        when(player.getUniqueId()).thenReturn(id);
        when(player.getWorld()).thenReturn(world);
        when(world.getUID()).thenReturn(UUID.randomUUID());
        try (var memory = new SpatialMemory(folder, 4, s -> fail(s))) {
            when(plugin.memory()).thenReturn(memory);
            var tool = MemoryTools.create(plugin).getFirst();
            var args = JsonParser.parseString(
                            "{\"kind\":\"fact\",\"topic\":\"建筑风格\",\"text\":\"以后记住我喜欢中式建筑\",\"scope\":\"global\"}")
                    .getAsJsonObject();
            var context =
                    new ToolContext(player, new AgentTurn(id, AgentTurn.Kind.CONVERSATION, "以后记住我喜欢中式建筑"), "zh_CN");
            assertTrue(
                    tool.call(context, args).get(5, TimeUnit.SECONDS).content().contains("persisted"));
            args.addProperty("text", "害怕下界");
            assertTrue(
                    tool.call(context, args).get(5, TimeUnit.SECONDS).content().startsWith("ERROR:"));
            args.addProperty("text", "以后记住我喜欢中式建筑");
            var proactive = new ToolContext(player, new AgentTurn(id, AgentTurn.Kind.PROACTIVE, "喜欢中式建筑"), "zh_CN");
            assertTrue(tool.call(proactive, args)
                    .get(5, TimeUnit.SECONDS)
                    .content()
                    .startsWith("ERROR:"));
            assertEquals(1, memory.view(id).game().events().size());
        }
    }
}
