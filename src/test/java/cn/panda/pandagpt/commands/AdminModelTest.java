package cn.panda.pandagpt.commands;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import cn.panda.pandagpt.ChatGPTIntegration;
import cn.panda.pandagpt.TestSupport;
import cn.panda.pandagpt.config.ModelCatalog;
import cn.panda.pandagpt.config.Settings;
import cn.panda.pandagpt.service.AssistantService;
import java.util.List;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.junit.jupiter.api.Test;

class AdminModelTest {
    @Test
    void modelManagementAndTabCompletionAreAdminOnly() throws Exception {
        var plugin = mock(ChatGPTIntegration.class);
        var cmd = mock(Command.class);
        var user = mock(CommandSender.class);
        var handler = new AdminCommand(plugin);
        var select = new String[] {"model", "fast"};
        assertTrue(handler.onCommand(user, cmd, "pandaadmin", select));
        assertTrue(handler.onTabComplete(user, cmd, "pandaadmin", select).isEmpty());
        verifyNoInteractions(plugin);
        when(user.hasPermission("pandagpt.admin")).thenReturn(true);
        var service = mock(AssistantService.class);
        var config = TestSupport.config();
        config.set("panda.model_selection.gemini.api_key", "dummy");
        config.set("panda.model_selection.profiles.fast.provider", "gemini");
        config.set("panda.model_selection.profiles.fast.model", "second");
        var settings = Settings.load(config);
        when(plugin.settings()).thenReturn(settings);
        when(plugin.service()).thenReturn(service);
        when(service.models()).thenReturn(ModelCatalog.load(config, settings));
        assertEquals(List.of("fast"), handler.onTabComplete(user, cmd, "pandaadmin", select));
        handler.onCommand(user, cmd, "pandaadmin", new String[] {"models"});
        verify(plugin, never()).selectDefaultModel(anyString());
        handler.onCommand(user, cmd, "pandaadmin", select);
        verify(plugin).selectDefaultModel("fast");
    }
}
