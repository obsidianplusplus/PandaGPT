package cn.panda.pandagpt.ai;

import java.util.List;

/**
 * 模型的一步回复：文本与工具调用。
 *
 * @param signature Gemini 附在文本上的思考签名，需要在下一步原样带回
 * @param reasoningContent 仅供 DeepSeek、StepFun、Fireworks 工具协议在会话内原样回传，不能写入日志、记忆或用户界面
 */
public record AiResponse(String text, List<ToolCall> toolCalls, String signature, String reasoningContent) {
    public AiResponse {
        text = text == null ? "" : text;
        toolCalls = List.copyOf(toolCalls);
    }

    public AiResponse(String text, List<ToolCall> toolCalls, String signature) {
        this(text, toolCalls, signature, null);
    }

    public AiResponse(String text) {
        this(text, List.of(), null);
    }

    @Override
    public String toString() {
        return "AiResponse[textLength=" + text.length() + ", calls=" + toolCalls.size() + "]";
    }
}
