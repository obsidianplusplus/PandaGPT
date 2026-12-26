package cn.panda.pandagpt;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.io.ByteArrayInputStream;
import java.nio.file.*;
import java.util.Collections;
import java.util.logging.Logger;
import org.bukkit.Server;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ConfigurationReloadTest {
    @TempDir
    Path folder;

    private ChatGPTIntegration plugin() throws Exception {
        ChatGPTIntegration plugin = mock(ChatGPTIntegration.class);
        Server server = mock(Server.class);
        when(plugin.getDataFolder()).thenReturn(folder.toFile());
        when(plugin.getServer()).thenReturn(server);
        when(plugin.getLogger()).thenReturn(Logger.getAnonymousLogger());
        when(server.recipeIterator()).thenAnswer(invocation -> Collections.emptyIterator());
        when(server.getPluginManager()).thenReturn(mock(org.bukkit.plugin.PluginManager.class));
        byte[] defaults;
        try (var resource = getClass().getResourceAsStream("/config.yml")) {
            defaults = resource.readAllBytes();
        }
        when(plugin.getResource("config.yml")).thenAnswer(invocation -> new ByteArrayInputStream(defaults));
        doCallRealMethod().when(plugin).loadService();
        when(plugin.service()).thenCallRealMethod();
        when(plugin.settings()).thenCallRealMethod();
        when(plugin.vision()).thenCallRealMethod();
        when(plugin.perception()).thenCallRealMethod();
        when(plugin.memory()).thenCallRealMethod();
        Files.writeString(folder.resolve("knowledge.md"), "test knowledge");
        TestSupport.config().save(folder.resolve("config.yml").toFile());
        return plugin;
    }

    @Test
    void invalidReloadPreservesTheRunningService() throws Exception {
        ChatGPTIntegration plugin = plugin();
        plugin.loadService();
        try {
            var original = plugin.service();
            var invalid = TestSupport.config();
            invalid.set("panda.requests.workers", 0);
            invalid.save(folder.resolve("config.yml").toFile());
            assertThrows(IllegalArgumentException.class, plugin::loadService);
            assertSame(original, plugin.service());
            assertEquals(4, plugin.settings().workers());
        } finally {
            plugin.perception().close();
            plugin.vision().close();
            plugin.service().close();
            plugin.memory().close();
        }
    }

    @Test
    void legacyMigrationBacksUpAndPreservesUserSettings() throws Exception {
        ChatGPTIntegration plugin = plugin();
        String legacy =
                "gemini:\n  api_key: test-key\npanda:\n  history_size: 5\n  model_selection:\n    gemini:\n      model: custom-model\n";
        Files.writeString(folder.resolve("config.yml"), legacy);
        plugin.loadService();
        try {
            assertEquals(legacy, Files.readString(folder.resolve("config-v1-backup.yml")));
            assertEquals(2, plugin.settings().historyRounds());
            assertEquals("custom-model", plugin.settings().model());
            assertEquals("test-key", plugin.settings().apiKey());
            assertTrue(Files.exists(folder.resolve("config-v2-backup.yml")));
            assertFalse(plugin.settings().allowExecution());
            assertEquals(
                    3,
                    YamlConfiguration.loadConfiguration(
                                    folder.resolve("config.yml").toFile())
                            .getInt("config_version"));
        } finally {
            plugin.perception().close();
            plugin.vision().close();
            plugin.service().close();
            plugin.memory().close();
        }
    }

    @Test
    void adminModelSwitchPersistsOnlyAfterValidationAndFailedSelectionLeavesServiceLive() throws Exception {
        ChatGPTIntegration plugin = plugin();
        doCallRealMethod().when(plugin).selectDefaultModel(anyString());
        var path = folder.resolve("config.yml");
        var c = TestSupport.config();
        c.set("panda.model_selection.gemini.api_key", "test-key");
        c.set("panda.model_selection.profiles.fast.provider", "gemini");
        c.set("panda.model_selection.profiles.fast.model", "variant-2");
        c.set("panda.model_selection.profiles.fast.vision", false);
        c.set("panda.model_selection.player_choices", java.util.List.of("fast"));
        c.save(path.toFile());
        plugin.loadService();
        try {
            assertTrue(plugin.service().models().choices().containsKey("fast"));
            plugin.selectDefaultModel("fast");
            var active = plugin.service();
            assertEquals("variant-2", plugin.settings().model());
            assertFalse(plugin.settings().visionInput());
            assertTrue(active.models().choices().isEmpty());
            assertEquals(
                    "fast",
                    YamlConfiguration.loadConfiguration(path.toFile()).getString("panda.model_selection.provider"));
            String saved = Files.readString(path);
            assertThrows(IllegalArgumentException.class, () -> plugin.selectDefaultModel("not-a-profile"));
            assertThrows(IllegalArgumentException.class, () -> plugin.selectDefaultModel("../bad"));
            assertSame(active, plugin.service());
            assertEquals(saved, Files.readString(path));
            plugin.loadService();
            assertEquals("variant-2", plugin.settings().model());
        } finally {
            plugin.perception().close();
            plugin.vision().close();
            plugin.service().close();
            plugin.memory().close();
        }
    }
}
