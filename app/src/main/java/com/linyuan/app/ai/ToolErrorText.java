package com.linyuan.app.ai;

/** 工具调用失败与参数解析失败时返回给模型的错误文案。 */
public final class ToolErrorText {

    private ToolErrorText() { }

    public static String unknown() {
        return "未知错误";
    }

    public static String executionFailedJson() {
        return "{\"error\":\"工具执行失败\"}";
    }

    public static String truncatedSuffix() {
        return "…（已截断）";
    }

    public static String badJsonExplanation(String raw) {
        return "工具参数不是合法 JSON，这次调用**没有执行**。请用完整合法的 JSON 重新发起调用。"
                + "收到的原始参数分片：" + raw;
    }

    public static String badJsonJson() {
        return "{\"error\":\"工具参数不是合法 JSON，这次调用没有执行，请重新发起\"}";
    }
}