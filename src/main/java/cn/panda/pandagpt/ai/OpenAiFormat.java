package cn.panda.pandagpt.ai;

import cn.panda.pandagpt.config.Provider;
import cn.panda.pandagpt.config.Settings;
import cn.panda.pandagpt.i18n.LocalizedIOException;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpRequest;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * OpenAI Chat Completions 兼容格式，支持多轮工具调用与图片输入。
 *
 * <p>兼容协议共享序列化逻辑，仅在匹配到服务商和模型时附带相应扩展字段。
 */
final class OpenAiFormat implements WireFormat {
    static final OpenAiFormat INSTANCE = new OpenAiFormat(null);
    static final OpenAiFormat DEEPSEEK = new OpenAiFormat(Provider.DEEPSEEK);
    private static final OpenAiFormat STEPFUN = new OpenAiFormat(Provider.STEPFUN);
    private static final OpenAiFormat FIREWORKS = new OpenAiFormat(Provider.FIREWORKS);
    private final Provider replayProvider;

    static OpenAiFormat forProvider(Provider provider) {
        return switch (provider) {
            case DEEPSEEK -> DEEPSEEK;
            case STEPFUN -> STEPFUN;
            case FIREWORKS -> FIREWORKS;
            default -> INSTANCE;
        };
    }

    @Override
    public URI uri(Settings settings) {
        return URI.create(settings.apiUrl());
    }

    @Override
    public void authorize(HttpRequest.Builder builder, Settings settings) {
        if (settings.provider() == Provider.AZURE) {
            builder.header("api-key", settings.apiKey());
        } else {
            builder.header("Authorization", "Bearer " + settings.apiKey());
        }
    }

    @Override
    public String body(Settings settings, AiRequest request) {
        JsonObject body = new JsonObject();
        body.addProperty("model", settings.model());
        body.addProperty(settings.provider().maxTokensField(), request.outputTokens(settings.maxOutputTokens()));
        applyPresetOptions(body, settings);
        JsonArray messages = new JsonArray();
        JsonObject system = new JsonObject();
        system.addProperty("role", "system");
        system.addProperty("content", request.systemPrompt());
        messages.add(system);
        for (Message m : request.messages()) {
            messages.add(message(
                    m,
                    settings.visionInput(),
                    settings.provider() == replayProvider
                            && (replayProvider == Provider.DEEPSEEK
                                    || !m.toolCalls().isEmpty())
                            && !request.tools().isEmpty()));
        }
        body.add("messages", messages);
        if (!request.tools().isEmpty()) {
            JsonArray tools = new JsonArray();
            for (JsonObject function : request.tools()) {
                JsonObject tool = new JsonObject();
                tool.addProperty("type", "function");
                tool.add("function", function);
                tools.add(tool);
            }
            body.add("tools", tools);
            body.addProperty("tool_choice", request.finalAnswer() ? "none" : "auto");
        }
        return body.toString();
    }

    // Chat normally has a small token budget. Limit reasoning only for the tested default model IDs.
    // Other model profiles receive the common request without these model-specific options.
    private static void applyPresetOptions(JsonObject body, Settings settings) {
        if (!settings.provider().defaultModel().equals(settings.model())) return;
        switch (settings.provider()) {
            case HUNYUAN -> {
                JsonObject thinking = new JsonObject();
                thinking.addProperty("type", "disabled");
                body.add("thinking", thinking);
            }
            case TOGETHER -> {
                JsonObject reasoning = new JsonObject();
                reasoning.addProperty("enabled", false);
                body.add("reasoning", reasoning);
            }
            case STEPFUN -> {
                body.addProperty("reasoning_format", "deepseek-style");
                body.addProperty("reasoning_effort", "low");
            }
            case CEREBRAS, SAMBANOVA -> body.addProperty("reasoning_effort", "low");
            default -> {}
        }
    }

