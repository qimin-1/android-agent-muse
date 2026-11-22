package com.linyuan.app.ai;

/** SSE 行解析：只认 `data:` 负载，`[DONE]` 表示流结束。 */
public final class SseLine {

    public static final String DONE = "[DONE]";

    private SseLine() {
    }

    /** 返回 `data:` 后的负载；非数据行、空行返回 null。 */
    public static String payload(String rawLine) {
        if (rawLine == null) return null;
        String line = rawLine.trim();
        if (line.isEmpty() || !line.startsWith("data:")) return null;
        return line.substring(5).trim();
    }

    public static boolean isDone(String payload) {
        return DONE.equals(payload);
    }
}
