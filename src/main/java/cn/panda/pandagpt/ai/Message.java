package cn.panda.pandagpt.ai;

import java.util.List;

/**
 * Agent 对话中的一条消息。
 *
 * <p>role 取值：user、assistant、tool。assistant 消息可携带工具调用；tool 消息是某次调用的结果；user 消息可附带一张图片。
 */
public record Message(
        String role,
        String content,
        List<ToolCall> toolCalls,
        ToolCall answers,
        AiRequest.Image image,
        String signature,
        String reasoningContent) {

    public Message {
        content = content == null ? "" : content;
        toolCalls = List.copyOf(toolCalls);
    }

    public Message(
            String role,
            String content,
            List<ToolCall> toolCalls,
            ToolCall answers,
            AiRequest.Image image,
            String signature) {
        this(role, content, toolCalls, answers, image, signature, null);
    }

    public Message(String role, String content) {
        this(role, content, List.of(), null, null, null);
    }

    public static Message user(String text) {
        return new Message("user", text);
    }

    public static Message user(String text, AiRequest.Image image) {
        return new Message("user", text, List.of(), null, image, null);
    }

    public static Message assistant(String text, List<ToolCall> calls, String signature) {
        return new Message("assistant", text, calls, null, null, signature);
    }

    /** 转交原始协议字段，禁止把它们拼进可读消息。 */
    public static Message assistant(AiResponse response) {
        return new Message(
                "assistant",
                response.text(),
                response.toolCalls(),
                null,
                null,
                response.signature(),
                response.reasoningContent());
    }

    public static Message assistant(String text, String reasoningContent) {
        return new Message("assistant", text, List.of(), null, null, null, reasoningContent);
    }

    @Override
    public String toString() {
        return "Message[role=" + role + ", contentLength=" + content.length() + ", calls=" + toolCalls.size() + "]";
    }

    /** 某次工具调用的结果。 */
    public static Message tool(ToolCall call, String result) {
        return new Message("tool", result, List.of(), call, null, null);
    }
}
