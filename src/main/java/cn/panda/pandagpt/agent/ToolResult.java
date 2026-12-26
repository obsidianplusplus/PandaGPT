package cn.panda.pandagpt.agent;

import cn.panda.pandagpt.ai.AiRequest;

/** The server records effects separately from the model-facing text. A preview is not a commit. */
public record ToolResult(String content, AiRequest.Image image, State state, String reference) {
    public enum State {
        READ,
        ERROR,
        COMMITTED,
        PARTIAL
    }

    public ToolResult(String content, AiRequest.Image image) {
        this(content, image, content.startsWith("ERROR:") ? State.ERROR : State.READ, "");
    }

    public static ToolResult ok(String content) {
        return new ToolResult(content, null);
    }

    public static ToolResult error(String reason) {
        return new ToolResult("ERROR: " + reason, null, State.ERROR, "");
    }

    public static ToolResult committed(String content, String reference) {
        return new ToolResult(content, null, State.COMMITTED, reference);
    }

    public static ToolResult partial(String content, String reference) {
        return new ToolResult(content, null, State.PARTIAL, reference);
    }

    public boolean changed() {
        return state == State.COMMITTED || state == State.PARTIAL;
    }
}
