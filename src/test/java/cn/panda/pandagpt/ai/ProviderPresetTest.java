package cn.panda.pandagpt.ai;

import static org.junit.jupiter.api.Assertions.*;

import cn.panda.pandagpt.TestSupport;
import cn.panda.pandagpt.config.Provider;
import cn.panda.pandagpt.config.Settings;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.net.http.HttpRequest;
import java.util.List;
import org.junit.jupiter.api.Test;

class ProviderPresetTest {
    private static final List<Provider> PRESETS = List.of(
            Provider.HUNYUAN,
            Provider.STEPFUN,
            Provider.TOGETHER,
            Provider.FIREWORKS,
            Provider.CEREBRAS,
            Provider.SAMBANOVA);
    private static final String TOOL_RESPONSE = """
            {"choices":[{"finish_reason":"tool_calls","message":{"content":null,"reasoning_content":" marker ",
            "tool_calls":[{"id":"r1","type":"function","function":{"name":"list_places","arguments":"{}"}}]}}]}
            """;
    private static final JsonObject TOOL = JsonParser.parseString("""
            {"name":"list_places","description":"Recall places","parameters":{"type":"object","properties":{}}}
            """).getAsJsonObject();

    private Settings load(Provider p, String model) {
        var cfg = TestSupport.config();
        cfg.set("panda.model_selection.provider", p.id());
        String prefix = "panda.model_selection." + p.id() + ".";
        cfg.set(prefix + "api_key", "fixture-key");
        if (model != null) cfg.set(prefix + "model", model);
        return Settings.load(cfg);
    }

    @Test
    void compatiblePresetsHaveCompleteMatchingConfigAndHeaderAuth() {
        for (var p : PRESETS) {
            var config = TestSupport.config();
            String prefix = "panda.model_selection." + p.id() + ".";
            assertEquals(p.defaultUrl(), config.getString(prefix + "api_url"), p.id());
            assertEquals(p.defaultModel(), config.getString(prefix + "model"), p.id());
            assertEquals(p.defaultVision(), config.getBoolean(prefix + "vision"), p.id());
            assertEquals("", config.getString(prefix + "api_key"));
            var settings = load(p, null);
            var wire = WireFormat.of(p);
            var uri = wire.uri(settings);
            assertEquals("https", uri.getScheme());
            assertTrue(uri.getPath().endsWith("/chat/completions"), p.id());
            assertNull(uri.getQuery());
            assertNull(uri.getUserInfo());
            var builder = HttpRequest.newBuilder(uri);
            wire.authorize(builder, settings);
            // Avoid including values of environment overrides in a failed assertion.
            assertTrue(
                    builder.build()
                            .headers()
                            .firstValue("Authorization")
                            .filter(h -> h.equals("Bearer " + settings.apiKey()))
                            .isPresent(),
                    p.id());
        }
    }

    @Test
    void toolHistoryAndVisionMatchTheSelectedPreset() throws Exception {
        for (var p : PRESETS) {
            var settings = load(p, null);
            var turn = HttpAiProvider.parseResponse(p, TOOL_RESPONSE);
            assertEquals("list_places", turn.toolCalls().getFirst().name());
            var messages = List.of(
                    Message.user("home?"),
                    Message.assistant(turn),
                    Message.tool(turn.toolCalls().getFirst(), "home"),
                    Message.user("image", new AiRequest.Image("image/png", "bWFyaw==")));
            for (boolean last : List.of(true, false)) {
                var req = new AiRequest("system", messages, List.of(TOOL), last, 222);
                var json = JsonParser.parseString(HttpAiProvider.buildBody(settings, req))
                        .getAsJsonObject();
                assertEquals(p.defaultModel(), json.get("model").getAsString());
                assertEquals(222, json.get("max_tokens").getAsInt());
                assertEquals(last ? "none" : "auto", json.get("tool_choice").getAsString());
                assertEquals(1, json.getAsJsonArray("tools").size());
                var history = json.getAsJsonArray("messages");
                assertEquals(
                        "r1",
                        history.get(3).getAsJsonObject().get("tool_call_id").getAsString());
                assertEquals(
                        p.defaultVision(),
                        history.get(4).getAsJsonObject().get("content").isJsonArray());
                assertEquals(
                        p == Provider.STEPFUN || p == Provider.FIREWORKS,
                        history.get(2).getAsJsonObject().has("reasoning_content"));
                assertFalse(req.toString().contains("marker"));
            }
        }
    }

    @Test
    void providerOptionsAreLimitedToKnownDefaults() {
        var req = new AiRequest("system", List.of(Message.user("hello")));
        for (var p : PRESETS) {
            var body = JsonParser.parseString(HttpAiProvider.buildBody(load(p, null), req))
                    .getAsJsonObject();
            switch (p) {
                case TOGETHER ->
                    assertFalse(body.getAsJsonObject("reasoning").get("enabled").getAsBoolean());
                case HUNYUAN ->
                    assertEquals(
                            "disabled",
                            body.getAsJsonObject("thinking").get("type").getAsString());
                case CEREBRAS, SAMBANOVA, STEPFUN ->
                    assertEquals("low", body.get("reasoning_effort").getAsString());
                default -> {}
            }
            var other = JsonParser.parseString(HttpAiProvider.buildBody(load(p, "another-model"), req))
                    .getAsJsonObject();
            assertFalse(other.has("reasoning")
                    || other.has("thinking")
                    || other.has("reasoning_effort")
                    || other.has("reasoning_format"));
        }
    }

    @Test
    void protocolFieldsStayWithinToolTurnsForStepFunAndFireworks() throws Exception {
        for (var p : List.of(Provider.STEPFUN, Provider.FIREWORKS)) {
            var answer = HttpAiProvider.parseResponse(p, TOOL_RESPONSE);
            assertEquals(" marker ", answer.reasoningContent());
            var req = new AiRequest(
                    "system",
                    List.of(
                            Message.user("home"),
                            Message.assistant(answer),
                            Message.tool(answer.toolCalls().getFirst(), "home")),
                    List.of(TOOL));
            assertFalse(
                    HttpAiProvider.buildBody(load(Provider.OPENAI, null), req).contains("marker"));
            assertFalse(WireFormat.of(p).body(load(Provider.OPENAI, null), req).contains("marker"));
            var plain = HttpAiProvider.parseResponse(p, """
                {"choices":[{"message":{"content":"home","reasoning_content":"omitted"}}]}
                """);
            assertNull(plain.reasoningContent());
            assertEquals("home", plain.text());
        }
    }
}
