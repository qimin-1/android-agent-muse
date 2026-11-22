package com.linyuan.app.ai;

/** 上游响应解析失败的统一文案：缺 choices/message、空正文、HTTP 错误与流式错误建议。 */
public final class AiResponseErrors {

    private AiResponseErrors() { }

    public static String missingChoices() {
        return "接口没有返回 choices";
    }

    public static String missingMessage() {
        return "接口没有返回 message";
    }

    public static String docEmpty() {
        return "汇总没有返回内容";
    }

    public static String emptyReply() {
        return "接口返回了空内容";
    }

    public static String distillEmpty() {
        return "蒸馏没有返回内容";
    }

    public static String httpError(int code, String snippet) {
        return "HTTP " + code + " " + snippet;
    }

    public static String authError(int code, boolean emptyKey, String endpoint) {
        return "HTTP " + code + "：鉴权失败"
                + (emptyKey ? "（这次请求没有带 API Key）" : "（密钥无效或没权限）")
                + "。\n· 地址：" + endpoint
                + "\n· 到「服务商」确认这个地址下的 Key 已填好（可留空则用角色/全局的）";
    }

    public static String upstreamError(String message) {
        return "上游返回错误：" + message;
    }

    public static String upstreamErrorWithAdvice(String message) {
        return upstreamError(message) + advice(message);
    }

    /** 只对「输入超长」与「账号侧临时故障」给额外建议，其余原样只报错误。 */
    public static String advice(String message) {
        String low = message.toLowerCase(java.util.Locale.ROOT);
        if (low.contains("too long") || low.contains("context_length")
                || low.contains("maximum context") || message.contains("超长")
                || low.contains("too many tokens") || message.contains("11115")) {
            return "\n· 这次是**输入太长**：讨论全文超过了该模型的上下文上限。"
                    + "\n· 换一个上下文更大的模型（名字里常带 1M/128k 之类），"
                    + "或先导出「全部对话原文」再挑一段提炼（内容更短）。";
        } else if (message.contains("temporary") || message.contains("不可用")) {
            return "\n· 这是上游账号侧的临时故障，稍后重试，或换一个服务商/模型。";
        }
        return "";
    }
}