    private static JsonObject message(Message m, boolean vision, boolean replayReasoning) {
        JsonObject message = new JsonObject();
        message.addProperty("role", m.role());
        switch (m.role()) {
            case "tool" -> {
                message.addProperty("tool_call_id", m.answers().id());
                message.addProperty("content", m.content());
            }
            case "assistant" -> {
                if (replayReasoning && m.reasoningContent() != null) {
                    message.addProperty("reasoning_content", m.reasoningContent());
                }
                if (m.content().isEmpty() && !m.toolCalls().isEmpty()) {
                    message.add("content", com.google.gson.JsonNull.INSTANCE);
                } else {
                    message.addProperty("content", m.content());
                }
                if (!m.toolCalls().isEmpty()) {
                    JsonArray calls = new JsonArray();
                    for (ToolCall call : m.toolCalls()) {
                        JsonObject function = new JsonObject();
                        function.addProperty("name", call.name());
                        function.addProperty("arguments", call.arguments());
                        JsonObject item = new JsonObject();
                        item.addProperty("id", call.id());
                        item.addProperty("type", "function");
                        item.add("function", function);
                        calls.add(item);
                    }
                    message.add("tool_calls", calls);
                }
            }
            default -> {
                if (m.image() == null) {
                    message.addProperty("content", m.content());
                } else if (!vision) {
                    message.addProperty("content", m.content() + "\n" + IMAGE_OMITTED);
                } else {
                    JsonArray parts = new JsonArray();
                    JsonObject text = new JsonObject();
                    text.addProperty("type", "text");
                    text.addProperty("text", m.content());
                    parts.add(text);
                    JsonObject url = new JsonObject();
                    url.addProperty(
                            "url",
                            "data:" + m.image().mediaType() + ";base64,"
                                    + m.image().base64());
                    JsonObject image = new JsonObject();
                    image.addProperty("type", "image_url");
                    image.add("image_url", url);
                    parts.add(image);
                    message.add("content", parts);
                }
            }
        }
        return message;
    }

    @Override
    public AiResponse parse(String json) throws IOException {
        JsonObject root = JsonParser.parseString(json).getAsJsonObject();
        JsonArray choices = root.getAsJsonArray("choices");
        if (choices == null || choices.isEmpty()) {
            throw new LocalizedIOException("ai.no_candidates");
        }
        JsonObject choice = choices.get(0).getAsJsonObject();
        String finish = WireFormat.string(choice, "finish_reason");
        if (finish.equals("length") || finish.equals("content_filter")) {
            throw new LocalizedIOException("ai.truncated");
        }
        JsonObject message = choice.getAsJsonObject("message");
        List<ToolCall> calls = new ArrayList<>();
        JsonArray toolCalls = message.getAsJsonArray("tool_calls");
        if (toolCalls != null) {
            for (JsonElement element : toolCalls) {
                JsonObject call = element.getAsJsonObject();
                // 部分兼容接口省略 type 字段。
                String type = WireFormat.string(call, "type");
                if (!type.isEmpty() && !type.equals("function")) {
                    continue;
                }
                JsonObject function = call.getAsJsonObject("function");
                String id = WireFormat.string(call, "id");
                calls.add(new ToolCall(
                        id.isEmpty() ? ToolCall.GENERATED_PREFIX + UUID.randomUUID() : id,
                        WireFormat.string(function, "name"),
                        WireFormat.string(function, "arguments"),
                        null));
            }
        }
        String text = WireFormat.string(message, "content");
        if (text.isBlank() && calls.isEmpty()) {
            throw new LocalizedIOException("ai.empty");
        }
        String reasoning = replayProvider != null
                        && (replayProvider == Provider.DEEPSEEK || !calls.isEmpty())
                        && message.has("reasoning_content")
                        && message.get("reasoning_content").isJsonPrimitive()
                        && message.getAsJsonPrimitive("reasoning_content").isString()
                ? message.get("reasoning_content").getAsString()
                : null;
        return new AiResponse(text.strip(), calls, null, reasoning);
    }

    private OpenAiFormat(Provider replayProvider) {
        this.replayProvider = replayProvider;
    }
}
